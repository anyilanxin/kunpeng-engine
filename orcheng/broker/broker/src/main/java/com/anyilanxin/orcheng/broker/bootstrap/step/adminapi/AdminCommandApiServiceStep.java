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
package com.anyilanxin.orcheng.broker.bootstrap.step.adminapi;

import com.anyilanxin.orcheng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.orcheng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.bootstrap.AbstractBrokerStartupStep;
import com.anyilanxin.orcheng.broker.bootstrap.BrokerStartupContext;
import com.anyilanxin.orcheng.cluster.cluster.messaging.MessagingService;

/**
 * 管理面命令 API 服务启动步骤：构建并装配命令 API 服务。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class AdminCommandApiServiceStep extends AbstractBrokerStartupStep {
  @Override
  protected void startupInternal(
      final BrokerStartupContext brokerStartupContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> startupFuture) {
    final MessagingService apiMessagingService =
        brokerStartupContext.getAtomixCluster().getMessagingService();
    final AdminCommandApiServiceImpl service =
        new AdminCommandApiServiceImpl(
            apiMessagingService, brokerStartupContext.getRequestIdGenerator());
    final ActorSchedulingService actorSchedulingService =
        brokerStartupContext.getActorSchedulingService();
    concurrencyControl.runOnCompletion(
        actorSchedulingService.submitActor(service),
        proceed(
            () -> {
              brokerStartupContext.setCommandApiService(service);
              startupFuture.complete(brokerStartupContext);
            },
            startupFuture));
  }

  @Override
  protected void shutdownInternal(
      final BrokerStartupContext brokerShutdownContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> shutdownFuture) {
    final var commandApiServiceActor = brokerShutdownContext.getCommandApiService();
    if (commandApiServiceActor == null) {
      // 启动未触达本步骤即停机：shutdown 容忍未启动状态
      shutdownFuture.complete(brokerShutdownContext);
      return;
    }
    concurrencyControl.runOnCompletion(
        commandApiServiceActor.closeAsync(),
        proceed(
            () -> {
              brokerShutdownContext.setCommandApiService(null);
              shutdownFuture.complete(brokerShutdownContext);
            },
            shutdownFuture));
  }

  @Override
  public String getName() {
    return "Admin Command API";
  }
}
