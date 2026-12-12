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
package com.anyilanxin.orcheng.broker.business;

import static com.anyilanxin.orcheng.cluster.config.BusinessResourceMetaUtils.*;
import static com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.ExecutionRecordSerialize.decode;
import static com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionType.getTopic;

import com.anyilanxin.orcheng.actor.runtime.Actor;
import com.anyilanxin.orcheng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.actor.scheduling.TimerClock;
import com.anyilanxin.orcheng.broker.BrokerLoggers;
import com.anyilanxin.orcheng.broker.business.raft.BusinessPartitionService;
import com.anyilanxin.orcheng.broker.business.raft.BusinessPartitionStartupContext;
import com.anyilanxin.orcheng.broker.business.raft.BusinessRaftSnapshotProvider;
import com.anyilanxin.orcheng.broker.business.raft.step.transition.BusinessTransitionContent;
import com.anyilanxin.orcheng.broker.commandapi.CommandApiServiceImpl;
import com.anyilanxin.orcheng.broker.jobstream.JobStreamDispatcher;
import com.anyilanxin.orcheng.broker.leaderbalance.LeaderBalanceSubjects;
import com.anyilanxin.orcheng.broker.leaderbalance.LeaderBalanceTransferRequest;
import com.anyilanxin.orcheng.broker.leaderbalance.LeaderBalanceTransferResponse;
import com.anyilanxin.orcheng.broker.topology.TopologyManager;
import com.anyilanxin.orcheng.cluster.business.PartitionService;
import com.anyilanxin.orcheng.cluster.business.RaftPartitionFactory;
import com.anyilanxin.orcheng.cluster.business.step.transition.PartitionTransition;
import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;
import com.anyilanxin.orcheng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.cluster.cluster.leaderfound.ClusterLeaderFoundService;
import com.anyilanxin.orcheng.cluster.cluster.messaging.ClusterCommunicationService;
import com.anyilanxin.orcheng.cluster.cluster.messaging.MessagingService;
import com.anyilanxin.orcheng.cluster.config.ClusterMetaStore;
import com.anyilanxin.orcheng.cluster.config.ClusterRaftConfiguration;
import com.anyilanxin.orcheng.cluster.config.DispatchMeta;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.cluster.dispatch.api.ClusterDispatchClient;
import com.anyilanxin.orcheng.cluster.raft.RaftServer;
import com.anyilanxin.orcheng.cluster.raft.partition.PartitionManagementService;
import com.anyilanxin.orcheng.cluster.raft.partition.PartitionMetadata;
import com.anyilanxin.orcheng.cluster.raft.partition.RaftPartition;
import com.anyilanxin.orcheng.cluster.raft.partition.impl.DefaultPartitionManagementService;
import com.anyilanxin.orcheng.cluster.utils.net.Address;
import com.anyilanxin.orcheng.configuration.broker.BrokerCfg;
import com.anyilanxin.orcheng.engine.bpmn.EngineProcessService;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.*;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.PartitionFreezeRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.PartitionResumeRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionRecordValue;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionType;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.sink.config.SinksConfig;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import org.agrona.collections.Int2ObjectHashMap;
import org.slf4j.Logger;
import org.springframework.beans.factory.BeanFactory;

/**
 * 集群管理服务的默认实现。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class ClusterBusinessService extends Actor
    implements ClusterBusiness, BusinessExecutionService {
  private static final Logger LOG = BrokerLoggers.CLUSTER_BUSINESS;

  /** ack 重试次数上限 */
  private static final int ACK_RETRY_LIMIT = 10;

  private final ClusterMetaStore clusterMetaStore;
  private final RaftPartitionFactory raftPartitionFactory;
  private final ActorSchedulingService actorSchedulingService;
  private final PartitionManagementService partitionManagementService;
  private final ClusterCommunicationService communicationService;
  private final MessagingService messagingService;
  private final ClusterMembershipService membershipService;
  private final MeterRegistry meterRegistry;
  private final Int2ObjectHashMap<BusinessPartitionService> raftPartitionMap;
  private final ClusterLeaderFoundService leaderFoundService;
  private final ClusterDispatchClient dispatchClient;
  private final TopologyManager clusterPartitionTopology;
  private final TimerClock timerClock;
  private final BrokerCfg brokerCfg;
  private final BeanFactory beanFactory;
  private final SinksConfig sinksConfig;
  private final JobStreamDispatcher jobStreamDispatcher;
  private final CommandApiServiceImpl commandApiService;
  private final ClusterTopologyService topologyService;

  /** 已执行的 ack 重试次数 */
  private int ackRetryAttempts;

  /** 数据转移（合并/拆分）在飞守卫：明细执行 id → 在途 future，看门狗重发不重入、回 IN_PROGRESS 续期 */
  private final Map<Long, CompletableFuture<Void>> inFlightDataTransfers =
      new ConcurrentHashMap<>();

  public ClusterBusinessService(
      final TimerClock timerClock,
      final BrokerCfg brokerCfg,
      final ClusterMetaStore clusterMetaStore,
      final AtomixCluster atomixCluster,
      final MessagingService messagingService,
      final ActorSchedulingService actorSchedulingService,
      final MeterRegistry meterRegistry,
      final ClusterDispatchClient dispatchClient,
      final TopologyManager clusterPartitionTopology,
      final ClusterTopologyService topologyService,
      final BeanFactory beanFactory,
      final SinksConfig sinksConfig,
      final JobStreamDispatcher jobStreamDispatcher,
      final CommandApiServiceImpl commandApiService) {
    this.topologyService = topologyService;
    this.sinksConfig = sinksConfig;
    this.beanFactory = beanFactory;
    this.jobStreamDispatcher = jobStreamDispatcher;
    this.commandApiService = commandApiService;
    this.timerClock = timerClock;
    this.brokerCfg = brokerCfg;
    this.meterRegistry = meterRegistry;
    this.dispatchClient = dispatchClient;
    this.clusterPartitionTopology = clusterPartitionTopology;
    this.clusterMetaStore = clusterMetaStore;
    membershipService = atomixCluster.getMembershipService();
    communicationService = atomixCluster.getCommunicationService();
    leaderFoundService = atomixCluster.getLeaderFoundService();
    this.messagingService = messagingService;
    this.actorSchedulingService = actorSchedulingService;
    partitionManagementService = buildPartitionManagementService();
    raftPartitionFactory =
        new RaftPartitionFactory(brokerCfg, partitionManagementService, actorSchedulingService);
    raftPartitionMap = new Int2ObjectHashMap<>();
  }

  @Override
  public ActorFuture<Void> start() {
    final ActorFuture<Void> future = actor.createFuture();
    actor.submit(
        () -> {
          register();
          // 等待全部已有分区启动完成后再重放调度，调度重放时能看到分区的最终占位状态
          startBusinessRaft()
              .onComplete(
                  (_, throwable) -> {
                    if (throwable != null) {
                      future.completeExceptionally(throwable);
                    } else {
                      executionAck(null);
                      restartExecution();
                      future.complete(null);
                    }
                  });
        });
    return future;
  }

  @Override
  public ActorFuture<Void> stop() {
    final ActorFuture<Void> future = actor.createFuture();
    actor.submit(
        () -> {
          unregister();
          closeBusinessRaft()
              .onComplete(
                  (_, throwable) -> {
                    if (throwable != null) {
                      future.completeExceptionally(throwable);
                    } else {
                      future.complete(null);
                    }
                  });
        });
    return future;
  }

  private PartitionManagementService buildPartitionManagementService() {
    return new DefaultPartitionManagementService(
        membershipService, communicationService, messagingService, leaderFoundService);
  }

  private ActorFuture<Void> closeBusinessRaft() {
    final ActorFuture<Void> result = actor.createFuture();
    final List<ActorFuture<PartitionService<BusinessPartitionStartupContext>>> futures =
        new ArrayList<>();
    for (final BusinessPartitionService raftPartition : getRaftPartitions()) {
      futures.add(raftPartition.stop());
    }
    actor.runOnCompletion(
        futures,
        throwable -> {
          raftPartitionMap.clear();
          if (throwable != null) {
            result.completeExceptionally(throwable);
          } else {
            result.complete(null);
          }
        });
    return result;
  }

  private ActorFuture<Void> startBusinessRaft() {
    final ActorFuture<Void> result = actor.createFuture();
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    if (raftConfiguration.isUninitialized()) {
      LOG.info(
          "Cluster Raft configuration is not initialized, Not Business Partition Service Starter");
      result.complete(null);
      return result;
    }
    final List<PartitionMetadata> partitions = raftConfiguration.getPartitions();
    final List<ActorFuture<PartitionService<BusinessPartitionStartupContext>>> futures =
        new ArrayList<>();
    for (final PartitionMetadata partition : partitions) {
      final BusinessPartitionStartupContext content = createContent(partition);
      final BusinessPartitionService bootstrapping =
          BusinessPartitionService.bootstrapping(content, false);
      if (raftPartitionMap.putIfAbsent(partition.id().id(), bootstrapping) == null) {
        futures.add(bootstrapping.start());
      }
    }
    actor.runOnCompletion(
        futures,
        throwable -> {
          if (throwable != null) {
            final List<Integer> failedPartitionIds = new ArrayList<>();
            raftPartitionMap.forEach(
                (id, v) -> {
                  if (v.isStarted()) {
                    v.stop();
                  } else {
                    failedPartitionIds.add(id);
                  }
                });
            // 启动失败的分区从占位 map 移除，避免残留占位阻塞后续调度重试
            failedPartitionIds.forEach(raftPartitionMap::remove);
            result.completeExceptionally(throwable);
          } else {
            result.complete(null);
          }
        });
    return result;
  }

  private BusinessPartitionStartupContext createContent(final PartitionMetadata metadata) {
    final BusinessRaftSnapshotProvider snapshotProvider =
        new BusinessRaftSnapshotProvider(
            this, brokerCfg.getRocksdb().createRocksDbConfiguration(), meterRegistry, timerClock);
    return new BusinessPartitionStartupContext(
        actorSchedulingService,
        this,
        raftPartitionFactory,
        metadata,
        snapshotProvider,
        meterRegistry,
        partitionManagementService,
        clusterPartitionTopology,
        timerClock,
        brokerCfg,
        beanFactory,
        sinksConfig,
        jobStreamDispatcher,
        commandApiService,
        topologyService);
  }

  @Override
  public PartitionManagementService getPartitionManagementService() {
    return partitionManagementService;
  }

  @Override
  public List<BusinessPartitionService> getRaftPartitions() {
    return raftPartitionMap.values().stream().toList();
  }

  @Override
  public BusinessPartitionService getRaftPartition(final int partitionId) {
    return raftPartitionMap.get(partitionId);
  }

  private void register() {
    LOG.info("Register Business Raft Execution Service");
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP),
        this::handleBootstrap,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.JOIN), this::handleJoin, actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE), this::handleLeave, actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.STOP), this::handleStop, actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.CONFIG_CHANGE),
        this::handleConfigChange,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE_SOURCE_TRANSFER),
        this::handleLeaveResourceTransfer,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER),
        this::handleLeaveResourceDataTransfer,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP_SOURCE_TRANSFER),
        this::handleBootstrapResourceTransfer,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP_SOURCE_DATA_TRANSFER),
        this::handleBootstrapResourceDataTransfer,
        actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.FREEZE), this::handleFreeze, actor);
    messagingService.registerHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.RESUME), this::handleResume, actor);
    // Leader 均衡转移请求（管理分区 leader 上的均衡器发起）：异步应答在转移完成（目标当选）后回送
    communicationService.replyToAsync(
        LeaderBalanceSubjects.LEADER_BALANCE_TRANSFER,
        LeaderBalanceTransferRequest::decode,
        this::handleLeaderBalanceTransfer,
        LeaderBalanceTransferResponse::encode,
        actor);
  }

  private void unregister() {
    LOG.info("Unregister Business Raft Execution Service");
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.JOIN));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.STOP));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.CONFIG_CHANGE));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.LEAVE_SOURCE_TRANSFER));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP_SOURCE_DATA_TRANSFER));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.BOOTSTRAP_SOURCE_TRANSFER));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.FREEZE));
    messagingService.unregisterHandler(
        getTopic(PartitionType.BUSINESS, PartitionExecutionType.RESUME));
    communicationService.unsubscribe(LeaderBalanceSubjects.LEADER_BALANCE_TRANSFER);
  }

  /**
   * Leader 均衡转移请求：本地解析分区 RaftServer 发起协调式转移（本地非该分区 leader 时由 Raft 转发链自动转给现任
   * leader）；目标被观察到当选即成功，准入拒绝或他人当选以失败原因回送。
   */
  private CompletableFuture<LeaderBalanceTransferResponse> handleLeaderBalanceTransfer(
      final LeaderBalanceTransferRequest request) {
    final var partitionService = raftPartitionMap.get(request.partitionId());
    if (partitionService == null) {
      return CompletableFuture.completedFuture(
          new LeaderBalanceTransferResponse(
              false, "partition " + request.partitionId() + " is not hosted on this member"));
    }
    final RaftPartition raftPartition = partitionService.raftPartition();
    if (raftPartition == null || raftPartition.getServer() == null) {
      return CompletableFuture.completedFuture(
          new LeaderBalanceTransferResponse(
              false, "partition " + request.partitionId() + " has no running raft server"));
    }
    return raftPartition
        .getServer()
        .transferLeadership(MemberId.from(request.targetMember()))
        .thenApply(ignored -> new LeaderBalanceTransferResponse(true, ""))
        .exceptionally(
            error ->
                new LeaderBalanceTransferResponse(
                    false,
                    error.getMessage() == null
                        ? error.getClass().getSimpleName()
                        : error.getMessage()));
  }

  /** 分区引导调度 */
  private void handleBootstrap(final Address address, final byte[] bytes) {
    final PartitionBootstrapRecord record = decodeBytes(bytes, PartitionExecutionType.BOOTSTRAP);
    actor.submit(
        () -> {
          final PartitionMetadata metadata = record.getPartitionMeta().toMetadata();
          final PartitionInfoMetaRecord targetMeta = record.getTargetMeta();
          final PartitionMetadata targetMetadata = targetMeta.toMetadata();
          final BusinessPartitionStartupContext content = createContent(metadata);
          final BusinessPartitionService bootstrapping =
              BusinessPartitionService.bootstrapping(content, record.isBootstrapSnapshot());
          if (raftPartitionMap.putIfAbsent(bootstrapping.id(), bootstrapping) == null) {
            bootstrapping
                .start()
                .onComplete(
                    (_, throwable) -> {
                      if (throwable != null) {
                        raftPartitionMap.remove(bootstrapping.id());
                        dispatchFailed(throwable);
                      } else {
                        final RaftPartition raftPartition = bootstrapping.raftPartition();
                        addResourceInfo(record.getResourceId(), raftPartition);
                        dispatchComplete(targetMetadata);
                      }
                    });
          } else {
            // 分区已存在，调度视为已满足：完成调度并 ack，避免挂起记录每次重启重放
            LOG.info(
                "Business partition {} already exists, skip bootstrap dispatch",
                bootstrapping.id());
            dispatchComplete();
          }
        });
  }

  /** 分区加入调度 */
  private void handleJoin(final Address address, final byte[] bytes) {
    final PartitionJoinRecord record = decodeBytes(bytes, PartitionExecutionType.JOIN);
    actor.submit(
        () -> {
          final PartitionMetadata metadata = record.getPartitionMeta().toMetadata();
          final BusinessPartitionStartupContext content = createContent(metadata);
          final BusinessPartitionService joining = BusinessPartitionService.joining(content);
          if (raftPartitionMap.putIfAbsent(joining.id(), joining) == null) {
            joining
                .start()
                .onComplete(
                    (_, throwable) -> {
                      if (throwable != null) {
                        raftPartitionMap.remove(joining.id());
                        dispatchFailed(throwable);
                      } else {
                        dispatchComplete(metadata);
                      }
                    });
          } else {
            // 分区已存在，调度视为已满足：完成调度并 ack，避免挂起记录每次重启重放
            LOG.info("Business partition {} already exists, skip join dispatch", joining.id());
            dispatchComplete();
          }
        });
  }

  /** 分区离开调度 */
  private void handleLeave(final Address address, final byte[] bytes) {
    final PartitionLeaveRecord record = decodeBytes(bytes, PartitionExecutionType.LEAVE);
    actor.submit(
        () -> {
          final PartitionId partitionId = record.toPartitionId();
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(partitionId.id());
          if (businessPartitionService != null) {
            businessPartitionService
                .leave()
                .onComplete(
                    (_, throwable) -> {
                      if (throwable != null) {
                        // leave 协议失败（如 leader 不可达）：回退本地停止并销毁，成功即视为调度完成
                        businessPartitionService
                            .stopAndDelete()
                            .onComplete(
                                (_, fallbackError) -> {
                                  if (fallbackError != null) {
                                    dispatchFailed(fallbackError);
                                  } else {
                                    raftPartitionMap.remove(partitionId.id());
                                    clusterPartitionTopology.removePartition(partitionId);
                                    dispatchComplete(partitionId);
                                  }
                                });
                      } else {
                        raftPartitionMap.remove(partitionId.id());
                        clusterPartitionTopology.removePartition(partitionId);
                        dispatchComplete(partitionId);
                      }
                    });
          } else {
            // 分区不在本节点时离开视为已满足，直接完成调度并 ack
            LOG.info(
                "Business partition {} is not started, complete leave dispatch directly",
                partitionId.id());
            dispatchComplete(partitionId);
          }
        });
  }

  /** 分区停止调度（分区最后一个成员本地停止并销毁分区，不走 leave 协议） */
  private void handleStop(final Address address, final byte[] bytes) {
    final PartitionStopRecord record = decodeBytes(bytes, PartitionExecutionType.STOP);
    actor.submit(
        () -> {
          final PartitionId partitionId = record.toPartitionId();
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(partitionId.id());
          if (businessPartitionService != null) {
            businessPartitionService
                .stopAndDelete()
                .onComplete(
                    (_, throwable) -> {
                      if (throwable != null) {
                        dispatchFailed(throwable);
                      } else {
                        raftPartitionMap.remove(partitionId.id());
                        clusterPartitionTopology.removePartition(partitionId);
                        dispatchComplete(partitionId);
                      }
                    });
          } else {
            // 分区不在本节点时停止视为已满足，直接完成调度并 ack
            LOG.info(
                "Business partition {} is not started, complete stop dispatch directly",
                partitionId.id());
            dispatchComplete(partitionId);
          }
        });
  }

  /** 配置更改调度 */
  private void handleConfigChange(final Address address, final byte[] bytes) {
    final PartitionConfigChangeRecord record =
        decodeBytes(bytes, PartitionExecutionType.CONFIG_CHANGE);
    actor.submit(
        () -> {
          final Set<MemberId> memberIds = record.getMemberIds();
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          final PartitionInfoMetaRecord targetMeta = record.getTargetMeta();
          final PartitionMetadata targetMetadata = targetMeta.toMetadata();
          if (businessPartitionService != null) {
            businessPartitionService
                .forceReconfigure(memberIds)
                .onComplete(
                    (unused, throwable) -> {
                      if (throwable == null) {
                        dispatchComplete(targetMetadata);
                      } else {
                        LOG.error("Config Change Admin Raft Execution Service", throwable);
                        dispatchFailed(throwable);
                      }
                    });
          } else {
            // 分区不在本节点时无配置可改，完成调度并 ack，避免挂起记录每次重启重放
            LOG.info(
                "Business partition {} is not started, skip config change dispatch",
                record.getPartitionId());
            dispatchComplete();
          }
        });
  }

  private void handleBootstrapResourceTransfer(final Address address, final byte[] bytes) {
    final PartitionBootstrapResourceTransferRecord record =
        decodeBytes(bytes, PartitionExecutionType.BOOTSTRAP_SOURCE_TRANSFER);
    actor.submit(
        () -> {
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          final RaftPartition raftPartition = businessPartitionService.raftPartition();
          // 拆分安装已确认（明细序保证 DATA_TRANSFER 先于本明细）：删除 donor 被移走数据（幂等），再移除资源台账
          final PartitionTransition<BusinessTransitionContent> transition =
              businessPartitionService.context().getPartitionTransition();
          if (transition == null || transition.content() == null) {
            dispatchFailed(
                new IllegalStateException(
                    "partition "
                        + record.getPartitionId()
                        + " has no transition content to remove split resource data"));
            return;
          }
          transition
              .content()
              .getRepositoryFactory()
              .create()
              .removeResourceData(record.getResourceId());
          removeProxiedResources(Set.of(record.getResourceId()), raftPartition);
          final ClusterRaftConfiguration raftConfiguration =
              clusterMetaStore.getRaftConfiguration();
          raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
          clusterMetaStore.updateRaftConfiguration(raftConfiguration);
          dispatchComplete();
        });
  }

  /**
   * 扩容资源拆分数据转移（拉模式）：新分区按资源 id 从捐赠分区拉取拆分镜像并合并安装（donor 侧拍摄按 resourceId 过滤，见
   * BusinessRaftSnapshotProvider#takeMergeSnapshot）；在飞守卫防看门狗重发重入。
   */
  private void handleBootstrapResourceDataTransfer(final Address address, final byte[] bytes) {
    final PartitionBootstrapResourceDataTransferRecord record =
        decodeBytes(bytes, PartitionExecutionType.BOOTSTRAP_SOURCE_DATA_TRANSFER);
    actor.submit(
        () -> {
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          if (businessPartitionService == null) {
            dispatchFailed(
                new IllegalStateException(
                    "partition " + record.getPartitionId() + " is not started on this member"));
            return;
          }
          final long executionId = record.getDispatchPlanExecutionId();
          if (inFlightDataTransfers.putIfAbsent(executionId, new CompletableFuture<Void>())
              != null) {
            // 看门狗重试探：拆分拉取仍在途，回 IN_PROGRESS 进度 ack 续期
            ackInProgress(record, 0);
            return;
          }
          final PartitionId sourcePartitionId =
              PartitionId.from(record.getSourcePartitionGroup(), record.getSourcePartitionId());
          final MemberId sourceMember = topologyService.getPartitionLeader(sourcePartitionId);
          if (sourceMember == null) {
            inFlightDataTransfers.remove(executionId);
            dispatchFailed(
                new IllegalStateException(
                    "source partition " + sourcePartitionId + " has no leader"));
            return;
          }
          businessPartitionService
              .raftPartition()
              .pullDataMerge(
                  sourcePartitionId,
                  sourceMember,
                  Map.of(
                      BusinessRaftSnapshotProvider.RESOURCE_ID_PARAMETER,
                      String.valueOf(record.getResourceId())))
              .whenComplete(
                  (unused, error) ->
                      actor.submit(
                          () -> {
                            inFlightDataTransfers.remove(executionId);
                            if (error != null) {
                              LOG.error(
                                  "Bootstrap source data transfer of partition {} failed",
                                  record.getPartitionId(),
                                  error);
                              dispatchFailed(error);
                            } else {
                              dispatchComplete();
                            }
                          }));
        });
  }

  /** 配置资源转移调度 */
  private void handleLeaveResourceTransfer(final Address address, final byte[] bytes) {
    final PartitionLeaveResourceTransferRecord record =
        decodeBytes(bytes, PartitionExecutionType.LEAVE_SOURCE_TRANSFER);
    actor.submit(
        () -> {
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          final RaftPartition raftPartition = businessPartitionService.raftPartition();
          mergeProxiedResources(record.getProxiedResourceIds(), raftPartition);
          final ClusterRaftConfiguration raftConfiguration =
              clusterMetaStore.getRaftConfiguration();
          raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
          clusterMetaStore.updateRaftConfiguration(raftConfiguration);
          dispatchComplete();
        });
  }

  /** 分区冻结调度（数据手术前置）：冻结写入+停内部触发，引擎跑干（drain=true 再排干全部 sink）后 ack */
  private void handleFreeze(final Address address, final byte[] bytes) {
    final PartitionFreezeRecord record = decodeBytes(bytes, PartitionExecutionType.FREEZE);
    actor.submit(
        () -> {
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          if (businessPartitionService == null) {
            // 分区不在本节点时冻结视为已满足，完成调度并 ack，避免挂起记录每次重启重放
            LOG.info(
                "Business partition {} is not started, complete freeze dispatch directly",
                record.getPartitionId());
            dispatchComplete();
            return;
          }
          if (businessPartitionService.raftPartition().getRole() != RaftServer.Role.LEADER) {
            // 计划拓扑视图时滞防护：冻结只对 Leader 有意义，非 Leader 显式失败走既有重试链
            dispatchFailed(
                new IllegalStateException(
                    "partition " + record.getPartitionId() + " is not led by this member"));
            return;
          }
          final EngineProcessService engineProcessService = engineOf(businessPartitionService);
          if (engineProcessService == null) {
            dispatchFailed(
                new IllegalStateException(
                    "partition " + record.getPartitionId() + " has no engine process service"));
            return;
          }
          // 只认手术自己的冻结：leader 转移冻结进行中时不算手术在途，交给 freezeAndDrain 按互斥失败、走手术的重试链
          if (engineProcessService.isFrozenForDataSurgery()) {
            if (engineProcessService.isFreezeSettled()) {
              // 冻结已落定（重启标记恢复/上游残留，本执行无从在途）：手术要求的冻结态已满足，直接完成；
              // 不留等待中的终态 ack，避免链路停在无人应答的执行上
              clusterPartitionTopology.markPartitionFrozen(
                  PartitionId.from(record.getPartitionGroup(), record.getPartitionId()), true);
              dispatchComplete();
            } else {
              // 看门狗重试探：回 IN_PROGRESS 进度 ack（调度侧不落日志不置终态，观测续期）
              ackInProgress(record, engineProcessService.freezeRemaining());
            }
            return;
          }
          // freezeAndDrain 幂等：看门狗重发复用在途 future，ack 只在两段排水全清后发出
          clusterPartitionTopology.markPartitionFrozen(
              PartitionId.from(record.getPartitionGroup(), record.getPartitionId()), true);
          engineProcessService
              .freezeAndDrain(record.isDrain())
              .onComplete(
                  (ignored, error) ->
                      // 完成回调跑在完成方线程（引擎 actor/排水车道），ack 落回本服务 actor
                      actor.submit(
                          () -> {
                            if (error != null) {
                              LOG.error(
                                  "Freeze partition {} failed", record.getPartitionId(), error);
                              dispatchFailed(error);
                            } else {
                              dispatchComplete();
                            }
                          }));
        });
  }

  /** 分区恢复调度（数据手术收尾）：恢复内部触发与全部写入后 ack */
  private void handleResume(final Address address, final byte[] bytes) {
    final PartitionResumeRecord record = decodeBytes(bytes, PartitionExecutionType.RESUME);
    actor.submit(
        () -> {
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(record.getPartitionId());
          if (businessPartitionService == null) {
            LOG.info(
                "Business partition {} is not started, complete resume dispatch directly",
                record.getPartitionId());
            dispatchComplete();
            return;
          }
          final EngineProcessService engineProcessService = engineOf(businessPartitionService);
          if (engineProcessService == null) {
            dispatchFailed(
                new IllegalStateException(
                    "partition " + record.getPartitionId() + " has no engine process service"));
            return;
          }
          if (!engineProcessService.isFrozenForDataSurgery()) {
            // 未处于数据手术冻结即 RESUME 属乱序（FREEZE 未完成或被越位跳过）：显式失败走重试链，
            // 不幂等吞掉——静默成功会掩盖串行链路缺陷并把分区留在无人解冻的冻结态
            dispatchFailed(
                new IllegalStateException(
                    "partition "
                        + record.getPartitionId()
                        + " is not frozen for data surgery when resuming"));
            return;
          }
          clusterPartitionTopology.markPartitionFrozen(
              PartitionId.from(record.getPartitionGroup(), record.getPartitionId()), false);
          engineProcessService
              .resumeFromFreeze()
              .onComplete(
                  (ignored, error) ->
                      actor.submit(
                          () -> {
                            if (error != null) {
                              LOG.error(
                                  "Resume partition {} failed", record.getPartitionId(), error);
                              dispatchFailed(error);
                            } else {
                              dispatchComplete();
                            }
                          }));
        });
  }

  /** 取分区的引擎处理服务（经启动上下文持有的分区转换对象透出） */
  private EngineProcessService engineOf(final BusinessPartitionService service) {
    final PartitionTransition<BusinessTransitionContent> transition =
        service.context().getPartitionTransition();
    return transition == null ? null : transition.content().getEngineProcessService();
  }

  /** 数据合并调度（在飞守卫：看门狗重发不重入，回 IN_PROGRESS 续期） */
  private void handleLeaveResourceDataTransfer(final Address address, final byte[] bytes) {
    final PartitionLeaveResourceDataTransferRecord record =
        decodeBytes(bytes, PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER);
    actor.submit(
        () -> {
          final int partitionId = record.getPartitionId();
          final BusinessPartitionService businessPartitionService =
              raftPartitionMap.get(partitionId);
          if (businessPartitionService != null) {
            final long executionId = record.getDispatchPlanExecutionId();
            if (inFlightDataTransfers.putIfAbsent(executionId, new CompletableFuture<Void>())
                != null) {
              ackInProgress(record, 0);
              return;
            }
            final PartitionId targetPartitionId =
                PartitionId.from(record.getTargetPartitionGroup(), record.getTargetPartitionId());
            final MemberId partitionLeader = topologyService.getPartitionLeader(targetPartitionId);
            businessPartitionService
                .pushDataMerge(targetPartitionId, partitionLeader)
                .onComplete(
                    (unused, throwable) ->
                        // 完成回调跑在完成方线程（分区 actor），ack 落回本服务 actor
                        actor.submit(
                            () -> {
                              inFlightDataTransfers.remove(executionId);
                              if (throwable != null) {
                                LOG.error("Data Merge Admin Raft Execution Service", throwable);
                                dispatchFailed(throwable);
                              } else {
                                dispatchComplete();
                              }
                            }));
          } else {
            // 分区不在本节点时无数据可合并，完成调度并 ack，避免挂起记录每次重启重放
            LOG.info("Business partition {} is not started, skip data merge dispatch", partitionId);
            dispatchComplete();
          }
        });
  }

  /** 看门狗重试探回执：IN_PROGRESS 进度 ack（调度侧不落日志不置终态，观测续期） */
  private void ackInProgress(final PartitionExecutionRecordValue record, final long remaining) {
    final PartitionExecutionAckRecord progressAck = new PartitionExecutionAckRecord();
    progressAck
        .setDispatchPlanId(record.getDispatchPlanId())
        .setDispatchPlanExecutionId(record.getDispatchPlanExecutionId())
        .setExecutionType(record.getExecutionType())
        .setPartitionType(record.getPartitionType())
        .setExecutionMemberId(record.executionMemberId())
        .setSuccess(false)
        .setInProgress(true)
        .setRemaining(remaining);
    dispatchClient.ack(progressAck);
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  private <T extends PartitionExecutionRecordValue> T decodeBytes(
      final byte[] bytes, final PartitionExecutionType executionType) {
    final UnifiedRecordValue decode = decode(bytes, executionType);
    final T record = (T) decode;
    LOG.info("收到调度，调度类型: {}，调度信息: \n{}", executionType, record);
    addDispatch(
        record.getDispatchPlanId(), record.getDispatchPlanExecutionId(), executionType, bytes);
    return record;
  }

  /** 添加调度信息 */
  private void addDispatch(
      final long dispatchPlanId,
      final long dispatchPlanExecutionId,
      final PartitionExecutionType executionType,
      final byte[] bytes) {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    raftConfiguration.haveDispatch(dispatchPlanId, dispatchPlanExecutionId, executionType, bytes);
    raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
    clusterMetaStore.updateRaftConfiguration(raftConfiguration);
  }

  /** 调度完成不进行分区元数据更新 */
  private void dispatchComplete() {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    raftConfiguration.notDispatch();
    raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
    clusterMetaStore.updateRaftConfiguration(raftConfiguration);
    clusterPartitionTopology.publishBroadcast();
    executionAck(null);
  }

  /** 调度完成并移除某个分区元数据 */
  private void dispatchComplete(final PartitionId partitionId) {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    raftConfiguration.removePartition(partitionId);
    raftConfiguration.notDispatch();
    raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
    clusterMetaStore.updateRaftConfiguration(raftConfiguration);
    clusterPartitionTopology.publishBroadcast();
    executionAck(null);
  }

  /** 调度完成并添加某个分区元数据 */
  private void dispatchComplete(final PartitionMetadata metadata) {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    raftConfiguration.addPartition(metadata);
    raftConfiguration.notDispatch();
    raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
    clusterMetaStore.updateRaftConfiguration(raftConfiguration);
    clusterPartitionTopology.publishBroadcast();
    executionAck(null);
  }

  /** 调度执行失败：清除挂起标记（保留 meta 供 ack 组装）后上报失败 ack */
  private void dispatchFailed(final Throwable throwable) {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    if (raftConfiguration.haveDispatch()) {
      raftConfiguration.notDispatch();
      raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
      clusterMetaStore.updateRaftConfiguration(raftConfiguration);
    }
    executionAck(throwable);
  }

  /** 系统重启重新执行调度 */
  private void restartExecution() {
    final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
    if (raftConfiguration.haveDispatch()) {
      final DispatchMeta dispatchMeta = raftConfiguration.getDispatchMeta();
      if (dispatchMeta != null) {
        final byte[] bytes = dispatchMeta.bytes();
        final PartitionExecutionType partitionExecutionType = dispatchMeta.executionType();
        LOG.info("存在未完成调度，重启后重新执行，调度类型: {}，调度信息: \n{}", partitionExecutionType, dispatchMeta);
        switch (partitionExecutionType) {
          case BOOTSTRAP -> handleBootstrap(null, bytes);
          case JOIN -> handleJoin(null, bytes);
          case LEAVE -> handleLeave(null, bytes);
          case STOP -> handleStop(null, bytes);
          case CONFIG_CHANGE -> handleConfigChange(null, bytes);
          case LEAVE_SOURCE_TRANSFER -> handleLeaveResourceTransfer(null, bytes);
          case LEAVE_SOURCE_DATA_TRANSFER -> handleLeaveResourceDataTransfer(null, bytes);
          case BOOTSTRAP_SOURCE_TRANSFER -> handleBootstrapResourceTransfer(null, bytes);
          case BOOTSTRAP_SOURCE_DATA_TRANSFER -> handleBootstrapResourceDataTransfer(null, bytes);
          case FREEZE -> handleFreeze(null, bytes);
          case RESUME -> handleResume(null, bytes);
        }
      }
    }
  }

  /** 调度信息 ack，failure 非空时上报失败结果 */
  private void executionAck(final Throwable failure) {
    try {
      final ClusterRaftConfiguration raftConfiguration = clusterMetaStore.getRaftConfiguration();
      if (raftConfiguration.haveAck()) {
        final DispatchMeta dispatchMeta = raftConfiguration.getDispatchMeta();
        final PartitionExecutionType partitionExecutionType = dispatchMeta.executionType();
        final byte[] bytes = dispatchMeta.bytes();
        final PartitionExecutionRecordValue decode = decode(bytes, partitionExecutionType);
        final PartitionExecutionAckRecord data = new PartitionExecutionAckRecord();
        data.setDispatchPlanExecutionId(decode.getDispatchPlanExecutionId())
            .setDispatchPlanId(decode.getDispatchPlanId())
            .setExecutionType(partitionExecutionType)
            .setPartitionType(decode.getPartitionType())
            .setExecutionMemberId(decode.executionMemberId())
            .setSuccess(failure == null);
        if (failure != null) {
          data.setErrorMessage(failure.toString());
        }
        dispatchClient.ack(data);
        LOG.info(
            "调度执行 ack，成功: {}，调度类型: {}，ack 信息: \n{}", failure == null, partitionExecutionType, data);
        raftConfiguration.ackOk();
        raftConfiguration.setVersion(raftConfiguration.getVersion() + 1);
        clusterMetaStore.updateRaftConfiguration(raftConfiguration);
        ackRetryAttempts = 0;
      }
    } catch (final Exception e) {
      if (ackRetryAttempts >= ACK_RETRY_LIMIT) {
        LOG.error("Ack dispatch execution failed after {} retries, giving up", ACK_RETRY_LIMIT, e);
        return;
      }
      ackRetryAttempts++;
      final long delaySeconds = ackRetryAttempts * 4L;
      LOG.warn(
          "Ack dispatch execution failed, retrying in {}s (attempt {}/{})",
          delaySeconds,
          ackRetryAttempts,
          ACK_RETRY_LIMIT,
          e);
      actor.schedule(Duration.ofSeconds(delaySeconds), () -> executionAck(failure));
    }
  }
}
