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
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.broker.gateway;

import com.anyilanxin.kunpeng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.kunpeng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import com.anyilanxin.kunpeng.broker.client.core.BrokerClient;
import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.cluster.cluster.leaderfound.ClusterLeaderFoundService;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.configuration.gateway.GatewayCfg;
import com.anyilanxin.kunpeng.gateway.Gateway;
import com.anyilanxin.kunpeng.gateway.grpc.gatewaydiscover.GatewayTopologyManagerImpl;
import com.anyilanxin.kunpeng.gateway.job.GatewayJobHub;
import com.anyilanxin.kunpeng.protocol.common.encoding.GatewayInfo;
import com.anyilanxin.kunpeng.protocol.gateway.GatewayLoggers;
import io.micrometer.core.instrument.MeterRegistry;
import org.agrona.CloseHelper;
import org.slf4j.Logger;

/**
 * 内嵌网关服务。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class EmbeddedGatewayService implements AutoCloseable {
  private final Gateway gateway;
  private final GatewayCfg gatewayCfg;
  private final AtomixCluster atomixCluster;
  private final BrokerClient brokerClient;
  private final ConcurrencyControl concurrencyControl;
  private static final Logger LOGGER = GatewayLoggers.GATEWAY_LOGGER;

  public EmbeddedGatewayService(
      final GatewayCfg gatewayCfg,
      final GatewayJobHub jobHub,
      final GatewayTopologyManagerImpl gatewayTopologyManager,
      final ActorSchedulingService actorScheduler,
      final ConcurrencyControl concurrencyControl,
      final BrokerClient brokerClient,
      final MeterRegistry meterRegistry,
      final AtomixCluster atomixCluster,
      final ClusterLeaderFoundService leaderService,
      final ClusterTopologyService topologyManager) {
    this.concurrencyControl = concurrencyControl;
    this.brokerClient = brokerClient;
    this.gatewayCfg = gatewayCfg;
    this.atomixCluster = atomixCluster;
    gateway =
        new Gateway(
            actorScheduler,
            gatewayCfg,
            atomixCluster,
            meterRegistry,
            leaderService,
            brokerClient,
            topologyManager,
            gatewayTopologyManager,
            jobHub);
  }

  @Override
  public void close() {
    // brokerClient/jobHub/拓扑视图由装配层持有并关闭，这里只关自己创建的网关
    CloseHelper.closeAll(
        error -> LOGGER.warn("Error occurred while shutting down embedded gateway", error),
        gateway);
  }

  public Gateway get() {
    return gateway;
  }

  public ActorFuture<Gateway> start() {
    // 网关发现通告: client 接入地址写入本成员属性（独立网关形态由装配侧通告，此处链内完成）
    GatewayInfo.advertise(
        atomixCluster.getMembershipService().getLocalMember().properties(),
        gatewayCfg.getNetwork().advertisedGrpcHost(),
        gatewayCfg.getNetwork().getGrpcPort());
    return gateway.start();
  }
}
