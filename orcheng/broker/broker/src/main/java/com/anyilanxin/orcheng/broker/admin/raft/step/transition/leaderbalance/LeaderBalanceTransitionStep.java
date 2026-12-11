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
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.broker.admin.raft.step.transition.leaderbalance;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.admin.raft.step.transition.AdminTransitionContent;
import com.anyilanxin.orcheng.broker.leaderbalance.LeaderBalanceService;
import com.anyilanxin.orcheng.cluster.business.step.transition.TransitionStep;

/**
 * 业务分区 Leader 动态自平衡迁移步骤：管理分区成为 leader 时创建并提交均衡器（开关关闭时零开销跳过）， 让出/失活时关闭。均衡器只应存在于管理分区 leader
 * 节点——集群中至多一个实例在巡检决策。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public final class LeaderBalanceTransitionStep implements TransitionStep<AdminTransitionContent> {

  @Override
  public String getName() {
    return "Admin Leader Balance Transition";
  }

  @Override
  public ActorFuture<Void> onLeader(final AdminTransitionContent context, final long currentTerm) {
    final var concurrencyControl = context.getConcurrencyControl();
    final ActorFuture<Void> future = concurrencyControl.createFuture();
    concurrencyControl.run(
        () -> {
          if (!context.getBrokerCfg().getManage().getLeaderBalance().isEnabled()) {
            // 总开关关闭：不创建均衡器，零巡检开销
            future.complete(null);
            return;
          }
          final var schedulingService = context.getSchedulingService();
          final var balanceService =
              new LeaderBalanceService(
                  context.getCommunicationService(),
                  context.getClusterTopologyService(),
                  context.getMembershipService(),
                  context.getMeterRegistry(),
                  context.getBrokerCfg().getManage().getLeaderBalance());
          schedulingService
              .submitActor(balanceService)
              .onComplete(
                  (_, throwable) -> {
                    if (throwable != null) {
                      future.completeExceptionally(throwable);
                    } else {
                      context.setLeaderBalanceService(balanceService);
                      future.complete(null);
                    }
                  });
        });
    return future;
  }

  @Override
  public ActorFuture<Void> onFollower(
      final AdminTransitionContent context, final long currentTerm) {
    return close(context);
  }

  @Override
  public ActorFuture<Void> onInactive(
      final AdminTransitionContent context, final long currentTerm) {
    return close(context);
  }

  private ActorFuture<Void> close(final AdminTransitionContent context) {
    final var concurrencyControl = context.getConcurrencyControl();
    final ActorFuture<Void> future = concurrencyControl.createFuture();
    concurrencyControl.run(
        () -> {
          final var balanceService = context.getLeaderBalanceService();
          if (balanceService == null) {
            future.complete(null);
            return;
          }
          context.setLeaderBalanceService(null);
          concurrencyControl.runOnCompletion(
              balanceService.closeAsync(),
              (ignored, error) -> {
                if (error != null) {
                  future.completeExceptionally(error);
                } else {
                  future.complete(null);
                }
              });
        });
    return future;
  }
}
