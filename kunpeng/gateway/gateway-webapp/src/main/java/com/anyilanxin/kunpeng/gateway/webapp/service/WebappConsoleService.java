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
package com.anyilanxin.kunpeng.gateway.webapp.service;

import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.NODE_SOURCE_PROPERTY_KEY;

import com.anyilanxin.kunpeng.broker.client.admin.ClusterDispatchClient;
import com.anyilanxin.kunpeng.broker.client.core.BrokerResponse;
import com.anyilanxin.kunpeng.broker.client.dispatch.DispatchEventSubjects;
import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.cluster.cluster.Member;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.config.topology.PartitionMemberInfo;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.gateway.grpc.gatewaydiscover.GatewayTopologyManager;
import com.anyilanxin.kunpeng.gateway.job.GatewayJobHub;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.ExecutionRecordSerialize;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionBootstrapRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionConfigChangeRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionFreezeRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionJoinRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionLeaveRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionResumeRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionStopRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceDataTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceDataTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceDataTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.admin.query.AdminDispatchQueryResponseRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.business.dispatch.BusinessChangeResponseRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.business.query.BusinessDispatchQueryResponseRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionInfoMetaRecordValue;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionMemberMetaRecordValue;
import com.anyilanxin.kunpeng.protocol.admin.record.command.node.NodeOrdinalRecordValue;
import com.anyilanxin.kunpeng.protocol.gateway.GatewayConnectorRecord;
import com.anyilanxin.kunpeng.protocol.gateway.GatewayInfo;
import com.anyilanxin.kunpeng.utils.VersionUtil;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

/**
 * 控制台数据聚合服务：拓扑/分区（含 resourceId 实时视图）/job 流/网关/调度查询读本进程运行时视图与既有管理面查询链路； 调度操作（重新负载/改副本/改分区）走既有
 * BusinessDispatchClient 管理面链路。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Service
public class WebappConsoleService {
  private final ClusterTopologyService topologyService;
  private final GatewayTopologyManager gatewayTopologyManager;
  private final GatewayJobHub jobHub;
  private final ClusterDispatchClient dispatchClient;
  private final AtomixCluster atomixCluster;

  /** 集群事件流（replay 最新一条，后端 membership 变化实时推送前端刷新） */
  private final Sinks.Many<String> clusterEventSink = Sinks.many().replay().limit(1);

  /** 调度事件流：管理分区广播的调度状态变化（fire-and-forget），前端 SSE 订阅触发准实时刷新 */
  private final Sinks.Many<String> dispatchEventSink = Sinks.many().replay().limit(1);

  public WebappConsoleService(
      final ClusterTopologyService topologyService,
      final GatewayTopologyManager gatewayTopologyManager,
      final GatewayJobHub jobHub,
      final ClusterDispatchClient dispatchClient,
      final AtomixCluster atomixCluster) {
    this.topologyService = topologyService;
    this.gatewayTopologyManager = gatewayTopologyManager;
    this.jobHub = jobHub;
    this.dispatchClient = dispatchClient;
    this.atomixCluster = atomixCluster;
    atomixCluster
        .getMembershipService()
        .addListener(
            event ->
                clusterEventSink.tryEmitNext("membership:" + event.type().name().toLowerCase()));
    atomixCluster
        .getCommunicationService()
        .consume(
            DispatchEventSubjects.EVENT,
            bytes -> new String(bytes, StandardCharsets.UTF_8),
            dispatchEventSink::tryEmitNext,
            Runnable::run);
  }

  /** 调度事件 SSE 数据流（管理分区广播原样转发，载荷 = {plane,planId} 变动信号，前端收到后自行查询） */
  public Flux<String> dispatchEvents() {
    return dispatchEventSink.asFlux();
  }

  /** 控制台快照模型：broker 节点权威清单（注册表=管理分区元数据）×实时可达性（membership）×分区归属（管理元数据，在线叠加拓扑 role/health/term） */
  public List<BrokerSnapshotVo> brokerSnapshots() {
    final var admin = dispatchClient.adminDispatchQuery().join();
    final var business = dispatchClient.businessDispatchQuery().join();
    final Map<String, Member> members = new TreeMap<>();
    for (final Member member : atomixCluster.getMembershipService().getMembers()) {
      members.put(member.id().id(), member);
    }
    final Map<String, List<PartitionMemberInfo>> topologyByMember = new HashMap<>();
    for (final var entry : topologyService.getMemberPartitions().entrySet()) {
      topologyByMember.put(entry.getKey().id(), entry.getValue());
    }
    final Map<String, List<PartitionRef>> ownership = partitionOwnership(admin, business);
    final List<BrokerSnapshotVo> snapshots = new ArrayList<>();
    final Set<String> listed = new HashSet<>();
    // 权威清单：注册表成员（memberId + nodeOrdinal）；地址与可达性实时查 membership
    for (final NodeOrdinalRecordValue ordinal : registryOrdinals(admin)) {
      final String memberId = ordinal.getMemberId();
      final Member member = members.get(memberId);
      final boolean reachable = member != null && member.isReachable();
      snapshots.add(
          new BrokerSnapshotVo(
              memberId,
              member == null ? null : member.address().toString(),
              ordinal.getNodeOrdinal(),
              reachable ? STATE_ONLINE : STATE_OFFLINE,
              memberPartitions(memberId, reachable, ownership, topologyByMember)));
      listed.add(memberId);
    }
    // 注册表外但正承载分区的成员：注册链路滞后观察态
    for (final var entry : topologyByMember.entrySet()) {
      final String memberId = entry.getKey();
      if (listed.contains(memberId) || entry.getValue() == null || entry.getValue().isEmpty()) {
        continue;
      }
      final Member member = members.get(memberId);
      final boolean reachable = member != null && member.isReachable();
      final String nodeOrdinal =
          member == null ? null : member.properties().getProperty(NODE_SOURCE_PROPERTY_KEY);
      snapshots.add(
          new BrokerSnapshotVo(
              memberId,
              member == null ? null : member.address().toString(),
              nodeOrdinal == null ? -1 : Integer.parseInt(nodeOrdinal),
              reachable ? STATE_UNREGISTERED : STATE_OFFLINE,
              memberPartitions(memberId, reachable, ownership, topologyByMember)));
    }
    snapshots.sort(Comparator.comparingInt(BrokerSnapshotVo::nodeOrdinal));
    return snapshots;
  }

  private List<NodeOrdinalRecordValue> registryOrdinals(
      final BrokerResponse<AdminDispatchQueryResponseRecord> admin) {
    if (admin.isSuccess()
        && admin.getValue() != null
        && admin.getValue().getNodeOrdinalMeta() != null) {
      return admin.getValue().getNodeOrdinalMeta().getNodeOrdinals();
    }
    return List.of();
  }

  /** 分区归属（权威）：业务面（raft-partition 列表）+ 管理面（admin-partition 单分区）元数据投影为 memberId -> 副本列表 */
  private Map<String, List<PartitionRef>> partitionOwnership(
      final BrokerResponse<AdminDispatchQueryResponseRecord> admin,
      final BrokerResponse<BusinessDispatchQueryResponseRecord> business) {
    final List<PartitionInfoMetaRecordValue> metas = new ArrayList<>();
    if (business.isSuccess()
        && business.getValue() != null
        && business.getValue().getClusterMeta() != null) {
      metas.addAll(business.getValue().getClusterMeta().getMeta());
    }
    if (admin.isSuccess()
        && admin.getValue() != null
        && admin.getValue().getClusterMeta() != null
        && admin.getValue().getClusterMeta().getMeta() != null) {
      metas.add(admin.getValue().getClusterMeta().getMeta());
    }
    final Map<String, List<PartitionRef>> ownership = new HashMap<>();
    for (final PartitionInfoMetaRecordValue meta : metas) {
      for (final PartitionMemberMetaRecordValue member : meta.getPartitionMembers()) {
        ownership
            .computeIfAbsent(member.getMemberId(), key -> new ArrayList<>())
            .add(new PartitionRef(meta.getPartitionGroup(), meta.getPartitionId()));
      }
    }
    return ownership;
  }

  /** 单节点分区列表：元数据归属为基线，在线时叠加拓扑 role/health/term；离线节点分区一律标 UNHEALTHY */
  private List<PartitionSnapshotVo> memberPartitions(
      final String memberId,
      final boolean reachable,
      final Map<String, List<PartitionRef>> ownership,
      final Map<String, List<PartitionMemberInfo>> topologyByMember) {
    final Map<String, PartitionMemberInfo> topologyIndex = new HashMap<>();
    final List<PartitionMemberInfo> infos = topologyByMember.get(memberId);
    if (infos != null) {
      for (final PartitionMemberInfo info : infos) {
        topologyIndex.put(info.getPartitionId().group() + ":" + info.getPartitionId().id(), info);
      }
    }
    final List<PartitionSnapshotVo> partitions = new ArrayList<>();
    final Set<String> covered = new HashSet<>();
    for (final PartitionRef ref : ownership.getOrDefault(memberId, List.of())) {
      covered.add(ref.group() + ":" + ref.id());
      final PartitionMemberInfo info = topologyIndex.get(ref.group() + ":" + ref.id());
      partitions.add(
          info == null
              ? new PartitionSnapshotVo(
                  ref.group(),
                  ref.id(),
                  "INACTIVE",
                  reachable ? "UNKNOWN" : "UNHEALTHY",
                  0,
                  -1,
                  List.of())
              : partitionSnapshot(info, reachable));
    }
    for (final PartitionMemberInfo info : topologyIndex.values()) {
      final String key = info.getPartitionId().group() + ":" + info.getPartitionId().id();
      if (!covered.contains(key)) {
        partitions.add(partitionSnapshot(info, reachable));
      }
    }
    partitions.sort(
        Comparator.comparing(PartitionSnapshotVo::group).thenComparingInt(PartitionSnapshotVo::id));
    return partitions;
  }

  private PartitionSnapshotVo partitionSnapshot(
      final PartitionMemberInfo info, final boolean reachable) {
    return new PartitionSnapshotVo(
        info.getPartitionId().group(),
        info.getPartitionId().id(),
        info.getRole().name(),
        reachable ? info.getHealth().name() : "UNHEALTHY",
        info.getTerm(),
        info.getResourceId(),
        info.getProxiedResourceIds() == null
            ? List.of()
            : List.copyOf(info.getProxiedResourceIds()));
  }

  /** 集群事件流（membership 增删/可达性变化），SSE 推送用 */
  public Flux<String> clusterEvents() {
    return clusterEventSink.asFlux();
  }

  private static final String STATE_ONLINE = "ONLINE";
  private static final String STATE_OFFLINE = "OFFLINE";
  private static final String STATE_UNREGISTERED = "UNREGISTERED";

  private record PartitionRef(String group, int id) {}

  /** 控制台快照模型：本网关 Worker 连接与订阅关系（单网关进程视角；broker 内嵌网关即本节点网关） */
  public List<JobWorkerSnapshotVo> workerSnapshots() {
    final Member local = atomixCluster.getMembershipService().getLocalMember();
    final String memberId = local.id().id();
    final String address = local.address().toString();
    final Map<String, List<GatewayJobHub.StreamInfo>> streamsByType = new TreeMap<>();
    for (final var info : jobHub.describe()) {
      streamsByType.computeIfAbsent(info.jobType(), key -> new ArrayList<>()).add(info);
    }
    final List<GatewayConnectionVo> connections = new ArrayList<>();
    final List<JobSubscriptionVo> subscriptions = new ArrayList<>();
    for (final var entry : streamsByType.entrySet()) {
      final List<WorkerSessionVo> sessions = new ArrayList<>();
      final List<SubscriptionSessionVo> subscriptionSessions = new ArrayList<>();
      for (final var info : entry.getValue()) {
        sessions.add(
            new WorkerSessionVo(
                info.streamId(),
                info.worker(),
                info.capacity(),
                info.tenantIds(),
                info.fetchVariables()));
        subscriptionSessions.add(
            new SubscriptionSessionVo(memberId, address, info.streamId(), info.worker()));
      }
      connections.add(new GatewayConnectionVo(entry.getKey(), sessions));
      subscriptions.add(new JobSubscriptionVo(entry.getKey(), subscriptionSessions));
    }
    return List.of(
        new JobWorkerSnapshotVo(
            new GatewaySnapshotVo(memberId, address, nodeOrdinal(local), connections),
            subscriptions));
  }

  private static int nodeOrdinal(final Member member) {
    final String value = member.properties().getProperty(NODE_SOURCE_PROPERTY_KEY);
    if (value == null) {
      throw new IllegalStateException("Node source id not initialized for member " + member.id());
    }
    return Integer.parseInt(value);
  }

  /** 总览关键数字 */
  public OverviewVo overview() {
    final var partitions = distinctPartitions();
    int frozen = 0;
    for (final PartitionId id : partitions) {
      if (topologyService.isPartitionFrozen(id)) {
        frozen++;
      }
    }
    return new OverviewVo(
        topologyService.getMemberPartitions().size(),
        VersionUtil.getVersion(),
        partitions.size(),
        topologyService.getActivityPartitionIds().size(),
        gatewayTopologyManager.getGateways().size(),
        topologyService.getTopologyVersion(),
        frozen);
  }

  /** 拓扑矩阵：broker 维度 + 分区维度（含 raft 成员、leader、resourceId） */
  public TopologyVo topology() {
    final Map<String, List<BrokerPartitionRef>> brokers = new TreeMap<>();
    for (final var entry : topologyService.getMemberPartitions().entrySet()) {
      final List<PartitionMemberInfo> infos = entry.getValue();
      if (infos == null || infos.isEmpty()) {
        continue;
      }
      final List<BrokerPartitionRef> refs = new ArrayList<>();
      for (final PartitionMemberInfo info : infos) {
        refs.add(
            new BrokerPartitionRef(
                info.getPartitionId().group(),
                info.getPartitionId().id(),
                info.getRole().name(),
                info.getHealth().name()));
      }
      refs.sort(
          Comparator.comparing(BrokerPartitionRef::group)
              .thenComparingInt(BrokerPartitionRef::partitionId));
      brokers.put(entry.getKey().id(), refs);
    }
    final List<PartitionVo> partitions =
        distinctPartitions().stream().map(this::partitionDetail).toList();
    return new TopologyVo(
        brokers.entrySet().stream().map(e -> new BrokerVo(e.getKey(), e.getValue())).toList(),
        partitions);
  }

  /** 分区详情：raft 成员/leader/业务地址/resourceId/proxiedResourceIds/冻结态/任期 */
  public PartitionVo partition(final String group, final int id) {
    return partitionDetail(PartitionId.from(group, id));
  }

  /** 网关发现列表 */
  public List<GatewayVo> gateways() {
    return gatewayTopologyManager.getGateways().stream()
        .map(
            info ->
                new GatewayVo(
                    info.getNodeId(),
                    info.getVersion(),
                    info.getGrpcAddress(),
                    info.isAllowClientDiscovery()))
        .toList();
  }

  /** 网关负载快照单条：查询失败连接数记 -1（前端显示查询失败，事实呈现） */
  public record GatewayLoadSnapshotVo(String grpcAddress, String nodeId, int connectorNum) {}

  /** 全网关负载快照：本地直读 + 远端经 manage 消息链，逐网关独立成败 */
  public List<GatewayLoadSnapshotVo> gatewayLoadSnapshots() {
    final List<GatewayLoadSnapshotVo> snapshots = new ArrayList<>();
    for (final GatewayInfo info : gatewayTopologyManager.getGateways()) {
      try {
        final GatewayConnectorRecord record =
            gatewayTopologyManager.getGatewayLoad(info.getGrpcAddress()).get(10, TimeUnit.SECONDS);
        snapshots.add(
            new GatewayLoadSnapshotVo(
                info.getGrpcAddress(), record.nodeId(), record.connectorNum()));
      } catch (final Exception e) {
        snapshots.add(new GatewayLoadSnapshotVo(info.getGrpcAddress(), info.getNodeId(), -1));
      }
    }
    return snapshots;
  }

  /** 网关负载 SSE 流：订阅驱动、每 5s 推一次全网关快照（首推立即），无人订阅零采样 */
  public Flux<ServerSentEvent<List<GatewayLoadSnapshotVo>>> gatewayLoadStream() {
    return Flux.interval(Duration.ZERO, Duration.ofSeconds(5))
        .concatMap(tick -> Mono.fromSupplier(this::gatewayLoadSnapshots))
        .map(
            data ->
                ServerSentEvent.<List<GatewayLoadSnapshotVo>>builder()
                    .event("gateway-load")
                    .data(data)
                    .build());
  }

  /** 本网关 job 流合并视图（actuator jobstreams 对等形状：gateway 连接 + 订阅关系，按 jobType 分组） */
  public JobStreamsVo jobStreams() {
    final List<JobWorkerSnapshotVo> snapshots = workerSnapshots();
    final Map<String, List<WorkerSessionVo>> connectionsByType = new TreeMap<>();
    final Map<String, List<SubscriptionSessionVo>> subscriptionsByType = new TreeMap<>();
    GatewaySnapshotVo gateway = null;
    for (final JobWorkerSnapshotVo snapshot : snapshots) {
      if (gateway == null) {
        gateway = snapshot.gateway();
      }
      for (final GatewayConnectionVo connection : snapshot.gateway().connections()) {
        connectionsByType
            .computeIfAbsent(connection.jobType(), key -> new ArrayList<>())
            .addAll(connection.sessions());
      }
      for (final JobSubscriptionVo subscription : snapshot.subscriptions()) {
        subscriptionsByType
            .computeIfAbsent(subscription.jobType(), key -> new ArrayList<>())
            .addAll(subscription.sessions());
      }
    }
    if (gateway == null) {
      final Member local = atomixCluster.getMembershipService().getLocalMember();
      gateway =
          new GatewaySnapshotVo(
              local.id().id(), local.address().toString(), nodeOrdinal(local), List.of());
    }
    return new JobStreamsVo(
        new GatewaySnapshotVo(
            gateway.memberId(),
            gateway.address(),
            gateway.nodeOrdinal(),
            connectionsByType.entrySet().stream()
                .map(entry -> new GatewayConnectionVo(entry.getKey(), entry.getValue()))
                .toList()),
        subscriptionsByType.entrySet().stream()
            .map(entry -> new JobSubscriptionVo(entry.getKey(), entry.getValue()))
            .toList());
  }

  /** 调度查询聚合：业务面（clusterMeta+最新计划+执行明细）+ 管理面（admin 元数据+计划） */
  public DispatchVo dispatch() {
    final var business = dispatchClient.businessDispatchQuery().join();
    final var admin = dispatchClient.adminDispatchQuery().join();
    return new DispatchVo(
        business.isSuccess() && business.getValue() != null
            ? BusinessDispatch.of(business.getValue())
            : null,
        admin.isSuccess() && admin.getValue() != null ? AdminDispatch.of(admin.getValue()) : null);
  }

  /** 业务集群重新负载：apply=false 仅生成调度计划预览，不下发执行 */
  public CompletableFuture<DispatchOpVo> dispatchBalance(final boolean apply) {
    return toOpVo("businessClusterBalance", dispatchClient.businessClusterBalance(apply));
  }

  /** 修改业务集群副本因子：apply=false 仅生成调度计划预览 */
  public CompletableFuture<DispatchOpVo> dispatchChangeReplication(
      final int expectReplicationFactor, final boolean apply) {
    return toOpVo(
        "businessChangeReplication",
        dispatchClient.businessChangeReplication(expectReplicationFactor, apply));
  }

  /** 修改业务集群分区数量：apply=false 仅生成调度计划预览 */
  public CompletableFuture<DispatchOpVo> dispatchChangePartitions(
      final int expectPartitionsCount, final boolean apply) {
    return toOpVo(
        "businessChangePartition",
        dispatchClient.businessChangePartition(expectPartitionsCount, apply));
  }

  private CompletableFuture<DispatchOpVo> toOpVo(
      final String operation,
      final CompletableFuture<BrokerResponse<BusinessChangeResponseRecord>> future) {
    return future
        .thenApply(
            response ->
                new DispatchOpVo(
                    operation,
                    response.isSuccess(),
                    response.code(),
                    response.message(),
                    response.isSuccess() && response.getValue() != null
                        ? DispatchPlanVo.of(response.getValue().getDispatchPlan())
                        : null,
                    response.isSuccess() && response.getValue() != null
                        ? ClusterMetaVo.of(response.getValue().getClusterMeta())
                        : null))
        .exceptionally(
            cause -> {
              final Throwable root = cause.getCause() == null ? cause : cause.getCause();
              return new DispatchOpVo(
                  operation,
                  false,
                  -1,
                  root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage(),
                  null,
                  null);
            });
  }

  private PartitionVo partitionDetail(final PartitionId id) {
    final List<PartitionMemberVo> members =
        topologyService.getPartitionMemberInfo(id).stream()
            .map(
                info ->
                    new PartitionMemberVo(
                        info.getMemberId().id(),
                        info.getRole().name(),
                        info.getHealth().name(),
                        info.getTerm(),
                        info.getResourceId(),
                        info.getProxiedResourceIds() == null
                            ? List.of()
                            : List.copyOf(info.getProxiedResourceIds())))
            .sorted(Comparator.comparing(PartitionMemberVo::memberId))
            .toList();
    final var leader = topologyService.getPartitionLeader(id);
    final var address = topologyService.getPartitionBusinessAddress(id);
    return new PartitionVo(
        id.group(),
        id.id(),
        leader == null ? null : leader.id(),
        members,
        topologyService.getPartitionResourceId(id),
        topologyService.getActivityPartitionIds().contains(id.id()),
        topologyService.isPartitionFrozen(id),
        address == null ? null : address.toString());
  }

  private List<PartitionId> distinctPartitions() {
    final Map<String, PartitionId> ids = new TreeMap<>();
    for (final var entry : topologyService.getMemberPartitions().entrySet()) {
      final List<PartitionMemberInfo> infos = entry.getValue();
      if (infos == null) {
        continue;
      }
      for (final PartitionMemberInfo info : infos) {
        final PartitionId pid = info.getPartitionId();
        ids.putIfAbsent(pid.group() + ":" + pid.id(), pid);
      }
    }
    return List.copyOf(ids.values());
  }

  // ===== 视图记录 =====

  /** 前端节点/分区矩阵快照：broker 节点（state=ONLINE/OFFLINE/UNREGISTERED；离线成员 address 可能为 null） */
  public record BrokerSnapshotVo(
      String memberId,
      String address,
      @JsonProperty("nodeSourceId") int nodeOrdinal,
      String state,
      List<PartitionSnapshotVo> partitions) {}

  /** 前端节点/分区矩阵快照：单个分区副本 */
  public record PartitionSnapshotVo(
      String group,
      int id,
      String role,
      String health,
      long term,
      @JsonProperty("sourceId") int resourceId,
      @JsonProperty("agentSourceIds") List<Integer> proxiedResourceIds) {}

  /** 前端 Worker 页快照：网关与其订阅镜像 */
  public record JobWorkerSnapshotVo(
      GatewaySnapshotVo gateway, List<JobSubscriptionVo> subscriptions) {}

  /** 前端 Worker 页快照：网关 */
  public record GatewaySnapshotVo(
      String memberId,
      String address,
      @JsonProperty("nodeSourceId") int nodeOrdinal,
      List<GatewayConnectionVo> connections) {}

  /** 前端 Worker 页快照：按 jobType 分组的连接 */
  public record GatewayConnectionVo(String jobType, List<WorkerSessionVo> sessions) {}

  /** 前端 Worker 页快照：Worker 会话 */
  public record WorkerSessionVo(
      long sessionId,
      String worker,
      int capacity,
      List<String> tenantIds,
      List<String> fetchVariables) {}

  /** 前端 Worker 页快照：jobType 订阅关系 */
  public record JobSubscriptionVo(String jobType, List<SubscriptionSessionVo> sessions) {}

  /** 前端 Worker 页快照：订阅会话 */
  public record SubscriptionSessionVo(
      String gateway, String address, long sessionId, String worker) {}

  /** 总览：集群规模/版本/分区数/活动分区/网关数/拓扑版本/冻结分区数 */
  public record OverviewVo(
      int clusterSize,
      String version,
      int partitionsCount,
      int activePartitions,
      int gateways,
      long topologyVersion,
      int frozenPartitions) {}

  /** broker 节点：成员 id + 其承载分区角色/健康引用 */
  public record BrokerVo(String memberId, List<BrokerPartitionRef> partitions) {}

  /** 拓扑矩阵：broker 维度视图 + 分区维度详情列表 */
  public record TopologyVo(List<BrokerVo> brokers, List<PartitionVo> partitions) {}

  /** broker 维度分区引用 */
  public record BrokerPartitionRef(String group, int partitionId, String role, String health) {}

  /** 分区详情 */
  public record PartitionVo(
      String group,
      int partitionId,
      String leader,
      List<PartitionMemberVo> members,
      @JsonProperty("sourceId") int resourceId,
      boolean active,
      boolean frozen,
      String businessAddress) {}

  /** 分区 raft 成员明细（含成员侧 resourceId/proxiedResourceIds 视角） */
  public record PartitionMemberVo(
      String memberId,
      String role,
      String health,
      long term,
      @JsonProperty("sourceId") int resourceId,
      @JsonProperty("agentSourceIds") List<Integer> proxiedResourceIds) {}

  /** 网关接入信息 */
  public record GatewayVo(
      String nodeId, String version, String grpcAddress, boolean allowClientDiscovery) {}

  /** 网关负载 */

  /** job 流合并视图（actuator jobstreams 对等形状） */
  public record JobStreamsVo(GatewaySnapshotVo gateway, List<JobSubscriptionVo> subscriptions) {}

  /** 调度查询聚合结果 */
  public record DispatchVo(BusinessDispatch business, AdminDispatch admin) {}

  /** 调度操作结果：成功时携带生成的调度计划与最新集群元数据；失败时 message 为原因 */
  public record DispatchOpVo(
      String operation,
      boolean success,
      int code,
      String message,
      DispatchPlanVo dispatchPlan,
      ClusterMetaVo clusterMeta) {}

  /** 业务面调度查询：元数据 + 最新计划（含执行明细） */
  public record BusinessDispatch(ClusterMetaVo clusterMeta, DispatchPlanVo dispatchPlan) {
    static BusinessDispatch of(
        final com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.business.query
                .BusinessDispatchQueryResponseRecord
            record) {
      return new BusinessDispatch(
          ClusterMetaVo.of(record.getClusterMeta()),
          record.getDispatchPlan() == null ? null : DispatchPlanVo.of(record.getDispatchPlan()));
    }
  }

  /** 管理面调度查询：元数据 + 计划 */
  public record AdminDispatch(AdminClusterMetaVo clusterMeta, AdminDispatchPlanVo dispatchPlan) {
    static AdminDispatch of(
        final com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.admin.query
                .AdminDispatchQueryResponseRecord
            record) {
      return new AdminDispatch(
          AdminClusterMetaVo.of(record.getClusterMeta()),
          record.getDispatchPlan() == null
              ? null
              : AdminDispatchPlanVo.of(record.getDispatchPlan()));
    }
  }

  /** 业务面集群元数据 */
  public record ClusterMetaVo(
      int version,
      int replicationFactor,
      int currentReplicationFactor,
      int currentPartitionCount,
      long createTime,
      long updateTime,
      List<PartitionInfoMetaVo> meta,
      List<PartitionInfoMetaVo> lastMeta) {
    static ClusterMetaVo of(final BusinessClusterMetaRecord record) {
      if (record == null) {
        return null;
      }
      return new ClusterMetaVo(
          record.getVersion(),
          record.getReplicationFactor(),
          record.getCurrentReplicationFactor(),
          record.getCurrentPartitionCount(),
          record.getCreateTime(),
          record.getUpdateTime(),
          record.meta().stream().map(PartitionInfoMetaVo::of).toList(),
          record.getLastMeta().stream().map(PartitionInfoMetaVo::of).toList());
    }
  }

  /** 管理面集群元数据（管理面单分区） */
  public record AdminClusterMetaVo(
      int version,
      int replicationFactor,
      int currentReplicationFactor,
      long createTime,
      long updateTime,
      PartitionInfoMetaVo meta,
      PartitionInfoMetaVo lastMeta) {
    static AdminClusterMetaVo of(final AdminClusterMetaRecord record) {
      if (record == null) {
        return null;
      }
      return new AdminClusterMetaVo(
          record.getVersion(),
          record.getReplicationFactor(),
          record.getCurrentReplicationFactor(),
          record.getCreateTime(),
          record.getUpdateTime(),
          PartitionInfoMetaVo.of(record.getMeta()),
          PartitionInfoMetaVo.of(record.getLastMeta()));
    }
  }

  /** 调度计划（业务面） */
  public record DispatchPlanVo(
      long dispatchPlanId,
      String dispatchPlanType,
      String dispatchState,
      boolean applyPlan,
      boolean initialize,
      int oldPartitionsCount,
      int expectPartitionsCount,
      int oldReplicationFactor,
      int expectReplicationFactor,
      List<DispatchExecutionVo> executionPlan,
      List<PartitionInfoMetaVo> meta,
      List<PartitionInfoMetaVo> oldMeta,
      @JsonProperty("transferSourceId") List<Integer> transferResourceId) {
    static DispatchPlanVo of(final BusinessDispatchPlanRecord record) {
      return new DispatchPlanVo(
          record.getDispatchPlanId(),
          enumName(record.getDispatchPlanType()),
          enumName(record.getDispatchState()),
          record.isApplyPlan(),
          record.isInitialize(),
          record.getOldPartitionsCount(),
          record.getExpectPartitionsCount(),
          record.getOldReplicationFactor(),
          record.getExpectReplicationFactor(),
          record.executionPlan().stream().map(DispatchExecutionVo::of).toList(),
          record.meta().stream().map(PartitionInfoMetaVo::of).toList(),
          record.getOldMeta().stream().map(PartitionInfoMetaVo::of).toList(),
          record.getTransferResourceId());
    }
  }

  /** 调度计划（管理面） */
  public record AdminDispatchPlanVo(
      long dispatchPlanId,
      String dispatchPlanType,
      String dispatchState,
      boolean applyPlan,
      boolean initialize,
      int oldReplicationFactor,
      int expectReplicationFactor,
      List<DispatchExecutionVo> executionPlan,
      PartitionInfoMetaVo meta,
      PartitionInfoMetaVo oldMeta) {
    static AdminDispatchPlanVo of(final AdminDispatchPlanRecord record) {
      return new AdminDispatchPlanVo(
          record.getDispatchPlanId(),
          enumName(record.getDispatchPlanType()),
          enumName(record.getDispatchState()),
          record.isApplyPlan(),
          record.isInitialize(),
          record.getOldReplicationFactor(),
          record.getExpectReplicationFactor(),
          record.executionPlan().stream().map(DispatchExecutionVo::ofAdmin).toList(),
          PartitionInfoMetaVo.of(record.getMeta()),
          PartitionInfoMetaVo.of(record.getOldMeta()));
    }
  }

  /** 执行明细 */
  public record DispatchExecutionVo(
      long dispatchPlanExecutionId,
      int executionOrder,
      String state,
      String memberId,
      String message,
      long startTime,
      long endTime,
      long dueDate,
      long remaining,
      String planType,
      String executionType,
      int partitionId) {
    static DispatchExecutionVo of(final BusinessDispatchPlanExecutionRecord record) {
      return new DispatchExecutionVo(
          record.getDispatchPlanExecutionId(),
          record.getExecutionOrder(),
          enumName(record.getDispatchExecutionState()),
          record.getDispatchMemberId(),
          record.getDispatchMessage(),
          record.getDispatchStartTime(),
          record.getDispatchEndTime(),
          record.getDueDate(),
          record.getDispatchRemaining(),
          enumName(record.getDispatchPlanType()),
          enumName(record.getExecutionType()),
          executionPartitionId(record.getPlanData(), record.getExecutionType()));
    }

    static DispatchExecutionVo ofAdmin(
        final com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin
                .AdminDispatchPlanExecutionRecord
            record) {
      return new DispatchExecutionVo(
          record.getDispatchPlanExecutionId(),
          record.getExecutionOrder(),
          enumName(record.getDispatchExecutionState()),
          record.getDispatchMemberId(),
          record.getDispatchMessage(),
          record.getDispatchStartTime(),
          record.getDispatchEndTime(),
          record.getDueDate(),
          -1L,
          null,
          enumName(record.getExecutionType()),
          executionPartitionId(record.getPlanData(), record.getExecutionType()));
    }
  }

  /**
   * 执行负载携带的分区号：引导/加入负载取自其分区拓扑，其余类型为记录自身的分区 id 字段（资源标识转移类为资源落点分区）。 执行明细簿记本身不带分区身份，分区号只存在于 PLAN_DATA
   * 负载内。
   */
  private static int executionPartitionId(
      final byte[] planData, final PartitionExecutionType type) {
    final var payload = ExecutionRecordSerialize.decode(planData, type);
    return switch (payload) {
      case PartitionBootstrapRecord bootstrap -> bootstrap.getPartitionMeta().getPartitionId();
      case PartitionJoinRecord join -> join.getPartitionMeta().getPartitionId();
      case PartitionLeaveRecord leave -> leave.getPartitionId();
      case PartitionStopRecord stop -> stop.getPartitionId();
      case PartitionConfigChangeRecord configChange -> configChange.getPartitionId();
      case PartitionFreezeRecord freeze -> freeze.getPartitionId();
      case PartitionResumeRecord resume -> resume.getPartitionId();
      case PartitionLeaveResourceDataTransferRecord leaveDataTransfer ->
          leaveDataTransfer.getPartitionId();
      case PartitionLeaveResourceTransferRecord leaveTransfer -> leaveTransfer.getPartitionId();
      case PartitionBootstrapResourceDataTransferRecord bootstrapDataTransfer ->
          bootstrapDataTransfer.getPartitionId();
      case PartitionBootstrapResourceTransferRecord bootstrapTransfer ->
          bootstrapTransfer.getPartitionId();
      case PartitionResourceDataTransferRecord resourceDataTransfer ->
          resourceDataTransfer.getPartitionId();
      case PartitionResourceTransferRecord resourceTransfer -> resourceTransfer.getPartitionId();
      default -> throw new IllegalStateException("unsupported plan payload: " + payload.getClass());
    };
  }

  /** 目标拓扑分区元数据 */
  public record PartitionInfoMetaVo(
      String partitionGroup,
      int partitionId,
      int targetPriority,
      String primaryMemberId,
      List<PartitionMemberMetaVo> partitionMembers) {
    static PartitionInfoMetaVo of(final PartitionInfoMetaRecordValue record) {
      if (record == null) {
        return null;
      }
      return new PartitionInfoMetaVo(
          record.getPartitionGroup(),
          record.getPartitionId(),
          record.getTargetPriority(),
          record.getPrimaryMemberId(),
          record.getPartitionMembers().stream()
              .map(m -> new PartitionMemberMetaVo(m.getMemberId(), m.getPriority()))
              .toList());
    }
  }

  /** 目标拓扑分区成员 */
  public record PartitionMemberMetaVo(String memberId, int priority) {}

  private static String enumName(final Enum<?> value) {
    return value == null ? null : value.name();
  }
}
