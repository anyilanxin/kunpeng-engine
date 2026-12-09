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

/**
 * 记录定时调度器的运行计数与耗时指标。
 *
 * <p>队列深度以单调调整的计数器跟踪；任务截止时间与实际执行之间的滞后、以及执行任务
 * 所耗时间，则以分布计时器记录。带指标名与标签的实现由各消费域提供（指标名以字面量声明，便于面板覆盖检查发现）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface TimerMetrics {

  /** 记录一个已调度任务进入队列。 */
  void onEnqueue();

  /** 记录一个已调度任务离开队列开始执行。 */
  void onDequeue();

  /** 记录任务截止时间与其实际执行之间的滞后（毫秒）。 */
  void observeLag(long lagMillis);

  /** 记录执行任务所耗的墙钟时间（毫秒）。 */
  void observeRunTime(long tookMillis);

  /** 返回丢弃所有观测的指标实现。 */
  static TimerMetrics noop() {
    return new TimerMetrics() {
      @Override
      public void onEnqueue() {}

      @Override
      public void onDequeue() {}

      @Override
      public void observeLag(final long lagMillis) {}

      @Override
      public void observeRunTime(final long tookMillis) {}
    };
  }
}
