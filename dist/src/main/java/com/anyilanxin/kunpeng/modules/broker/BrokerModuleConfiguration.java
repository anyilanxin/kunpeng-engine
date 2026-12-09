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
package com.anyilanxin.kunpeng.modules.broker;

import com.anyilanxin.kunpeng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.kunpeng.broker.Broker;
import com.anyilanxin.kunpeng.broker.client.core.BrokerClient;
import com.anyilanxin.kunpeng.broker.monitoring.DefaultMonitoringSnapshotService;
import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.cluster.cluster.monitoring.MonitoringSnapshotService;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.gateway.grpc.gatewaydiscover.GatewayTopologyManagerImpl;
import com.anyilanxin.kunpeng.gateway.job.GatewayJobHub;
import com.anyilanxin.kunpeng.modules.broker.configuration.BrokerPropertiesConfiguration;
import com.anyilanxin.kunpeng.modules.common.configuration.ClusterPropertiesConfiguration;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * broker 模块装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Configuration(proxyBeanMethods = false)
@ComponentScan(
    basePackages = {
      "com.anyilanxin.kunpeng.modules.broker",
      "com.anyilanxin.kunpeng.modules.common",
    })
@EnableAutoConfiguration
@Profile("broker")
public class BrokerModuleConfiguration {
  private final ActorSchedulingService schedulingService;
  private final BrokerPropertiesConfiguration.BrokerProperties brokerProperties;
  private final ClusterPropertiesConfiguration.ClusterProperties clusterProperties;
  private final AtomixCluster atomixCluster;
  private final MeterRegistry meterRegistry;
  private final ApplicationContext applicationContext;
  private final BrokerClient brokerClient;
  private final ClusterTopologyService clusterTopologyService;

  @Autowired
  public BrokerModuleConfiguration(
      final BrokerPropertiesConfiguration.BrokerProperties brokerProperties,
      final ClusterPropertiesConfiguration.ClusterProperties clusterProperties,
      final ActorSchedulingService schedulingService,
      final AtomixCluster atomixCluster,
      final MeterRegistry meterRegistry,
      final BrokerClient brokerClient,
      final ApplicationContext applicationContext,
      final ClusterTopologyService clusterTopologyService) {
    this.brokerClient = brokerClient;
    this.brokerProperties = brokerProperties;
    this.clusterProperties = clusterProperties;
    this.atomixCluster = atomixCluster;
    this.schedulingService = schedulingService;
    this.meterRegistry = meterRegistry;
    this.applicationContext = applicationContext;
    this.clusterTopologyService = clusterTopologyService;
  }

  @Bean(destroyMethod = "close")
  public Broker broker(
      final ObjectProvider<GatewayJobHub> gatewayJobHub,
      final ObjectProvider<GatewayTopologyManagerImpl> gatewayTopologyManager) {
    final Broker broker =
        new Broker(
            applicationContext,
            schedulingService,
            clusterProperties,
            brokerProperties,
            gatewayJobHub.getIfAvailable(),
            gatewayTopologyManager.getIfAvailable(),
            atomixCluster,
            brokerClient,
            meterRegistry,
            clusterTopologyService);
    // 阻塞至引导链完成（含内嵌网关），启动失败快速抛出
    broker.start().join();
    return broker;
  }

  /** 节点监控快照：broker 进程读时采样持有观察窗，并应答跨节点单播拉取（Web 控制台消费） */
  @Bean(initMethod = "register", destroyMethod = "unregister")
  public MonitoringSnapshotService monitoringSnapshotService() {
    return new DefaultMonitoringSnapshotService(meterRegistry, atomixCluster);
  }
}
