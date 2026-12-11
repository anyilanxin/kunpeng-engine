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
package com.anyilanxin.orcheng.broker;

import static java.util.Objects.requireNonNull;

import com.anyilanxin.orcheng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.orcheng.broker.client.core.BrokerClient;
import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.configuration.broker.BrokerCfg;
import com.anyilanxin.orcheng.configuration.cluster.ClusterCfg;
import com.anyilanxin.orcheng.gateway.grpc.gatewaydiscover.GatewayTopologyManagerImpl;
import com.anyilanxin.orcheng.gateway.job.GatewayJobHub;
import com.anyilanxin.orcheng.sink.config.SinksConfig;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.BeanFactory;

/**
 * BrokerContext 的实现类，持有 AtomixCluster 与 API 消息服务。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
final class BrokerContextImpl implements BrokerContext {

  private final AtomixCluster atomixCluster;
  private final BrokerCfg brokerCfg;
  private final ClusterCfg clusterCfg;
  // 网关面共享件可空：装配层仅在启用内嵌网关时提供对应 bean
  private final GatewayJobHub gatewayJobHub;
  private final GatewayTopologyManagerImpl gatewayTopologyManager;
  private final ActorSchedulingService schedulingService;
  private final MeterRegistry meterRegistry;
  private final BeanFactory beanFactory;
  private final SinksConfig sinksConfig;
  private final BrokerClient brokerClient;
  private final ClusterTopologyService clusterTopologyService;

  BrokerContextImpl(
      final BrokerClient brokerClient,
      final AtomixCluster atomixCluster,
      final BrokerCfg brokerCfg,
      final ClusterCfg clusterCfg,
      final GatewayJobHub gatewayJobHub,
      final GatewayTopologyManagerImpl gatewayTopologyManager,
      final ActorSchedulingService schedulingService,
      final MeterRegistry meterRegistry,
      final BeanFactory beanFactory,
      final SinksConfig sinksConfig,
      final ClusterTopologyService clusterTopologyService) {
    this.brokerClient = requireNonNull(brokerClient);
    this.atomixCluster = requireNonNull(atomixCluster);
    this.brokerCfg = requireNonNull(brokerCfg);
    this.clusterCfg = requireNonNull(clusterCfg);
    this.gatewayJobHub = gatewayJobHub;
    this.gatewayTopologyManager = gatewayTopologyManager;
    this.schedulingService = requireNonNull(schedulingService);
    this.meterRegistry = meterRegistry;
    this.beanFactory = beanFactory;
    this.sinksConfig = sinksConfig;
    this.clusterTopologyService = requireNonNull(clusterTopologyService);
  }

  @Override
  public AtomixCluster getAtomixCluster() {
    return atomixCluster;
  }

  @Override
  public BeanFactory getBeanFactory() {
    return beanFactory;
  }

  @Override
  public BrokerCfg getBrokerCfg() {
    return brokerCfg;
  }

  @Override
  public ClusterCfg getClusterCfg() {
    return clusterCfg;
  }

  @Override
  public GatewayJobHub getGatewayJobHub() {
    return gatewayJobHub;
  }

  @Override
  public GatewayTopologyManagerImpl getGatewayTopologyManager() {
    return gatewayTopologyManager;
  }

  @Override
  public ActorSchedulingService getActorSchedulingService() {
    return schedulingService;
  }

  @Override
  public MeterRegistry getMeterRegistry() {
    return meterRegistry;
  }

  @Override
  public String getNodeId() {
    return clusterCfg.getNodeId();
  }

  @Override
  public SinksConfig getSinksConfig() {
    return sinksConfig;
  }

  @Override
  public BrokerClient getBrokerClient() {
    return brokerClient;
  }

  @Override
  public ClusterTopologyService getClusterTopologyService() {
    return clusterTopologyService;
  }
}
