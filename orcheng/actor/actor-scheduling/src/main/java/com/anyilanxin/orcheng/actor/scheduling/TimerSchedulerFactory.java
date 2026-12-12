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
package com.anyilanxin.orcheng.actor.scheduling;

import com.anyilanxin.orcheng.eventlog.EventLogWriter;
import java.time.Duration;
import java.time.InstantSource;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import org.slf4j.Logger;

/**
 * 基于一组共享协作对象创建 {@link OrderedTimerScheduler} 实例。
 *
 * <p>工厂捕获所有 actor 车道间共享的调度器部件——阶段与中止信号、写入器来源、待发命令 注册表、域信封工厂、时钟、扫描间隔、指标与日志器——使每条车道都能构建绑定自身 actor
 * 的调度器。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class TimerSchedulerFactory<L> {

  private final Supplier<ExecutionPhase> phaseSupplier;
  private final BooleanSupplier abortCondition;
  private final Supplier<EventLogWriter> writerSupplier;
  private final PendingCommandRegistry.Stageable<L> registry;
  private final CommandEnvelopeFactory<L> envelopeFactory;
  private final InstantSource clock;
  private final Duration scanInterval;
  private final TimerMetrics metrics;
  private final Logger logger;

  public TimerSchedulerFactory(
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
    this.logger = logger;
  }

  /** 创建一个新的、未绑定的 {@link OrderedTimerScheduler}。 */
  public OrderedTimerScheduler<L> create() {
    return new OrderedTimerScheduler<>(
        phaseSupplier,
        abortCondition,
        writerSupplier,
        registry,
        envelopeFactory,
        clock,
        scanInterval,
        metrics,
        logger);
  }
}
