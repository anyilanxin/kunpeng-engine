/*
 * Copyright 2017-present Open Networking Foundation
 * Copyright © 2020 camunda services GmbH (info@camunda.com)
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.kunpeng.cluster.raft.partition;

import static com.google.common.base.MoreObjects.toStringHelper;

import com.anyilanxin.kunpeng.actor.runtime.Actor;
import com.anyilanxin.kunpeng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.kunpeng.cluster.cluster.Member;
import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.raft.RaftBusinessMetaListener;
import com.anyilanxin.kunpeng.cluster.raft.RaftRoleChangeListener;
import com.anyilanxin.kunpeng.cluster.raft.RaftRoleStateListener;
import com.anyilanxin.kunpeng.cluster.raft.RaftServer.Role;
import com.anyilanxin.kunpeng.cluster.raft.cluster.RaftMember;
import com.anyilanxin.kunpeng.cluster.raft.metadata.BusinessMetaUpdateResponse;
import com.anyilanxin.kunpeng.cluster.raft.metadata.PartitionBusinessMeta;
import com.anyilanxin.kunpeng.cluster.raft.partition.impl.RaftPartitionServer;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.PersistedSnapshot;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.SnapshotException.SnapshotAlreadyExistsException;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.SnapshotFileInfoProvider;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.SnapshotTransferCodec;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.SnapshotType;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.bootstrap.BootstrapSnapshotStore;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.constructable.RaftSnapshotProvider;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.constructable.TransferSnapshotProvider;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.impl.DefaultSimpleFileVerificationStore;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.impl.DefaultSnapshotFileInfoProvider;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.merge.MergeSnapshotStore;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.merge.SnapshotPullServer;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.merge.SnapshotPushServer;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.raft.RaftSnapshotStore;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.transfer.DefaultSnapshotTransfer;
import com.anyilanxin.kunpeng.cluster.raft.storage.log.entry.MergeRecordEntry;
import com.anyilanxin.kunpeng.cluster.utils.health.FailureListener;
import com.anyilanxin.kunpeng.cluster.utils.health.HealthMonitorable;
import com.anyilanxin.kunpeng.cluster.utils.health.HealthReport;
import com.anyilanxin.kunpeng.cluster.utils.net.Address;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArraySet;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Abstract partition. */
public final class RaftPartition implements Partition, HealthMonitorable {
  public static final String PARTITION_NAME_FORMAT = "%s-partition-%d";
  private static final Logger LOG = LoggerFactory.getLogger(RaftPartition.class);
  private static final String PARTITION_COMPONENT_NAME_FORMAT = "RaftPartition-%d";

  /** 合并镜像目录内最多保留 1 个：一次只进行一次转移，完成后即删除。 */
  private static final int MAX_MERGE_SNAPSHOT_COUNT = 1;

  private final PartitionId partitionId;
  private final RaftPartitionConfig config;
  private final Path partitionDirectory;
  private final Path runtimeDirectory;
  private final MeterRegistry meterRegistry;
  private final Set<RaftRoleChangeListener> deferredRoleChangeListeners =
      new CopyOnWriteArraySet<>();
  private final Set<RaftRoleStateListener> deferredRoleStateListeners = new CopyOnWriteArraySet<>();
  private final Set<RaftBusinessMetaListener> deferredBusinessMetaListeners =
      new CopyOnWriteArraySet<>();
  private final PartitionMetadata partitionMetadata;

  /** 分区管理服务（成员发现与集群通信），构造时注入。 */
  private final PartitionManagementService managementService;

  /** 快照 actor 调度服务，构造时注入。 */
  private final ActorSchedulingService actorSchedulingService;

  /** 快照内容拍摄/合并 SPI，构造时注入（仅 raft 类型使用）。 */
  private final RaftSnapshotProvider<?> snapshotProvider;

  /**
   * 跨分区转移镜像拍摄 SPI（可空），构造时注入：非空时本分区同时具备 引导拍摄端（leader 时响应 BOOTSTRAP 请求，见 {@link
   * #bootstrap(PartitionId, Address)} 的对端角色）与合并拍摄端（{@link #transferData(PartitionId,
   * Address)}）能力；为空则两者皆不可用。
   */
  private final TransferSnapshotProvider transferSnapshotProvider;

  /** 本分区的快照存储，启动时内部构建。 */
  private RaftSnapshotStore snapshotStore;

  /** 引导镜像拍摄端存储（{@code snapshots/bootstrap}，transferSnapshotProvider 为空时不创建）。 */
  private BootstrapSnapshotStore bootstrapSnapshotStore;

  /** 合并镜像存储（{@code snapshots/merge}，transferSnapshotProvider 为空时不创建）： 拉取/推送合并的拍摄与接收共用。 */
  private MergeSnapshotStore mergeSnapshotStore;

  /** 本分区的快照 actor，承载 store 状态串行与周期拍摄。 */
  private Actor snapshotActor;

  /** 条数触发快照的水位判定（快照 actor 加载磁盘镜像后种子，raft 线程经提交监听器访问； 阈值 0 时 tryFire 恒 false，即禁用条数触发）。 */
  private SnapshotEntryTrigger snapshotEntryTrigger;

  private volatile RaftPartitionServer server;
  private final SnapshotFileInfoProvider snapshotFileInfoProvider;

  public RaftPartition(
      final PartitionMetadata partitionMetadata,
      final RaftPartitionConfig config,
      final Path partitionDirectory,
      final Path runtimeDirectory,
      final MeterRegistry meterRegistry,
      final PartitionManagementService managementService,
      final ActorSchedulingService actorSchedulingService,
      final RaftSnapshotProvider<?> snapshotProvider,
      final SnapshotFileInfoProvider snapshotFileInfoProvider) {
    this(
        partitionMetadata,
        config,
        partitionDirectory,
        runtimeDirectory,
        meterRegistry,
        managementService,
        actorSchedulingService,
        snapshotProvider,
        snapshotFileInfoProvider,
        null);
  }

  /**
   * 完整构造：额外携带跨分区转移镜像拍摄 SPI（可空）——非空时本分区 leader 可为其他新分区提供跨分区 引导镜像（见 {@link #bootstrap(PartitionId,
   * Address)} 的对端角色），本分区也可作为合并源执行 {@link #transferData(PartitionId, Address)}。
   */
  public RaftPartition(
      final PartitionMetadata partitionMetadata,
      final RaftPartitionConfig config,
      final Path partitionDirectory,
      final Path runtimeDirectory,
      final MeterRegistry meterRegistry,
      final PartitionManagementService managementService,
      final ActorSchedulingService actorSchedulingService,
      final RaftSnapshotProvider<?> snapshotProvider,
      final SnapshotFileInfoProvider snapshotFileInfoProvider,
      final TransferSnapshotProvider transferSnapshotProvider) {
    partitionId = partitionMetadata.id();
    this.partitionMetadata = partitionMetadata;
    this.config = config;
    this.partitionDirectory = partitionDirectory;
    this.runtimeDirectory = runtimeDirectory;
    this.meterRegistry = meterRegistry;
    this.managementService = managementService;
    this.actorSchedulingService = actorSchedulingService;
    this.snapshotProvider = snapshotProvider;
    this.snapshotFileInfoProvider = snapshotFileInfoProvider;
    this.transferSnapshotProvider = transferSnapshotProvider;
    if (snapshotProvider != null) {
      snapshotProvider.setRaftPartition(this);
    }
    if (transferSnapshotProvider != null) {
      transferSnapshotProvider.setRaftPartition(this);
    }
  }

  public RaftPartition(
      final PartitionMetadata partitionMetadata,
      final RaftPartitionConfig config,
      final Path partitionDirectory,
      final Path runtimeDirectory,
      final MeterRegistry meterRegistry,
      final PartitionManagementService managementService,
      final ActorSchedulingService actorSchedulingService,
      final RaftSnapshotProvider snapshotProvider) {
    this(
        partitionMetadata,
        config,
        partitionDirectory,
        runtimeDirectory,
        meterRegistry,
        managementService,
        actorSchedulingService,
        snapshotProvider,
        new DefaultSnapshotFileInfoProvider());
  }

  public void addRoleChangeListener(final RaftRoleChangeListener listener) {
    if (server == null) {
      deferredRoleChangeListeners.add(listener);
    } else {
      server.addRoleChangeListener(listener);
    }
  }

  /**
   * 注册业务三态状态监听器（角色变更与快照复制事件聚合为 LEADER/FOLLOWER/INACTIVE 视图）， 注册后立即回调一次当前状态；分区服务器尚未创建时延迟到初始化完成时注册。
   *
   * @param listener 业务状态监听器
   */
  public void addRoleStateListener(final RaftRoleStateListener listener) {
    if (server == null) {
      deferredRoleStateListeners.add(listener);
    } else {
      server.addRoleStateListener(listener);
    }
  }

  /** 注销业务三态状态监听器。 */
  public void removeRoleStateListener(final RaftRoleStateListener listener) {
    deferredRoleStateListeners.remove(listener);
    if (server != null) {
      server.removeRoleStateListener(listener);
    }
  }

  /** 注册业务元数据变更监听器（onStarted/onCompleted 成对触发，携带当时角色与 term）； 分区服务器尚未创建时延迟到初始化完成时注册。 */
  public void addBusinessMetaListener(final RaftBusinessMetaListener listener) {
    if (server == null) {
      deferredBusinessMetaListeners.add(listener);
    } else {
      server.addBusinessMetaListener(listener);
    }
  }

  /** 注销业务元数据变更监听器。 */
  public void removeBusinessMetaListener(final RaftBusinessMetaListener listener) {
    deferredBusinessMetaListeners.remove(listener);
    if (server != null) {
      server.removeBusinessMetaListener(listener);
    }
  }

  public void removeRoleChangeListener(final RaftRoleChangeListener listener) {
    deferredRoleChangeListeners.remove(listener);
    if (server != null) {
      server.removeRoleChangeListener(listener);
    }
  }

  /**
   * Returns the partition data directory.
   *
   * @return the partition data directory
   */
  public Path rootDirectory() {
    return partitionDirectory;
  }

  public Path runtimeDirectory() {
    return runtimeDirectory;
  }

  /** 引导分区（本节点是初始成员时创建 Raft 服务并引导集群）。 */
  public CompletableFuture<RaftPartition> bootstrap() {
    if (partitionMetadata
        .members()
        .contains(managementService.getMembershipService().getLocalMember().id())) {
      initServer();
      return startServer(false);
    }
    return CompletableFuture.completedFuture(this);
  }

  /**
   * 跨分区引导新分区：从源分区拉取引导镜像落地为本分区首个快照，再触发两阶段镜像安装并 单节点 bootstrap。
   *
   * <p>流程：请求源分区指定成员（其 leader）拍摄引导镜像 → 逐批拉取落地到本分区快照存储 （{@code snapshots/snapshot}，与 follower
   * 接收镜像同路）→ 两阶段安装（复制开始通知 → 日志对齐镜像 index → 复制完成通知）→ 单节点 bootstrap 当选 leader。成功返回后由调用方再逐个 join 其余副本。
   *
   * <p>约束：仅用于新分区首个节点（本节点须是分区成员且本地无既有状态）；引导节点收到/放弃镜像后 都会通知拍摄端释放 transferId
   * 引用（引用归零时拍摄端删除引导镜像）。中途失败重试本方法：已落地的镜像 以 {@link SnapshotAlreadyExistsException} 暴露，视为已落地直接进入安装。
   *
   * @param sourcePartitionId 引导镜像的源分区
   * @param memberId 源分区 leader 所在成员地址
   * @return 引导完成 future（本节点成为该分区 leader），失败时回收半启动的 server
   */
  public CompletableFuture<RaftPartition> bootstrap(
      final PartitionId sourcePartitionId, final MemberId memberId) {
    if (!partitionMetadata
        .members()
        .contains(managementService.getMembershipService().getLocalMember().id())) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "Local member is not part of partition " + partitionId + "; cannot bootstrap"));
    }
    initServer();
    return startSnapshotStore()
        .thenCompose(v -> pullBootstrapSnapshot(sourcePartitionId, memberId))
        .thenCompose(v -> startBootstrappedServer())
        .whenComplete(
            (result, error) -> {
              if (error != null) {
                cleanupFailedServer();
              }
            });
  }

  /** 拉取引导镜像落地到本分区快照存储：崩溃重试时已落地（already-exists）直接沿用。 */
  private CompletableFuture<Void> pullBootstrapSnapshot(
      final PartitionId sourcePartitionId, final MemberId memberId) {
    //    final var sourceMember = resolveRemoteMember(sourceAddress);
    //    if (sourceMember.isEmpty()) {
    //      return CompletableFuture.failedFuture(
    //          new IllegalStateException(
    //              "Cannot resolve member at address " + sourceAddress + " for bootstrap"));
    //    }
    final var transfer =
        new DefaultSnapshotTransfer(
            managementService.getMembershipService(),
            managementService.getCommunicationService(),
            snapshotStore,
            config.getSnapshotRequestTimeout(),
            config.getSnapshotTransferMaxBatchSize());
    actorSchedulingService.submitActor(transfer);
    return transfer
        .getBootstrapSnapshot(sourcePartitionId, memberId)
        .toCompletableFuture()
        .handle(
            (persisted, error) -> {
              if (error != null) {
                final var cause = error.getCause() != null ? error.getCause() : error;
                if (!(cause instanceof SnapshotAlreadyExistsException)) {
                  throw new IllegalStateException(
                      "Failed to pull bootstrap snapshot from partition "
                          + sourcePartitionId
                          + " via "
                          + memberId,
                      error);
                }
                // 上次引导已落地（崩溃重试）：沿用既有镜像进入安装
                LOG.info(
                    "Bootstrap snapshot for partition {} already landed, continue installing",
                    partitionId);
              }
              return (Void) null;
            })
        .whenComplete(
            (v, error) ->
                transfer
                    .closeAsync()
                    .toCompletableFuture()
                    .exceptionally(
                        closeError -> {
                          LOG.warn(
                              "Failed to close bootstrap transfer of partition {}",
                              partitionId,
                              closeError);
                          return null;
                        }));
  }

  /** 镜像落地后的启动：注册监听器 → 两阶段安装 → 单节点 bootstrap 当选 leader。 */
  private CompletableFuture<RaftPartition> startBootstrappedServer() {
    server = createServer();
    server.addCommitListener(this::onCommitAdvanced);
    final var roleListeners = List.copyOf(deferredRoleChangeListeners);
    final var stateListeners = List.copyOf(deferredRoleStateListeners);
    final var metaListeners = List.copyOf(deferredBusinessMetaListeners);
    roleListeners.forEach(server::addRoleChangeListener);
    stateListeners.forEach(server::addRoleStateListener);
    metaListeners.forEach(server::addBusinessMetaListener);
    return server
        .installSnapshot()
        .thenCompose(v -> server.bootstrap())
        .thenApply(
            r -> {
              deferredRoleChangeListeners.removeAll(roleListeners);
              deferredRoleStateListeners.removeAll(stateListeners);
              deferredBusinessMetaListeners.removeAll(metaListeners);
              return this;
            });
  }

  /**
   * 分区删除前的数据迁移（合并快照源端）：把本分区全部数据经合并镜像转移到目标分区， 目标分区确认合并完成后 future 完成，调用方随后执行 leave()/delete()
   * 关停并删除本分区。
   *
   * <p>流程：本分区（须为 leader 且已配置 TransferSnapshotProvider）以当前 commit 位点按拍摄请求生成传输镜像 （{@code
   * snapshots/merge}，经 {@link TransferSnapshotProvider#takeTransferSnapshot}）→ 逐批推送到目标分区 leader →
   * 发送合并完成等待请求，目标分区完成整个合并流（接收→两阶段安装合并→追加合并记录条目并提交， 不触发 follower 安装——由调度侧在全部合并完成后经 {@link
   * #triggerFollowerSnapshotInstall()} 统一收尾）后应答 → 删除本地合并镜像。 失败可重试：同位点重试复用上次拍摄残留，位点推进则重拍（保留策略自动清旧）。
   *
   * @param targetPartitionId 数据迁入的目标分区
   * @param targetMemberId 目标分区 leader 所在成员地址
   * @return 迁移完成 future（目标分区已确认合并完成），完成后调用方再执行 leave()/delete()； 失败时由调用方决定重试或放弃迁移
   */
  /**
   * 推送数据合并：先拍一次 raft 正式镜像 → 本地拍摄合并镜像（{@link TransferSnapshotProvider#takeMergeSnapshot}）→
   * 逐批推送给目标分区成员 → 等待目标端合并流完成。失败可重试：同位点重试复用上次拍摄残留，位点推进则重拍。
   *
   * @param targetPartitionId 数据迁入的目标分区
   * @param targetMember 目标分区成员
   */
  public CompletableFuture<Void> pushDataMerge(
      final PartitionId targetPartitionId,
      final MemberId targetMember,
      final Map<String, String> parameters) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    if (mergeSnapshotStore == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "partition " + partitionId + " has no TransferSnapshotProvider; cannot transfer"));
    }
    if (getRole() != Role.LEADER) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "partition "
                  + partitionId
                  + " is not led by this member; transfer from leader only"));
    }
    return takeMergeSnapshot(current, parameters)
        .thenCompose(
            snapshot ->
                pushMergeSnapshot(snapshot, targetPartitionId, targetMember, parameters)
                    .thenCompose(
                        v -> awaitMergeCompletion(snapshot, targetPartitionId, targetMember))
                    // 推送方结果处理：成功先删除本地拍摄的合并镜像（失败保留，供同位点重试复用上次拍摄残留），
                    // 最后回调业务 mergeSnapshotResult（成功失败都回调）
                    .whenComplete(
                        (v, error) -> {
                          if (error == null) {
                            mergeSnapshotStore
                                .deleteAllSnapshots()
                                .onComplete(
                                    (unused, deleteError) -> {
                                      if (deleteError != null) {
                                        LOG.warn(
                                            "Failed to delete local merge snapshot of partition {}",
                                            partitionId,
                                            deleteError);
                                      }
                                      notifyPushMergeResult(
                                          error == null, null, snapshot, parameters);
                                    });
                          } else {
                            notifyPushMergeResult(false, errorMessage(error), snapshot, parameters);
                          }
                        }));
  }

  /**
   * 拉取数据合并：通知源分区成员拍摄合并镜像（源端拍摄前先拍 raft 镜像）→ 逐批拉取到本地 merge 存储 → 触发本地合并流； 传输层在成功/放弃时自动向源端 RELEASE
   * 释放引用（引用归零时源端删除镜像）。
   *
   * @param sourcePartitionId 数据迁出的源分区
   * @param sourceMember 源分区成员（拍摄端）
   */
  public CompletableFuture<Void> pullDataMerge(
      final PartitionId sourcePartitionId,
      final MemberId sourceMember,
      final Map<String, String> parameters) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    if (mergeSnapshotStore == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "partition " + partitionId + " has no TransferSnapshotProvider; cannot transfer"));
    }
    final var transfer =
        new DefaultSnapshotTransfer(
            managementService.getMembershipService(),
            managementService.getCommunicationService(),
            mergeSnapshotStore,
            config.getSnapshotRequestTimeout(),
            config.getSnapshotTransferMaxBatchSize());
    actorSchedulingService.submitActor(transfer);
    final String transferId = java.util.UUID.randomUUID().toString();
    return transfer
        .pullTransferSnapshot(sourcePartitionId, sourceMember, transferId, parameters)
        .toCompletableFuture()
        .thenCompose(
            received -> {
              if (received == null) {
                return CompletableFuture.failedFuture(
                    new IllegalStateException(
                        "Pull merge snapshot of partition "
                            + sourcePartitionId
                            + " returned no snapshot"));
              }
              return mergeReceivedSnapshot(received, sourcePartitionId, parameters);
            })
        .whenComplete(
            (v, error) -> {
              // 结果通知提供方（成功失败都）：提供方回调业务结果，成功时删除其拍摄的合并镜像（失败保留供重拉复用）
              notifyPullMergeResult(
                  sourcePartitionId, sourceMember, transferId, error == null, error, parameters);
              transfer
                  .closeAsync()
                  .toCompletableFuture()
                  .exceptionally(
                      closeError -> {
                        LOG.warn(
                            "Failed to close pull transfer of partition {}",
                            partitionId,
                            closeError);
                        return null;
                      });
            });
  }

  /**
   * 拉取合并的结果通知：向提供方（拍摄端）发送合并结果（成功失败都发）。 成功时提供方删除本次拍摄的合并镜像，失败保留供重拉复用；两端业务各自经 {@link
   * TransferSnapshotProvider#mergeSnapshotResult} 得到结果回调。
   */
  private void notifyPullMergeResult(
      final PartitionId sourcePartitionId,
      final MemberId sourceMember,
      final String transferId,
      final boolean result,
      final Throwable error,
      final Map<String, String> parameters) {
    managementService
        .getCommunicationService()
        .send(
            SnapshotPullServer.resultSubjectOf(
                RaftPartitionTopology.partitionNameOf(sourcePartitionId)),
            SnapshotTransferCodec.encodeMergeResult(
                transferId, result, result ? null : errorMessage(error), parameters),
            Function.identity(),
            Function.identity(),
            sourceMember,
            config.getSnapshotMergeAwaitTimeout())
        .whenComplete(
            (ignored, sendError) -> {
              if (sendError != null) {
                LOG.warn(
                    "Failed to notify merge result to provider of partition {}",
                    sourcePartitionId,
                    sendError);
              }
            });
  }

  /** 推送方合并结果回调（先删镜像后回调的收尾步骤）。 */
  private void notifyPushMergeResult(
      final boolean result,
      final String message,
      final PersistedSnapshot snapshot,
      final Map<String, String> parameters) {
    transferSnapshotProvider
        .mergeSnapshotResult(result, message, result ? null : snapshot, parameters)
        .onComplete(
            (ignored, callbackError) -> {
              if (callbackError != null) {
                LOG.warn(
                    "Push merge result callback failed for partition {}",
                    partitionId,
                    callbackError);
              }
            });
  }

  private static String errorMessage(final Throwable error) {
    return error.getMessage() != null ? error.getMessage() : error.toString();
  }

  /** 拍摄合并镜像：先拍一次 raft 正式镜像（迁移数据的一致视图来源），再以当前 commit 位点按拍摄参数在 merge 存储拍摄并提交。 */
  private CompletableFuture<PersistedSnapshot> takeMergeSnapshot(
      final RaftPartitionServer current, final Map<String, String> parameters) {
    final long index = current.getCommitIndex();
    final long term = current.getTerm();
    if (index <= 0) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "partition " + partitionId + " has no committed data to transfer"));
    }
    return takeSnapshot()
        .thenCompose(
            ignored ->
                mergeSnapshotStore
                    .takeMergeSnapshot(index, term, parameters)
                    .toCompletableFuture());
  }

  /** 推送合并镜像到目标分区 leader（目标端接收进其 snapshots/merge 后启动合并流）。 */
  private CompletableFuture<Void> pushMergeSnapshot(
      final PersistedSnapshot snapshot,
      final PartitionId targetPartitionId,
      final MemberId targetMember,
      final Map<String, String> parameters) {
    final var transfer =
        new DefaultSnapshotTransfer(
            managementService.getMembershipService(),
            managementService.getCommunicationService(),
            snapshotStore,
            config.getSnapshotRequestTimeout(),
            config.getSnapshotTransferMaxBatchSize());
    actorSchedulingService.submitActor(transfer);
    return transfer
        .pushSnapshot(snapshot, partitionId, targetPartitionId, targetMember, parameters)
        .toCompletableFuture()
        .whenComplete(
            (v, error) ->
                transfer
                    .closeAsync()
                    .toCompletableFuture()
                    .exceptionally(
                        closeError -> {
                          LOG.warn(
                              "Failed to close merge push transfer of partition {}",
                              partitionId,
                              closeError);
                          return null;
                        }));
  }

  /** 等待目标分区确认合并完成：一问一答，payload 为镜像 id，目标端完成合并流后应答。 */
  private CompletableFuture<Void> awaitMergeCompletion(
      final PersistedSnapshot snapshot,
      final PartitionId targetPartitionId,
      final MemberId targetMember) {
    return managementService
        .getCommunicationService()
        .send(
            SnapshotPushServer.awaitSubjectOf(
                RaftPartitionTopology.partitionNameOf(targetPartitionId)),
            snapshot.snapshotId().asString().getBytes(StandardCharsets.UTF_8),
            Function.identity(),
            Function.identity(),
            targetMember,
            config.getSnapshotMergeAwaitTimeout())
        .thenApply(ignored -> null);
  }

  /**
   * 目标端合并流（目标分区 leader 收完合并镜像后触发，见 {@code SnapshotPushServer}）： {@link
   * RaftSnapshotProvider#mergeSnapshot} 合并 → 追加一条内部合并记录条目（{@link
   * MergeRecordEntry}，记录源分区身份）并等待多数派提交。
   *
   * <p>合并不触发镜像安装两阶段通知（不经三态聚合派发 INACTIVE 转变）：合并是源分区 key 空间的增量数据入库， 业务库必须保持打开，与本地日志消费者无冲突——INACTIVE
   * 转变语义（停消费者并关库）只属于 install 安装与分区下线。
   *
   * <p>合并记录条目推进日志水位但<b>不触发 follower 安装</b>：分区删减常为多个分区依次合并到同一保留分区， 逐次安装会放大整体耗时——follower
   * 安装统一由调度侧在最后一个合并完成后经 {@link #triggerFollowerSnapshotInstall()} 收尾一次。 记录条目保证每次合并后 leader
   * 日志水位真实推进：在线 follower 经正常复制跟上；离线副本无法通知，重新上线后发现日志偏离过远， 走 raft 标准的镜像安装追赶，整体闭环。
   *
   * <p>合并流终止（结果回调完成）后无论成败都删除本地落地的合并镜像：失败回调已把镜像引用交给业务，业务处理在其回调内完成。
   *
   * @param received 接收完成的合并镜像（位于本分区 snapshots/merge）
   * @param sourcePartition 源分区（数据从该分区合并进本分区，随合并记录条目留痕）
   * @param parameters 拍摄该镜像时的参数（推送：随信息批传至；拉取：发起方传入），合并结果回调时原样回传业务
   * @return 合并流完成 future（合并记录条目已提交、结果回调已完成；异常完成即本次合并失败，源分区会整体重推）
   */
  public CompletableFuture<Void> mergeReceivedSnapshot(
      final PersistedSnapshot received,
      final PartitionId sourcePartition,
      final Map<String, String> parameters) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    // 合并失败标记：区分"合并/水位推进失败"与"成功回调自身失败"，保证结果回调恰好一次
    final var mergeFailure = new AtomicReference<Throwable>();
    return snapshotProvider
        .mergeSnapshot(received)
        .toCompletableFuture()
        // 合并成功后：追加合并记录条目（源分区身份）并等待多数派提交，推进日志水位（不触发 follower 安装）
        .thenCompose(v -> current.appendMergeRecord(sourcePartition))
        .whenComplete(
            (ignored, error) -> {
              if (error != null) {
                mergeFailure.set(error);
              }
            })
        .thenApply(ignored -> (Void) null)
        // 成功结果回调：镜像将由传输层删除（persistedSnapshot 为 null），回调完成即业务处理完成
        .thenCompose(
            ignored ->
                transferSnapshotProvider
                    .mergeSnapshotResult(true, null, null, parameters)
                    .toCompletableFuture())
        .exceptionallyCompose(
            error -> {
              final Throwable failure = mergeFailure.get();
              if (failure == null) {
                // 合并与水位推进均已成功，成功回调自身失败：直接上抛（业务需幂等，源分区整体重推）
                return CompletableFuture.failedFuture(error);
              }
              // 失败结果回调：镜像引用交给业务（回调内自行处理，如数据回滚），回调完成后仍以合并失败应答
              return transferSnapshotProvider
                  .mergeSnapshotResult(
                      false,
                      failure.getMessage() != null ? failure.getMessage() : failure.toString(),
                      received,
                      parameters)
                  .toCompletableFuture()
                  .thenCompose(ignored -> CompletableFuture.<Void>failedFuture(failure));
            })
        // 合并流终止（成功/失败结果回调均已完成）：删除本地拉取或推送落地的合并镜像；
        // 删除为清理操作，失败仅记日志，残留由 merge 存储下次启动时的清空兜住
        .whenComplete(
            (ignored, error) ->
                mergeSnapshotStore
                    .deleteSnapshot(received.snapshotId())
                    .onComplete(
                        (unused, deleteError) -> {
                          if (deleteError != null) {
                            LOG.warn(
                                "Failed to delete merged snapshot {} of partition {}",
                                received.snapshotId(),
                                partitionId,
                                deleteError);
                          }
                        }));
  }

  /**
   * 手动触发 follower 镜像安装（合并收尾专用，仅 leader 可调）： 强制重拍 raft 镜像（承载全部合并后的业务状态，水位未推进时同 id 重拍覆盖）→
   * 对全部复制目标强制走一次标准快照安装分发（InstallRequest， follower 接收后两阶段安装；已具备同水位镜像的成员跳过）。
   *
   * <p>多个分区合并到同一保留分区时，应在最后一个合并完成后调用一次本方法统一收尾； 离线副本不在此路径处理——重新上线后由 raft 标准追赶（日志落后触发镜像安装）对齐。
   *
   * @return 收尾 future（拍摄完成、分发已发起即完成，以分发的快照 index 完成； 各 follower 安装由 InstallRequest
   *     协议自行推进/重试，失败由协议既有机制处理）
   */
  public CompletableFuture<Long> triggerFollowerSnapshotInstall() {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    if (getRole() != Role.LEADER) {
      return CompletableFuture.failedFuture(
          new IllegalStateException(
              "partition " + partitionId + " is not led by this member; trigger from leader only"));
    }
    // 拍摄（强制重拍，纳入全部已合并状态）→ 对全部复制目标强制分发标准快照安装
    return takeSnapshotInternal(true)
        .thenCompose(v -> current.replicateSnapshotToAll().toCompletableFuture());
  }

  /** 按地址解析远程成员（排除本节点）。 */
  private Optional<MemberId> resolveRemoteMember(final Address address) {
    final var localMemberId = managementService.getMembershipService().getLocalMember().id();
    return managementService.getMembershipService().getMembers().stream()
        .filter(member -> address.equals(member.address()))
        .map(Member::id)
        .filter(memberId -> !memberId.equals(localMemberId))
        .findFirst();
  }

  /** 以加入者身份加入分区集群。 */
  public CompletableFuture<RaftPartition> join() {
    initServer();
    return startServer(true);
  }

  /** 启动：先启动快照存储（磁盘加载），再构建并启动 raft；失败时回收 server，防止重试构建第二个 server 共写同一目录。 */
  private CompletableFuture<RaftPartition> startServer(final boolean join) {
    return startSnapshotStore()
        .thenCompose(
            v -> {
              server = createServer();
              server.addCommitListener(this::onCommitAdvanced);
              final var roleListeners = List.copyOf(deferredRoleChangeListeners);
              final var stateListeners = List.copyOf(deferredRoleStateListeners);
              final var metaListeners = List.copyOf(deferredBusinessMetaListeners);
              roleListeners.forEach(server::addRoleChangeListener);
              stateListeners.forEach(server::addRoleStateListener);
              metaListeners.forEach(server::addBusinessMetaListener);
              return (join ? server.join() : server.bootstrap())
                  .thenApply(
                      r -> {
                        deferredRoleChangeListeners.removeAll(roleListeners);
                        deferredRoleStateListeners.removeAll(stateListeners);
                        deferredBusinessMetaListeners.removeAll(metaListeners);
                        return this;
                      });
            })
        .whenComplete(
            (result, error) -> {
              if (error != null && server != null) {
                cleanupFailedServer();
              }
            });
  }

  /** 启动失败回收：监听器留在延迟队列等待重试，停止 raft 并关闭快照 actor。 */
  private void cleanupFailedServer() {
    final var failedServer = server;
    server = null;
    LOG.warn("Partition {} raft startup failed, cleaning up the failed server", partitionId);
    failedServer
        .stop()
        .exceptionally(
            stopError -> {
              LOG.warn(
                  "Failed to stop raft server of partition {} on startup failure",
                  partitionId,
                  stopError);
              return null;
            })
        .thenCompose(v -> closeSnapshotActor())
        .exceptionally(
            closeError -> {
              LOG.warn(
                  "Failed to close snapshot actor of partition {} on startup failure",
                  partitionId,
                  closeError);
              return null;
            });
  }

  public CompletableFuture<RaftPartition> leave() {
    final var current = server;
    if (current == null) {
      return CompletableFuture.completedFuture(this);
    }
    return current.leave().thenApply(v -> this);
  }

  private void initServer() {
    initSnapshotStore();
  }

  /** 构建快照 actor 与 raft store（仅创建对象，磁盘加载在启动时经 {@link #startSnapshotStore()} 执行）。 */
  private void initSnapshotStore() {
    final String nodeId = managementService.getMembershipService().getLocalMember().id().id();
    snapshotActor = Actor.newActor().name(name() + "-snapshot").build();
    snapshotStore =
        new RaftSnapshotStore(
            nodeId,
            partitionDirectory.resolve("snapshots").resolve(SnapshotType.RAFT.directoryName()),
            config.getMaxSnapshotCount(),
            new DefaultSimpleFileVerificationStore(),
            snapshotFileInfoProvider,
            snapshotProvider,
            snapshotActor);
    snapshotProvider.setSnapshotStore(snapshotStore);
    if (transferSnapshotProvider != null) {
      bootstrapSnapshotStore =
          new BootstrapSnapshotStore(
              nodeId,
              partitionDirectory,
              transferSnapshotProvider,
              snapshotFileInfoProvider,
              snapshotActor);
      // 合并镜像存储：拉取/推送合并共用，拍摄统一走 takeMergeSnapshot（参数由推送/拉取入口传入）
      mergeSnapshotStore =
          new MergeSnapshotStore(
              nodeId,
              partitionDirectory,
              transferSnapshotProvider,
              snapshotFileInfoProvider,
              snapshotActor);
    }

    actorSchedulingService
        .submitActor(snapshotActor)
        .onComplete(
            (_, throwable) -> {
              if (throwable != null) {
                LOG.error("Failed to initialize snapshot", throwable);
              } else {
                snapshotActor.run(
                    () ->
                        snapshotActor
                            .getControl()
                            .runAtFixedRate(
                                config.getSnapshotInterval(),
                                RaftPartition.this::takeSnapshotScheduled));
              }
            });
  }

  /**
   * 启动快照存储：在快照 actor 上加载磁盘既有镜像，必须先于 raft 启动完成；引导/合并镜像存储（如有） 同步启动并清空上次残留——两者的 跨节点会话状态只在内存（transferId
   * 引用/合并 pending），重启后无人推进清理，残留只会泄漏磁盘。
   */
  private CompletableFuture<Void> startSnapshotStore() {
    final java.util.concurrent.Callable<Void> load =
        () -> {
          snapshotStore.start();
          if (bootstrapSnapshotStore != null) {
            bootstrapSnapshotStore.start();
          }
          if (mergeSnapshotStore != null) {
            mergeSnapshotStore.start();
            mergeSnapshotStore.deleteAllSnapshots();
          }
          // 以既有镜像水位做种子：重启后增量从镜像 index 起算，避免启动即触发
          snapshotEntryTrigger =
              new SnapshotEntryTrigger(
                  config.getSnapshotEntryTriggerThreshold(),
                  snapshotStore.getCurrentSnapshotIndex());
          return null;
        };
    return snapshotActor.call(load).toCompletableFuture();
  }

  /** 无参手动拍摄镜像，供外部使用；分区未启动时 future 异常完成。 */
  public CompletableFuture<Void> takeSnapshot() {
    return takeSnapshotInternal(false);
  }

  /**
   * 拍摄 raft 镜像（可在同水位强制重拍）：{@code force=true} 时即使与当前最新镜像同 id 也重拍覆盖 —— 合并流在 {@link
   * RaftSnapshotProvider#mergeSnapshot} 后调用，保证合并后的业务状态进入 raft 镜像（水位未推进时 常规拍摄会被同 id 跳过）。
   */
  public CompletableFuture<Void> takeSnapshot(final boolean force) {
    return takeSnapshotInternal(force);
  }

  /** 传输镜像提供者（引导/合并拍摄与结果回调；未配置时为 null）。 */
  public TransferSnapshotProvider getTransferSnapshotProvider() {
    return transferSnapshotProvider;
  }

  /** actor 调度服务（传输 actor 等运行期组件的提交入口）。 */
  public ActorSchedulingService getActorSchedulingService() {
    return actorSchedulingService;
  }

  /**
   * 拍摄 raft 镜像（可在同水位强制重拍）：{@code force=true} 时即使与当前最新镜像同 id 也重拍覆盖 —— 合并流在 {@link
   * RaftSnapshotProvider#mergeSnapshot} 后调用，保证合并后的业务状态进入 raft 镜像（水位未推进时 常规拍摄会被同 id 跳过）。
   */
  private CompletableFuture<Void> takeSnapshotInternal(final boolean force) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    final var bound = snapshotBound(current, force);
    final long index = bound.index();
    final long term = bound.term();
    if (!force && (index <= 0 || index <= snapshotStore.getCurrentSnapshotIndex())) {
      return CompletableFuture.completedFuture(null);
    }
    return snapshotStore
        .newTransientSnapshot(index, term, force)
        .toCompletableFuture()
        // 相同 id 前置跳过时 pending 为 null（本次拍摄已被 store 跳过），直接视为完成
        .thenCompose(
            pending -> {
              if (pending == null) {
                return CompletableFuture.<Void>completedFuture(null);
              }
              return pending.persist().toCompletableFuture().thenApply(ignored -> null);
            });
  }

  /**
   * 推导本次快照的 {@code (index, term)}：以 commitIndex 为上界，再按业务压缩下限（如 sink 最低已确认位置， {@link
   * RaftSnapshotProvider#getCompactionFloorPosition()}）钳制——快照边界不得越过业务尚未消费完的日志位置，
   * 否则日志压缩后恢复点在日志中已不存在、未导出数据永久丢失。
   *
   * <p>position 经 {@code seekToAsqn} 换算为"asqn 不超过下限的最后一条"日志条目，index 与 term 均取自该条目 （快照新旧比较看 {@code
   * (index, term)} 二元组）。强制拍摄时钳制结果不低于当前快照边界：边界只进不退，落后时重拍当前边界以刷新 内容（对应 camunda 在 exporter 未就绪时复用上一快照
   * index 的做法）。日志中找不到对应条目（数据世代更换后的陈旧 下限值等）时本次不构成约束。
   */
  private SnapshotBound snapshotBound(final RaftPartitionServer current, final boolean force) {
    final long commitIndex = current.getCommitIndex();
    final long currentTerm = current.getTerm();
    final long floor = snapshotProvider.getCompactionFloorPosition();
    if (floor == Long.MAX_VALUE) {
      return new SnapshotBound(commitIndex, currentTerm);
    }

    long index = commitIndex;
    long term = currentTerm;
    try (final var reader = current.openReader()) {
      reader.seekToAsqn(floor);
      if (reader.hasNext()) {
        final var entry = reader.next();
        index = Math.min(commitIndex, entry.index());
        term = entry.term();
      } else {
        LOG.debug(
            "Partition {} found no entry at or below compaction floor position {}; "
                + "snapshot bound unconstrained this round",
            partitionId,
            floor);
      }
    }

    if (force) {
      final long currentSnapshotIndex = snapshotStore.getCurrentSnapshotIndex();
      if (index < currentSnapshotIndex) {
        return new SnapshotBound(currentSnapshotIndex, currentTerm);
      }
    }
    return new SnapshotBound(index, term);
  }

  /** 快照边界二元组：镜像标识比较只看 {@code (index, term)}。 */
  private record SnapshotBound(long index, long term) {}

  /** 周期拍摄入口：运行在快照 actor 线程，失败仅记录日志。 */
  private void takeSnapshotScheduled() {
    if (server == null) {
      // 分区尚未启动（或启动失败）时周期拍摄直接跳过，避免刷错误日志
      return;
    }
    takeSnapshotInternal(false)
        .whenComplete(
            (ignored, error) -> {
              if (error != null) {
                LOG.warn("Periodic snapshot failed for partition {}", partitionId, error);
              }
            });
  }

  /**
   * 条数触发入口（raft 线程回调）：commit 增量达阈值时转投快照 actor 拍摄。失败仅记录日志， 由周期触发兜底；无需在途去重——触发本身即按水位重武装，重入频率被阈值约束。
   */
  private void onCommitAdvanced(final long commitIndex) {
    if (snapshotEntryTrigger.tryFire(commitIndex)) {
      LOG.debug(
          "Partition {} commit index {} reached snapshot entry threshold, taking snapshot",
          partitionId,
          commitIndex);
      snapshotActor.run(
          () ->
              takeSnapshotInternal(false)
                  .whenComplete(
                      (ignored, error) -> {
                        if (error != null) {
                          LOG.warn(
                              "Entry-threshold snapshot failed for partition {}",
                              partitionId,
                              error);
                        }
                      }));
    }
  }

  /** Creates a Raft server. */
  private RaftPartitionServer createServer() {
    return new RaftPartitionServer(
        this,
        config,
        managementService.getMembershipService().getLocalMember().id(),
        managementService.getMembershipService(),
        managementService.getCommunicationService(),
        snapshotStore,
        partitionMetadata,
        meterRegistry,
        bootstrapSnapshotStore,
        mergeSnapshotStore);
  }

  /**
   * Returns the partition name.
   *
   * @return the partition name
   */
  public String name() {
    return String.format(PARTITION_NAME_FORMAT, partitionId.group(), partitionId.id());
  }

  @Override
  public String componentName() {
    return String.format(PARTITION_COMPONENT_NAME_FORMAT, partitionId.id());
  }

  @Override
  public HealthReport getHealthReport() {
    final var current = server;
    if (current == null) {
      return HealthReport.unhealthy(this).withName(componentName());
    }
    return current.getHealthReport().withName(componentName());
  }

  @Override
  public void addFailureListener(final FailureListener failureListener) {
    server.addFailureListener(failureListener);
  }

  @Override
  public void removeFailureListener(final FailureListener failureListener) {
    server.removeFailureListener(failureListener);
  }

  /** 强制关闭分区：删除引导/合并镜像（best-effort）后关 provider、停 raft、关快照 actor；关闭前拍镜像不可行——TO_INACTIVE 已先关闭运行库。 */
  public CompletableFuture<Void> close() {
    return deleteBootstrapSnapshotsBeforeClose()
        .thenCompose(v -> deleteMergeSnapshotsBeforeClose())
        .thenCompose(v -> closeSnapshotProvider())
        .thenCompose(v -> closeServer())
        .thenCompose(v -> closeSnapshotActor())
        .exceptionally(
            error -> {
              LOG.error("Error on shutdown partition: {}.", partitionId, error);
              return null;
            });
  }

  /** 关闭前主动删除引导镜像（best-effort）：正常流程镜像在最后一个引用 RELEASE 时已删除， 这里清理引导方中途死亡的残留，失败不阻断关闭。 */
  private CompletableFuture<Void> deleteBootstrapSnapshotsBeforeClose() {
    if (bootstrapSnapshotStore == null) {
      return CompletableFuture.completedFuture(null);
    }
    return bootstrapSnapshotStore
        .deleteBootstrapSnapshots()
        .toCompletableFuture()
        .handle(
            (ignored, error) -> {
              if (error != null) {
                LOG.warn(
                    "Failed to delete bootstrap snapshots of partition {} before closing",
                    partitionId,
                    error);
              }
              return null;
            });
  }

  /** 关闭前删除合并镜像（best-effort）：转移已完成/中断的残留一并清理，失败不阻断关闭。 */
  private CompletableFuture<Void> deleteMergeSnapshotsBeforeClose() {
    if (mergeSnapshotStore == null) {
      return CompletableFuture.completedFuture(null);
    }
    return mergeSnapshotStore
        .deleteAllSnapshots()
        .toCompletableFuture()
        .handle(
            (ignored, error) -> {
              if (error != null) {
                LOG.warn(
                    "Failed to delete merge snapshots of partition {} before closing",
                    partitionId,
                    error);
              }
              return null;
            });
  }

  private CompletableFuture<Void> closeSnapshotProvider() {
    if (snapshotProvider != null) {
      snapshotProvider.close();
    }
    if (transferSnapshotProvider != null) {
      transferSnapshotProvider.close();
    }
    return CompletableFuture.completedFuture(null);
  }

  private CompletableFuture<Void> closeSnapshotActor() {
    if (snapshotActor != null) {
      return snapshotActor.closeAsync().toCompletableFuture();
    }
    return CompletableFuture.completedFuture(null);
  }

  private CompletableFuture<Void> closeServer() {
    if (server != null) {
      return server.stop();
    }
    return CompletableFuture.completedFuture(null);
  }

  /**
   * Deletes the partition.
   *
   * @return future to be completed once the partition has been deleted
   */
  public CompletableFuture<Void> delete() {
    final var current = server;
    if (current == null) {
      return CompletableFuture.completedFuture(null);
    }
    return current.stop().thenRun(current::delete);
  }

  @Override
  public String toString() {
    return toStringHelper(this).add("partitionId", id()).toString();
  }

  @Override
  public PartitionId id() {
    return partitionId;
  }

  @Override
  public long term() {
    return server != null ? server.getTerm() : 0;
  }

  @Override
  public Collection<MemberId> members() {
    final var membersFromServer = server != null ? server.getMembers() : null;
    if (membersFromServer != null) {
      // Use members from server if available. This will reflect changes when members leave or join.
      return membersFromServer.stream().map(RaftMember::memberId).collect(Collectors.toSet());
    } else {
      // Fall back to static partition metadata so that we can still get the members of a partition
      // that hasn't been started yet. This is necessary for bootstrap.
      return partitionMetadata != null ? partitionMetadata.members() : Collections.emptyList();
    }
  }

  @Override
  public PartitionMetadata partitionMetadata() {
    return partitionMetadata;
  }

  public Role getRole() {
    return server != null ? server.getRole() : null;
  }

  public RaftPartitionServer getServer() {
    return server;
  }

  public MeterRegistry getMeterRegistry() {
    return meterRegistry;
  }

  public CompletableFuture<Void> stepDown() {
    final var current = server;
    if (current == null) {
      return CompletableFuture.completedFuture(null);
    }
    return current.stepDown();
  }

  /**
   * Step down for leader balancing. Only steps down if priority election is enabled.
   *
   * @return a future that completes when the step down is complete, or completes immediately if
   *     priority election is not enabled or server is not available
   */
  public CompletableFuture<Void> stepDownForLeaderBalancing() {
    if (server != null && config.isPriorityElectionEnabled()) {
      return server.stepDown();
    } else {
      return CompletableFuture.completedFuture(null);
    }
  }

  /**
   * 修改业务元数据（业务端入口）：entries 为全量快照，整体覆盖生效（未携带的 key 即删除）。 本机 leader 直接追加、非 leader 自动转发、无 leader 返回
   * NO_LEADER；成功（多数派落盘提交）后 future 以提交条目 index 完成。分区尚未启动时 future 异常完成。
   */
  public CompletableFuture<BusinessMetaUpdateResponse> updateBusinessMeta(
      final Map<String, String> entries) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    return current.updateBusinessMeta(entries);
  }

  /** 业务元数据读取模式：LEADER=leader 权威读（本机即 leader 时读本地）；LOCAL=本机 raft 投影读（可能落后） */
  public enum ReadMode {
    LEADER,
    LOCAL
  }

  /**
   * 读取当前已提交业务元数据：默认 leader 权威读（等同 {@link #businessMeta(ReadMode)} 传 {@link
   * ReadMode#LEADER}）。分区尚未启动时 future 异常完成。
   */
  public CompletableFuture<PartitionBusinessMeta> businessMeta() {
    return businessMeta(ReadMode.LEADER);
  }

  /**
   * 读取当前已提交业务元数据，读取模式由入参决定：LOCAL 读本机投影（内存只读视图，含 appliedIndex/appliedTerm 水位，可能落后 leader）；LEADER 读
   * leader 权威副本（非 leader 时经同步主题向 leader 拉取，无 leader/易主瞬间应答不可用则 future 异常完成）。 分区尚未启动时 future 异常完成——
   * 此时投影尚未从磁盘加载，返回空视图会掩盖既有元数据。
   */
  public CompletableFuture<PartitionBusinessMeta> businessMeta(final ReadMode mode) {
    final RaftPartitionServer current = server;
    if (current == null) {
      return CompletableFuture.failedFuture(
          new IllegalStateException("partition " + partitionId + " is not started"));
    }
    return current.businessMeta(mode);
  }

  public CompletableFuture<Void> stop() {
    final var current = server;
    if (current == null) {
      return CompletableFuture.completedFuture(null);
    }
    return current.stop();
  }

  public RaftPartitionConfig getPartitionConfig() {
    return config;
  }
}
