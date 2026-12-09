/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.actor.scheduling;

import com.anyilanxin.kunpeng.actor.runtime.ActorControl;
import com.anyilanxin.kunpeng.actor.runtime.ScheduledTimer;
import com.anyilanxin.kunpeng.actor.runtime.retry.AbortableRetryStrategy;
import com.anyilanxin.kunpeng.eventlog.AppendResult;
import com.anyilanxin.kunpeng.eventlog.EventLogWriter;
import com.anyilanxin.kunpeng.eventlog.WriteContext;
import com.anyilanxin.kunpeng.eventlog.serialize.BatchFrame;
import java.time.Duration;
import java.time.InstantSource;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;

/**
 * 绑定到 actor 的有序、单属主 {@link TimerScheduler}。
 *
 * <p>已调度的工作进入所属 actor 持有的按截止时间排序的队列。截止时间到达后，任务在该 actor 上执行，其产出的命令被暂存、提交到待发命令注册表，随后以可中止重试写入事件日志。
 * 所有环节都在所属 actor 上运行，以此保证顺序与单线程执行。不保证顺序的异步调度由实现 {@link AsyncTimerScheduler} 的 {@link
 * AsyncTimerRouter} 提供。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class OrderedTimerScheduler<L> implements TimerScheduler<L>, AutoCloseable {

  private final Logger log;

  private final Supplier<ExecutionPhase> phaseSupplier;
  private final BooleanSupplier abortCondition;
  private final Supplier<EventLogWriter> writerSupplier;
  private final PendingCommandRegistry.Stageable<L> registry;
  private final CommandEnvelopeFactory<L> envelopeFactory;
  private final InstantSource clock;
  private final Duration scanInterval;
  private final TimerMetrics metrics;

  private final PriorityQueue<Entry> queue = new PriorityQueue<>();

  private volatile ActorControl carrier;
  private volatile EventLogWriter writer;
  private volatile AbortableRetryStrategy retry;
  private ScheduledTimer scanTimer;

  /** 为队首条目补的一次性唤醒及其对应的队首（只在所属 actor 线程上读写）；被更早的队首取代时取消旧唤醒 */
  private ScheduledTimer headWake;

  private Entry wakeArmedFor;

  private final CommandBatch.CapacityProbe capacityProbe =
      (count, bytes) -> canAppendScheduledBatch(writer, count, bytes);

  /** 首条交给真实组帧仲裁，避免保守上界把实际可写记录挡成永久空扫；后续条目按完整帧上界预审。 */
  static boolean canAppendScheduledBatch(
      final EventLogWriter writer, final int entryCount, final int payloadBytes) {
    if (writer == null) {
      return false;
    }
    return entryCount == 1
        || writer.canAppend(
            WriteContext.SCHEDULED,
            entryCount,
            BatchFrame.maximumSerializedLength(entryCount, payloadBytes));
  }

  OrderedTimerScheduler(
      final Supplier<ExecutionPhase> phaseSupplier,
      final BooleanSupplier abortCondition,
      final Supplier<EventLogWriter> writerSupplier,
      final PendingCommandRegistry.Stageable<L> registry,
      final CommandEnvelopeFactory<L> envelopeFactory,
      final InstantSource clock,
      final Duration scanInterval,
      final TimerMetrics metrics,
      final Logger logger) {
    this.phaseSupplier = phaseSupplier;
    this.abortCondition = abortCondition;
    this.writerSupplier = writerSupplier;
    this.registry = registry;
    this.envelopeFactory = envelopeFactory;
    this.clock = clock;
    this.scanInterval = scanInterval;
    this.metrics = metrics;
    this.log = logger;
  }

  /**
   * 将本调度器绑定到给定 actor，解析其日志写入器并启动周期性扫描循环。
   *
   * @param control 本调度器要绑定的 actor 控制器
   * @throws IllegalStateException 调度器已绑定时抛出
   */
  public void attach(final ActorControl control) {
    if (carrier != null) {
      throw new IllegalStateException("Timer scheduler is already attached");
    }
    carrier = control;
    writer = writerSupplier.get();
    retry = new AbortableRetryStrategy(control);
    scanTimer = control.runAtFixedRate(scanInterval, this::drainDue);
    // 重新绑定前留在队列里的条目：旧载体上的唤醒已失效，按新载体补齐
    headWake = null;
    wakeArmedFor = null;
    ensureHeadWake();
  }

  /** 解绑本调度器，取消扫描循环并释放其 actor 绑定。 */
  public void detach() {
    if (scanTimer != null) {
      scanTimer.cancel();
      scanTimer = null;
    }
    if (headWake != null) {
      headWake.cancel();
      headWake = null;
    }
    wakeArmedFor = null;
    carrier = null;
    writer = null;
    retry = null;
  }

  @Override
  public void close() {
    detach();
  }

  @Override
  public TimerHandle scheduleAfter(final Duration delay, final Runnable action) {
    return scheduleAt(clock.millis() + delay.toMillis(), action);
  }

  @Override
  public TimerHandle scheduleAfter(final Duration delay, final TimerJob<L> job) {
    return scheduleAt(clock.millis() + delay.toMillis(), job);
  }

  @Override
  public TimerHandle scheduleAt(final long epochMilli, final Runnable action) {
    return scheduleAt(epochMilli, jobOf(action));
  }

  @Override
  public TimerHandle scheduleAt(final long epochMilli, final TimerJob<L> job) {
    final ActorControl current = carrier;
    if (current == null) {
      log.warn(
          "Ignoring timer scheduling request because the ordered timer scheduler is not attached yet");
      return () -> {};
    }
    final Entry entry = new Entry(epochMilli, shield(job));
    current.run(entry::admit);
    return entry;
  }

  @Override
  public TimerHandle scheduleEvery(final Duration period, final TimerJob<L> job) {
    return new PeriodicSchedule(period, job).arm();
  }

  private TimerJob<L> jobOf(final Runnable action) {
    return collector -> {
      action.run();
      return collector.build();
    };
  }

  private Runnable shield(final TimerJob<L> job) {
    return new Runnable() {
      @Override
      public void run() {
        if (abortCondition.getAsBoolean()) {
          return;
        }
        if (phaseSupplier.get() != ExecutionPhase.RUNNING) {
          final ActorControl current = carrier;
          if (current != null) {
            // 延迟重投而非立即: 相位未就绪期间立即重投是忙旋, 会以自旋风暴灌满信箱
            current.schedule(scanInterval, this);
          }
          return;
        }
        execute(job);
      }
    };
  }

  private void execute(final TimerJob<L> job) {
    final PendingCommandRegistry.Staging<L> staged = registry.stage();
    final BufferedCommandCollector<L> collector =
        new BufferedCommandCollector<>(envelopeFactory, capacityProbe, staged);

    final CommandBatch batch;
    try {
      batch = job.run(collector);
    } catch (final RuntimeException | Error e) {
      staged.rollback();
      log.warn("Timer job execution failed; staged commands were rolled back", e);
      return;
    }

    staged.commit();

    if (batch.isEmpty()) {
      return;
    }

    final EventLogWriter currentWriter = writer;
    final AbortableRetryStrategy currentRetry = retry;
    if (currentWriter == null || currentRetry == null) {
      staged.rollback();
      return;
    }

    currentRetry
        .runWithRetry(
            () ->
                isAppendSuccessful(
                    currentWriter.tryAppend(WriteContext.SCHEDULED, batch.entries())),
            abortCondition)
        .onComplete(
            (result, error) -> {
              if (error != null || !Boolean.TRUE.equals(result)) {
                staged.rollback();
                log.warn(
                    "Failed to append scheduled command batch; staged commands were rolled back",
                    error);
              }
            });
  }

  /** 判定 append 是否成功；仅暂时性拒绝进入重试。确定性非法批次直接抛出，使重试 future 异常完成并触发 staging 回滚。 */
  static boolean isAppendSuccessful(final AppendResult result) {
    if (result instanceof final AppendResult.Rejected rejected
        && rejected.reason() == AppendResult.RejectionReason.INVALID_ARGUMENT) {
      throw new IllegalArgumentException(
          "Scheduled command batch is permanently invalid: " + result);
    }
    return result instanceof AppendResult.Appended;
  }

  private void drainDue() {
    final ActorControl current = carrier;
    if (current == null) {
      return;
    }
    final long now = clock.millis();
    Entry entry;
    while ((entry = queue.peek()) != null && entry.deadline <= now) {
      queue.poll();
      if (!entry.live) {
        continue;
      }
      entry.live = false;
      metrics.onDequeue();
      current.submit(entry);
    }
    ensureHeadWake();
  }

  /**
   * 保证队首条目到点即被执行：周期扫描的节拍与队首截止时间不对齐，只靠它远期条目要等到下一次扫描（最多晚一个扫描间隔）。 队首变化时补一次到点的一次性
   * drain；周期扫描只保留为时钟调整等情形的兜底校准。
   */
  private void ensureHeadWake() {
    final Entry head = queue.peek();
    final ActorControl current = carrier;
    if (head == null || current == null) {
      return;
    }
    if (head == wakeArmedFor) {
      return;
    }
    if (headWake != null) {
      headWake.cancel();
    }
    wakeArmedFor = head;
    headWake =
        current.schedule(
            Duration.ofMillis(Math.max(head.deadline - clock.millis(), 0)), this::headWake);
  }

  private void headWake() {
    headWake = null;
    wakeArmedFor = null;
    drainDue();
  }

  /**
   * 周期链句柄：持有当次已排队的底层句柄，任务执行完毕后在 finally 中重排下一拍。
   *
   * <p>取消即停止重排并撤销当前排队条目；取消与重排存在窗口竞态时，至多多执行一次当次任务，由任务自身检查关闭标志跳过副作用。
   */
  private final class PeriodicSchedule implements TimerHandle {
    private final Duration period;
    private final TimerJob<L> job;
    private volatile boolean cancelled;
    private volatile TimerHandle pending;

    PeriodicSchedule(final Duration period, final TimerJob<L> job) {
      this.period = period;
      this.job = job;
    }

    PeriodicSchedule arm() {
      rearm();
      return this;
    }

    private void rearm() {
      if (cancelled) {
        return;
      }
      pending =
          scheduleAfter(
              period,
              collector -> {
                try {
                  return job.run(collector);
                } finally {
                  rearm();
                }
              });
    }

    @Override
    public void cancel() {
      cancelled = true;
      final TimerHandle current = pending;
      pending = null;
      if (current != null) {
        current.cancel();
      }
    }
  }

  private final class Entry implements TimerHandle, Comparable<Entry>, Runnable {

    private final long deadline;
    private final Runnable shielded;
    private boolean live = true;

    private Entry(final long deadline, final Runnable shielded) {
      this.deadline = deadline;
      this.shielded = shielded;
    }

    private void admit() {
      if (!live) {
        return; // 排程请求入队前已被取消的 entry 不再入队
      }
      metrics.onEnqueue();
      queue.add(this);
      ensureHeadWake();
    }

    @Override
    public void cancel() {
      final ActorControl current = carrier;
      if (current != null) {
        current.run(
            () -> {
              if (live) {
                live = false;
                metrics.onDequeue();
                if (queue.peek() == this) {
                  // 被取消的是队首：立刻摘掉，否则排在它后面的条目只能等周期扫描
                  queue.poll();
                  ensureHeadWake();
                }
              }
            });
      }
    }

    @Override
    public void run() {
      final long now = clock.millis();
      metrics.observeLag(Math.max(0L, now - deadline));
      final long start = System.nanoTime();
      try {
        shielded.run();
      } finally {
        metrics.observeRunTime(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
      }
    }

    @Override
    public int compareTo(final Entry other) {
      return Long.compare(deadline, other.deadline);
    }
  }
}
