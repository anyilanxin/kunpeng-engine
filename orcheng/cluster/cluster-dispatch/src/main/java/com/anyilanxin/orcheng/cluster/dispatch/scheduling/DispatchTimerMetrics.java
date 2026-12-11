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
package com.anyilanxin.orcheng.cluster.dispatch.scheduling;

import com.anyilanxin.orcheng.actor.scheduling.TimerMetrics;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.LongAdder;

/**
 * 调度子系统的定时调度指标：记录运行计数与耗时，按分区打标。
 *
 * <p>队列深度以单调调整的计数器跟踪；任务截止时间与实际执行之间的滞后、以及执行任务 所耗时间，则以分布计时器记录。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class DispatchTimerMetrics {

  private DispatchTimerMetrics() {}

  /** 返回向给定注册表发布调度子系统定时调度指标的实现。 */
  public static TimerMetrics of(final MeterRegistry registry, final int partitionId) {
    return new Impl(registry, partitionId);
  }

  /** 基于 Micrometer 的调度子系统定时调度指标。 */
  private static final class Impl implements TimerMetrics {

    private final LongAdder queued = new LongAdder();
    private final Timer lag;
    private final Timer duration;

    public Impl(final MeterRegistry registry, final int partitionId) {
      Gauge.builder("orcheng.cluster.timers.queued", queued, LongAdder::sum)
          .tag("partition", String.valueOf(partitionId))
          .register(registry);
      lag =
          Timer.builder("orcheng.cluster.timers.lag")
              .tag("partition", String.valueOf(partitionId))
              .publishPercentileHistogram()
              .register(registry);
      duration =
          Timer.builder("orcheng.cluster.timers.duration")
              .tag("partition", String.valueOf(partitionId))
              .publishPercentileHistogram()
              .register(registry);
    }

    @Override
    public void onEnqueue() {
      queued.increment();
    }

    @Override
    public void onDequeue() {
      queued.decrement();
    }

    @Override
    public void observeLag(final long lagMillis) {
      lag.record(lagMillis, TimeUnit.MILLISECONDS);
    }

    @Override
    public void observeRunTime(final long tookMillis) {
      duration.record(tookMillis, TimeUnit.MILLISECONDS);
    }
  }
}
