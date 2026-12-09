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
package com.anyilanxin.kunpeng.broker;

import com.anyilanxin.kunpeng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.kunpeng.broker.client.core.BrokerClient;
import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.configuration.broker.BrokerCfg;
import com.anyilanxin.kunpeng.configuration.cluster.ClusterCfg;
import com.anyilanxin.kunpeng.gateway.grpc.gatewaydiscover.GatewayTopologyManagerImpl;
import com.anyilanxin.kunpeng.gateway.job.GatewayJobHub;
import com.anyilanxin.kunpeng.sink.config.SinksConfig;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.BeanFactory;

/**
 * 由 Broker 直接管理的组件/actor 的上下文。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface BrokerContext {
  BrokerClient getBrokerClient();

  AtomixCluster getAtomixCluster();

  BeanFactory getBeanFactory();

  BrokerCfg getBrokerCfg();

  ClusterCfg getClusterCfg();

  /** 网关 job 中枢（装配层共享 bean 注入，REST 面与网关同一实例；未启用内嵌网关时为空） */
  GatewayJobHub getGatewayJobHub();

  /** grpc 面网关拓扑视图（装配层共享 bean 注入；未启用内嵌网关时为空） */
  GatewayTopologyManagerImpl getGatewayTopologyManager();

  ActorSchedulingService getActorSchedulingService();

  MeterRegistry getMeterRegistry();

  String getNodeId();

  SinksConfig getSinksConfig();

  /** 集群分区拓扑收集服务（双边共用的 dist bean，构造注入） */
  ClusterTopologyService getClusterTopologyService();
}
