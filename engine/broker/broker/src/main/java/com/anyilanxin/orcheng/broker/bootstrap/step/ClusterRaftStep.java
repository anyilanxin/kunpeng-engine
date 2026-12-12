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
package com.anyilanxin.orcheng.broker.bootstrap.step;

import com.anyilanxin.orcheng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.orcheng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.bootstrap.AbstractBrokerStartupStep;
import com.anyilanxin.orcheng.broker.bootstrap.BrokerStartupContext;
import com.anyilanxin.orcheng.broker.business.ClusterBusinessService;
import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;

/**
 * 集群引擎（Cluster Engine）相关的 broker 启动步骤。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ClusterRaftStep extends AbstractBrokerStartupStep {

  @Override
  public String getName() {
    return "Cluster Business Service";
  }

  @Override
  protected void startupInternal(
      final BrokerStartupContext brokerStartupContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> startupFuture) {
    final ActorSchedulingService actorSchedulingService =
        brokerStartupContext.getActorSchedulingService();
    final AtomixCluster atomixCluster = brokerStartupContext.getAtomixCluster();
    final ClusterBusinessService businessService =
        new ClusterBusinessService(
            brokerStartupContext.getTimerClock(),
            brokerStartupContext.getBrokerConfiguration(),
            brokerStartupContext.getClusterMetaStore(),
            atomixCluster,
            atomixCluster.getMessagingService(),
            actorSchedulingService,
            brokerStartupContext.getMeterRegistry(),
            brokerStartupContext.getClusterDispatchClient(),
            brokerStartupContext.getClusterPartitionTopology(),
            brokerStartupContext.getClusterTopologyService(),
            brokerStartupContext.getBeanFactory(),
            brokerStartupContext.getSinksConfig(),
            brokerStartupContext.getJobStreamDispatcher(),
            brokerStartupContext.getBusinessCommandApiService());
    actorSchedulingService.submitActor(businessService);
    businessService
        .start()
        .onComplete(
            (_, throwable) -> {
              if (throwable != null) {
                startupFuture.completeExceptionally(throwable);
              } else {
                brokerStartupContext.setClusterBusinessService(businessService);
                startupFuture.complete(brokerStartupContext);
              }
            });
  }

  @Override
  protected void shutdownInternal(
      final BrokerStartupContext brokerShutdownContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> shutdownFuture) {
    final ClusterBusinessService businessService =
        brokerShutdownContext.getClusterBusinessService();
    if (businessService != null) {
      businessService
          .stop()
          .onComplete(
              (_, throwable) -> {
                if (throwable != null) {
                  shutdownFuture.completeExceptionally(throwable);
                } else {
                  brokerShutdownContext.setClusterBusinessService(null);
                  shutdownFuture.complete(brokerShutdownContext);
                }
              });
    } else {
      shutdownFuture.complete(brokerShutdownContext);
    }
  }
}
