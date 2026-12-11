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
package com.anyilanxin.orcheng.engine.bpmn.command.historycleanup;

import com.anyilanxin.orcheng.actor.scheduling.SchedulerCheckerAware;
import com.anyilanxin.orcheng.actor.scheduling.SchedulerContext;
import com.anyilanxin.orcheng.actor.scheduling.TimerScheduler;
import com.anyilanxin.orcheng.protocol.business.ValueLifeCycle;
import com.anyilanxin.orcheng.repository.business.modules.historycleanup.ImmutableHistoryCleanupRepository;
import java.time.Duration;
import java.time.InstantSource;

/**
 * 历史清理到期检查器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class HistoryCleanupDueDateChecker implements SchedulerCheckerAware<ValueLifeCycle> {
  public static final Duration DEFAULT_MESSAGES_TTL_CHECKER_INTERVAL = Duration.ofMinutes(1);
  public static final int DEFAULT_MESSAGES_TTL_CHECKER_BATCH_LIMIT = Integer.MAX_VALUE;
  private final InstantSource clock;
  private final ImmutableHistoryCleanupRepository historyCleanup;

  /** 已启动的清理扫描任务；关闭/失败时停排 */
  private HistoryCleanupCheckerTask timeToLiveChecker;

  /** 冻结恢复用：onRecovered 时留存的调度上下文 */
  private volatile SchedulerContext<ValueLifeCycle> schedulerContext;

  public HistoryCleanupDueDateChecker(
      final ImmutableHistoryCleanupRepository historyCleanup, final InstantSource clock) {
    this.historyCleanup = historyCleanup;
    this.clock = clock;
  }

  @Override
  public void onRecovered(final SchedulerContext<ValueLifeCycle> context) {
    schedulerContext = context;
    scheduleMessageTtlChecker(context);
  }

  @Override
  public void onClose() {
    stop();
  }

  @Override
  public void onFailed() {
    stop();
  }

  @Override
  public void onPaused() {
    stop();
  }

  @Override
  public void onResumed() {
    final SchedulerContext<ValueLifeCycle> context = schedulerContext;
    if (context != null) {
      scheduleMessageTtlChecker(context);
    }
  }

  private void stop() {
    final HistoryCleanupCheckerTask task = timeToLiveChecker;
    timeToLiveChecker = null;
    if (task != null) {
      task.stop();
    }
  }

  private void scheduleMessageTtlChecker(final SchedulerContext<ValueLifeCycle> context) {
    final TimerScheduler<ValueLifeCycle> scheduleService = context.scheduler();
    final var task =
        new HistoryCleanupCheckerTask(
            DEFAULT_MESSAGES_TTL_CHECKER_INTERVAL,
            DEFAULT_MESSAGES_TTL_CHECKER_BATCH_LIMIT,
            scheduleService,
            historyCleanup,
            context.clock());
    timeToLiveChecker = task;
    task.kickoff(DEFAULT_MESSAGES_TTL_CHECKER_INTERVAL);
  }
}
