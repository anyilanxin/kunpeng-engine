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
package com.anyilanxin.orcheng.broker.client.business.commandapi;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.orcheng.eventlog.EventLog;
import java.util.function.LongSupplier;

/**
 * Supports sending arbitrary commands to another partition. Sending may be unreliable and fail
 * silently, it is up to the caller to detect this and retry.
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface CommandApiService {

  void onRecovered(final int partitionId);

  void onPaused(final int partitionId);

  void onRecoveredResource(final int resourceId);

  void onPausedResource(final int resourceId);

  ActorFuture<Void> registerHandlers(
      final RaftPartitionResources partitionResources, final EventLog logStream);

  ActorFuture<Void> unregisterHandlers(final RaftPartitionResources partitionResources);

  /**
   * 绑定分区 sink 最低确认位 supplier（sink 滞后背压闸门信号源，与日志压缩门槛同源）：repository 就绪后由 transition 步骤装配， 未绑定/无
   * sink（返回 −1）时闸门恒放行。
   */
  void bindSinkPositionSupplier(final int partitionId, final LongSupplier lowestSinkPosition);

  /**
   * 把分区标记为处于 leader 转移窗口（{@code transferring=true}）或清除标记：标记期间该分区的新命令一律以 {@code NOT_LEADER}
   * 回绝，不进日志。分区退位（{@link #unregisterHandlers}）时标记一并清除。
   */
  ActorFuture<Void> markLeadershipTransferring(final int partitionId, final boolean transferring);

  CommandApiHandle gettCommandApiHandle();
}
