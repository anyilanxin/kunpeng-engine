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
package com.anyilanxin.kunpeng.cluster.dispatch;

import static com.anyilanxin.kunpeng.cluster.dispatch.LogEventWriter.BROKER_VERSION;
import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.*;

import com.anyilanxin.kunpeng.actor.runtime.Actor;
import com.anyilanxin.kunpeng.actor.runtime.ActorSchedulingService;
import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import com.anyilanxin.kunpeng.actor.runtime.future.CompletableActorFuture;
import com.anyilanxin.kunpeng.actor.scheduling.*;
import com.anyilanxin.kunpeng.actor.scheduling.cache.BoundedPendingCommandRegistry;
import com.anyilanxin.kunpeng.broker.client.admin.commandapi.AdminCommandApiHandle;
import com.anyilanxin.kunpeng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.kunpeng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.cluster.messaging.ClusterCommunicationService;
import com.anyilanxin.kunpeng.cluster.cluster.messaging.MessagingService;
import com.anyilanxin.kunpeng.cluster.config.ClusterAdminConfiguration;
import com.anyilanxin.kunpeng.cluster.config.ClusterMetaStore;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.cluster.dispatch.api.ClusterDispatchClient;
import com.anyilanxin.kunpeng.cluster.dispatch.api.ClusterDispatchService;
import com.anyilanxin.kunpeng.cluster.dispatch.exception.EngineErrorHandleException;
import com.anyilanxin.kunpeng.cluster.dispatch.exception.EngineRollbackException;
import com.anyilanxin.kunpeng.cluster.dispatch.scheduling.AdminCommandEnvelopeFactory;
import com.anyilanxin.kunpeng.cluster.dispatch.scheduling.DispatchRegistryMetrics;
import com.anyilanxin.kunpeng.cluster.dispatch.scheduling.DispatchTimerMetrics;
import com.anyilanxin.kunpeng.configuration.broker.BrokerCfg;
import com.anyilanxin.kunpeng.configuration.broker.BusinessRaftCfg;
import com.anyilanxin.kunpeng.configuration.broker.ManageRaftCfg;
import com.anyilanxin.kunpeng.configuration.broker.PartitioningCfg;
import com.anyilanxin.kunpeng.eventlog.*;
import com.anyilanxin.kunpeng.kvstore.RepositoryTransaction;
import com.anyilanxin.kunpeng.kvstore.TransactionContext;
import com.anyilanxin.kunpeng.protocol.admin.AdminValueLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.AdminValueType;
import com.anyilanxin.kunpeng.protocol.admin.impl.AdminRecordMetadata;
import com.anyilanxin.kunpeng.protocol.admin.impl.eventlog.RecordAppendEntryFactory;
import com.anyilanxin.kunpeng.protocol.admin.impl.eventlog.TypedRecordReader;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.DefaultRecordValueMapper;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionInfoMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.node.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.node.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.RecordType;
import com.anyilanxin.kunpeng.protocol.admin.record.RecordValueMapper;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminClusterMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchPlanLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.delayed.DelayedLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.node.NodeOrdinalLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.node.NodeOrdinalMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.partition.PartitionResourceLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.partition.PartitionResourceMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.kunpeng.repository.admin.AdminRepository;
import com.anyilanxin.kunpeng.repository.admin.AdminRepositoryAppliers;
import com.anyilanxin.kunpeng.repository.admin.AdminRepositoryFactory;
import com.anyilanxin.kunpeng.repository.admin.modules.key.ImmutableKeyRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.key.MutableKeyRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.position.ImmutablePositionRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.position.MutablePositionRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;

/**
 * 日志事件处理状态机
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class DispatchProcessService extends Actor implements RecordAvailableListener {
  public static final Logger LOGGER = ClusterDispatchLoggers.CLUSTER_DISPATCH;
  private final EventLog logStream;
  private EventLogReader logStreamReader;
  private BatchEntryReader logStreamBatchReader;
  private EventLogWriter logStreamWriter;
  private boolean processing = false;
  private long processPosition = -1;
  private MutablePositionRepository mutableRepositoryPosition;
  private ImmutablePositionRepository immutableRepositoryPosition;
  private final AdminCommandApiHandle commandApiHandle;
  private final AdminRecordMetadata metadata = new AdminRecordMetadata();
  private final RaftPartitionResources partitionResources;
  private final PartitionId partitionId;
  private ImmutableKeyRepository keyGenerator;
  private MutableKeyRepository mutableKeyGenerator;
  private OrderedTimerScheduler<AdminValueLifeCycle> primaryScheduler;
  private final AdminRepository repository;
  private RepositoryTransaction currentTransaction;
  private final RecordValueMapper recordValueMapper;
  private ClusterDispatchEngine bpmnEngine;
  private BatchProcessingCollect processingCollect;
  private final LogEventProcessors logEventProcessors;
  private final int maxBatch = 200;
  private LanePool<AdminValueLifeCycle> lanePool;
  private final AdminRepositoryAppliers appliers;
  private final TransactionContext context;
  private final MeterRegistry meterRegistry;
  private final TimerClock clock;
  private final ActorSchedulingService actorSchedulingService;
  private final ClusterDispatchService dispatchService;
  private final ClusterDispatchClient dispatchClient;

  /** 流处理相位（执行门判据）：当前恒为 RUNNING；暂停/恢复能力落地时切换此值即可扣住定时任务。 */
  private final ExecutionPhase streamProcessorPhase = ExecutionPhase.RUNNING;

  private AsyncTimerRouter<AdminValueLifeCycle> scheduleService;
  private LogEventWriter logEventWriter;
  private SchedulerContext<AdminValueLifeCycle> schedulerContext;
  private PendingCommandRegistry.Stageable<AdminValueLifeCycle> pendingCommandRegistry;
  private final AdminRepositoryFactory repositoryFactory;
  private volatile ScheduledTasksHealthListener scheduledTasksHealthListener;
  private final ClusterMetaStore clusterMetaStore;
  private final ClusterMembershipService membershipService;
  private final BrokerCfg brokerCfg;
  private final ClusterTopologyService clusterTopologyService;
  private final ClusterCommunicationService communicationService;

  /** 注册定时任务健康上报（车道 actor 失败/恢复时回调）；由 broker 接线到分区健康面。 */
  public void setScheduledTasksHealthListener(final ScheduledTasksHealthListener listener) {
    scheduledTasksHealthListener = listener;
  }

  /** 集群分区拓扑只读视图，供调度子系统查询成员/分区 Leader */
  public ClusterTopologyService getClusterTopologyService() {
    return clusterTopologyService;
  }

  public DispatchProcessService(
      final ClusterMetaStore clusterMetaStore,
      final EventLog logStream,
      final AdminRepositoryFactory repositoryFactory,
      final AdminCommandApiHandle commandApiHandle,
      final RaftPartitionResources partitionResources,
      final PartitionId partitionId,
      final MeterRegistry meterRegistry,
      final TimerClock clock,
      final ActorSchedulingService actorSchedulingService,
      final MessagingService messagingService,
      final ClusterMembershipService membershipService,
      final ClusterDispatchClient dispatchClient,
      final BrokerCfg brokerCfg,
      final ClusterTopologyService clusterTopologyService,
      final ClusterCommunicationService communicationService) {
    this.communicationService = communicationService;
    this.brokerCfg = brokerCfg;
    this.partitionResources = partitionResources;
    this.partitionId = partitionId;
    this.clusterMetaStore = clusterMetaStore;
    this.dispatchClient = dispatchClient;
    this.membershipService = membershipService;
    this.clusterTopologyService = clusterTopologyService;
    dispatchService = new ClusterDispatchService(messagingService, this);
    this.meterRegistry = meterRegistry;
    this.actorSchedulingService = actorSchedulingService;
    this.clock = clock;
    this.repositoryFactory = repositoryFactory;
    recordValueMapper = DefaultRecordValueMapper.getInstance();
    this.logStream = logStream;
    repository = this.repositoryFactory.create();
    context = repository.getContext();
    appliers = repository.getAppliers();
    this.commandApiHandle = commandApiHandle;
    logEventProcessors = new LogEventProcessors();
  }

  @Override
  protected void onActorStarting() {
    logStreamReader = logStream.newReader();
    logStreamBatchReader = logStream.newBatchReader();
    logStreamWriter = logStream.newWriter();
    initScheduled();
    initProcessPosition();
  }

  private void initScheduled() {
    // Delayed TRIGGER 在扫描到处理完成之间去重；处理结束由主 actor 释放（见 processNextEvent 的 finally）。
    final var metrics = DispatchTimerMetrics.of(meterRegistry, partitionId.id());
    pendingCommandRegistry =
        BoundedPendingCommandRegistry.<AdminValueLifeCycle>forIntents(
            new DispatchRegistryMetrics(meterRegistry, partitionId.id()), DelayedLifeCycle.TRIGGER);
    // 相位判据仅 RUNNING 放行; 当前恒为 RUNNING, 暂停能力落地时切 streamProcessorPhase 即生效;
    // 中止判据恒 false: 定时任务的关闭权威在各 checker 的 onClose(句柄取消+任务自查), 调度器层不做兜底;
    // 定时任务统一经车道 actor 执行, 与主处理隔离; 周期扫描只作时钟校正兜底, 到点执行由调度器为队首补的一次性唤醒保证
    final var schedulerFactory =
        new TimerSchedulerFactory<AdminValueLifeCycle>(
            () -> streamProcessorPhase,
            () -> false,
            logStream::newWriter,
            pendingCommandRegistry,
            new AdminCommandEnvelopeFactory(),
            clock,
            Duration.ofMillis(250),
            metrics,
            ClusterDispatchLoggers.CLUSTER_DISPATCH);

    primaryScheduler = schedulerFactory.create();
    lanePool = new LanePool(actorSchedulingService, schedulerFactory, partitionId.id());
    // 车道失败自愈: 池内原子重建失败车道; 失败即上报不健康, 重建完成后重振全部 checker 并恢复健康
    lanePool.setFailureListener(
        new LaneFailureListener() {
          @Override
          public void onLaneFailed(final ExecutionLane lane) {
            LOGGER.error(
                "Scheduling lane actor failed; timers on it stall until rebuilt. [lane: {}, partition: {}]",
                lane,
                partitionId);
            final var listener = scheduledTasksHealthListener;
            if (listener != null) {
              listener.onScheduledTasksHealth(false, "lane actor failed: " + lane);
            }
          }

          @Override
          public void onLaneRecovered(final ExecutionLane lane) {
            LOGGER.info(
                "Scheduling lane actor rebuilt; rearming checkers. [lane: {}, partition: {}]",
                lane,
                partitionId);
            actor.run(
                () ->
                    logEventWriter.schedulerCheckerAwares().forEach(SchedulerCheckerAware::rearm));
            final var listener = scheduledTasksHealthListener;
            if (listener != null) {
              listener.onScheduledTasksHealth(true, "lane actor rebuilt: " + lane);
            }
          }
        });
    // alwaysAsync 形态(沿用历史命名): 所有调度任务经车道执行, 主 actor 零调度负载
    scheduleService = AsyncTimerRouter.alwaysAsync(primaryScheduler, lanePool);
    schedulerContext = new SchedulerContext(scheduleService, partitionId.id(), clock);
  }

  private void initProcessPosition() {
    mutableRepositoryPosition = repository.positionRepository();
    immutableRepositoryPosition = repository.positionRepository();
    keyGenerator = repository.keyRepository();
    mutableKeyGenerator = repository.keyRepository();
    processPosition = immutableRepositoryPosition.getLastSuccessfulProcessedRecordPosition();
    final ProcessingCollectSupplier collectSupplier = new ProcessingCollectSupplier();
    logEventWriter =
        new LogEventWriter(
            repositoryFactory,
            clock,
            repository,
            collectSupplier,
            partitionResources,
            meterRegistry,
            clusterMetaStore,
            membershipService,
            dispatchClient,
            brokerCfg,
            clusterTopologyService,
            new DispatchEventBroadcaster(communicationService, membershipService));

    bpmnEngine =
        new ClusterDispatchEngine(
            logEventProcessors,
            repository,
            partitionResources,
            meterRegistry,
            logEventWriter,
            collectSupplier);
    processingCollect = new BatchProcessingCollect(commandApiHandle, appliers, partitionId.id());
    logStreamBatchReader.seekToNextBatch(processPosition);
  }

  @Override
  protected void onActorStarted() {
    startProcessing();
  }

  private void startProcessing() {
    final ActorFuture<Void> future = actor.createFuture();
    recover(future);
    future.onComplete(
        (unused, throwable) -> {
          if (throwable == null) {
            // 调度器 attach(绑定 owner)必须发生在 STARTED 相位(STARTING 相位的投递不保证执行, 见调度器文档)
            primaryScheduler.attach(actor);
            lanePool
                .launch(actor)
                .onComplete(
                    (ignored, error) -> {
                      if (error != null) {
                        return;
                      }
                      logStreamReader.seekToNextEntry(processPosition);
                      processing();
                    },
                    actor);
          }
        },
        actor);
  }

  /**
   * 有界回放恢复：以恢复起点的最后已提交 position 为固定端点，重放 (processedPosition, 端点] 的 EVENT
   * 条目重建管理面状态；端点之后（含回放期间新提交）的条目交由实时处理接管。
   */
  private void recover(final ActorFuture<Void> future) {
    final long lastCommittedPosition = logStream.getLastCommittedPosition();
    LOGGER.info(
        "Log replay starting from processed position {} to last committed position {} [partition:"
            + " {}]",
        processPosition,
        lastCommittedPosition,
        partitionId);
    final long startTime = clock.millis();
    int replayedBatches = 0;
    try {
      while (logStreamBatchReader.hasNext()) {
        final BatchEntryReader.Batch batch = logStreamBatchReader.next();
        replayedBatches++;
        final boolean b = processReplayEvent(batch, lastCommittedPosition);
        if (!b) {
          break;
        }
      }
    } catch (final Exception e) {
      // 回放失败必须让恢复失败，伪装成功会让分区带残缺状态继续服务
      future.completeExceptionally(e);
      return;
    } finally {
      logStreamBatchReader.close();
    }
    LOGGER.info(
        "Log replay finished at position {} with {} batches, took {} ms [partition: {}]",
        processPosition,
        replayedBatches,
        clock.millis() - startTime,
        partitionId);
    future.complete(null);
  }

  boolean processReplayEvent(final BatchEntryReader.Batch batch, final long lastCommittedPosition)
      throws Exception {
    final AtomicBoolean continueProcess = new AtomicBoolean(false);
    currentTransaction = context.getCurrentTransaction();
    currentTransaction.run(
        () -> {
          while (batch.hasNext()) {
            final LoggedEntry loggedEvent = batch.next();
            metadata.reset();
            loggedEvent.readMetadata(metadata);
            final AdminValueType valueType = metadata.getValueType();
            final AdminValueLifeCycle lifeCycle = metadata.getLifeCycle();
            final RecordType recordType = metadata.getRecordType();
            final long key = loggedEvent.getKey();
            if (recordType == RecordType.EVENT) {
              final UnifiedRecordValue recordValue = recordValueMapper.getCacheValue(lifeCycle);
              recordValue.reset();
              loggedEvent.readValue(recordValue);
              appliers.applyState(key, valueType, lifeCycle, recordValue);
            }
            processPosition = loggedEvent.getPosition();
            continueProcess.set(lastCommittedPosition > processPosition);
            mutableKeyGenerator.setKeyIfHigher(key);
          }
          mutableRepositoryPosition.markAsProcessed(processPosition);
        });
    currentTransaction.commit();
    currentTransaction = null;
    return continueProcess.get();
  }

  private void processing() {
    logStream.registerRecordAvailableListener(this);
    dispatchService.start(logStream.newWriter(), repositoryFactory);
    actor.submit(this::processNextEvent);
    actor.run(
        () -> {
          logEventWriter
              .schedulerCheckerAwares()
              .forEach(
                  v -> {
                    v.onRecovered(schedulerContext);
                  });
          adminInit();
        });
  }

  /**
   * 异步关闭：先经各 checker 的 onClose 取消定时任务，随后在引擎 actor 上回滚事务、关闭流读写器、关闭车道池与主调度器。
   *
   * <p>事务回滚与流读写器关闭必须与 {@code processNextEvent} 同线程串行，跨线程直闯会与在途事件处理竞态损坏读取器。
   *
   * <p>返回的 future 完成即本调度服务不再执行任何定时任务（含飞行中任务）——关闭链必须等它完成后再放行后续步骤关闭 RocksDB。
   */
  @Override
  public ActorFuture<Void> closeAsync() {
    dispatchService.stop();
    logStream.removeRecordAvailableListener(this);
    logEventWriter.schedulerCheckerAwares().forEach(SchedulerCheckerAware::onClose);
    final CompletableActorFuture<Void> drained = new CompletableActorFuture<>();
    actor
        .run(
            () -> {
              if (currentTransaction != null) {
                try {
                  currentTransaction.rollback();
                  currentTransaction = null;
                } catch (final Exception e) {
                  throw new RuntimeException(e);
                }
              }
              logStreamReader.close();
              logStreamWriter.close();
            })
        .onComplete(
            (ignored, error) -> {
              if (error != null) {
                drained.completeExceptionally(error);
                return;
              }
              if (lanePool == null) {
                drained.complete(null);
                return;
              }
              // 本回调运行在完成方（如 PartitionTransition）线程；lanePool.shutdown 内部经
              // runOnCompletion 订阅车道关闭 future，必须在 DispatchProcessService actor
              // 线程内注册执行，故提交回本 actor
              actor.run(
                  () ->
                      lanePool
                          .shutdown(actor)
                          .onComplete(
                              (ignored2, error2) -> {
                                primaryScheduler.close();
                                if (error2 != null) {
                                  drained.completeExceptionally(error2);
                                } else {
                                  drained.complete(null);
                                }
                              }));
            });
    return drained;
  }

  /** 单轮消费的记录预算：到量即让位重排，积压消化期间外部控制指令得以插队先行 */
  private static final int PROCESS_BATCH_LIMIT = 1_000;

  void processNextEvent() {
    if (processing || !logStreamReader.hasNext()) {
      return;
    }
    try {
      processing = true;
      int processed = 0;
      while (logStreamReader.hasNext()) {
        final LoggedEntry loggedEvent = logStreamReader.next();
        final long position = loggedEvent.getPosition();
        if (position > processPosition) {
          metadata.reset();
          loggedEvent.readMetadata(metadata);
          final RecordType recordType = metadata.getRecordType();
          processPosition = position;
          if ((recordType == RecordType.COMMAND || recordType == RecordType.COMMAND_API)
              && !loggedEvent.isSkipProcessing()) {
            try {
              processEvent(loggedEvent);
            } finally {
              // processEvent 返回时批次已提交或回滚；此刻才允许后续扫描重新触发同一 key。
              // append 成功只代表定序，不能提前释放，否则下一轮会重复灌入相同调度命令。
              pendingCommandRegistry.remove(metadata.getLifeCycle(), loggedEvent.getKey());
            }
          }
          // 处理/跳过即释放: 推进流控在途水位（释放窗口占位与在途环槽位）
          logStream.getFlowControl().onProcessed(processPosition);
        }
        // 预算让位：finally 重排续跑，控制指令（关闭/暂停等）不再被长积压饿死
        if (++processed >= PROCESS_BATCH_LIMIT) {
          break;
        }
      }
    } finally {
      processing = false;
      actor.submit(this::processNextEvent);
    }
  }

  private void processEvent(final LoggedEntry loggedEvent) {
    // 初始命令的请求 id 在批处理前留存：批次失败时用于失败应答闭环
    final long requestId = metadata.getRequestId();
    try (final var ignore = processingCollect) {
      currentTransaction = context.getCurrentTransaction();
      try {
        currentTransaction.run(
            () -> {
              final AdminValueLifeCycle lifeCycle = metadata.getLifeCycle();
              final UnifiedRecordValue recordValue = recordValueMapper.getCacheValue(lifeCycle);
              loggedEvent.readValue(recordValue);
              final TypedRecordReader initialCommand = new TypedRecordReader(partitionId.id());
              initialCommand.wrap(loggedEvent, metadata, recordValue);
              processingCollect.addInitCommand(initialCommand);
              while (processingCollect.hasNext()) {
                final int processSize = processingCollect.processSize();
                final int stateSize = processingCollect.stateSize();
                if (processSize >= maxBatch || stateSize >= maxBatch) {
                  break;
                }
                try {
                  bpmnEngine.processEvent(processingCollect.next(), processingCollect);
                } catch (final Exception e) {
                  throw e;
                }
              }
              processingCollect.sendResponse();
              final List<AppendEntry> logAppendEntries = processingCollect.waitWrite();
              if (!logAppendEntries.isEmpty()) {
                logStreamWriter.tryAppend(WriteContext.INTERNAL, new ArrayList<>(logAppendEntries));
              }
              mutableRepositoryPosition.markAsProcessed(processPosition);
            });
        currentTransaction.commit();
        currentTransaction = null;
        final List<SideEffectProducer> sideEffectProducers = processingCollect.sideEffect();
        if (!sideEffectProducers.isEmpty()) {
          sideEffectProducers.forEach(SideEffectProducer::flush);
        }
      } catch (final EngineRollbackException rollbackException) {
        if (currentTransaction != null) {
          try {
            processingCollect.sendResponse();
            currentTransaction.rollback();
          } catch (final Exception e) {
            throw new RuntimeException(e);
          }
          currentTransaction = null;
        }
      } catch (final EngineErrorHandleException errorHandleException) {
        LOGGER.error("调度处理内部异常，回滚当前批次并回失败应答", errorHandleException);
        rollbackFailedBatch(requestId, errorHandleException);
      } catch (final Exception e) {
        LOGGER.error("调度处理未知异常，回滚当前批次并回失败应答", e);
        rollbackFailedBatch(requestId, e);
      }
    }
  }

  /**
   * 批次处理失败收尾：回滚当前事务，并以失败应答闭环初始命令的请求（批次内半置的成功应答一并覆盖）。
   *
   * <p>事务不回滚会让事务上下文滞留在途状态，污染该分区后续所有批次；不回失败应答会让网关侧请求悬挂到超时。
   */
  private void rollbackFailedBatch(final long requestId, final Throwable error) {
    if (currentTransaction == null) {
      return;
    }
    processingCollect.adErrorResponse(
        requestId, -1, "Process dispatch command failed: " + error.getMessage());
    try {
      processingCollect.sendResponse();
      currentTransaction.rollback();
    } catch (final Exception e) {
      error.addSuppressed(e);
      throw new RuntimeException(e);
    } finally {
      currentTransaction = null;
    }
  }

  @Override
  public void onRecordAvailable() {
    actor.submit(this::processNextEvent);
  }

  private void adminInit() {
    final ClusterAdminConfiguration adminConfiguration = clusterMetaStore.getAdminConfiguration();
    if (!adminConfiguration.isInitiator()) {
      final AdminRecordMetadata nodeOrdinalMetaMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(NodeOrdinalMetaLifeCycle.CREATING)
              .valueType(AdminValueType.NODE_ORDINAL_META);
      final NodeOrdinalMetaRecord nodeOrdinalMetaRecord =
          new NodeOrdinalMetaRecord().setVersion(1).setMaxNodeOrdinal(INITIAL_NODE_SOURCE);
      final AppendEntry nodeOrdinalMetaAppendEntry =
          RecordAppendEntryFactory.of(nodeOrdinalMetaMetadata, nodeOrdinalMetaRecord);

      final AdminRecordMetadata nodeOrdinalMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(NodeOrdinalLifeCycle.APPLYING)
              .valueType(AdminValueType.NODE_ORDINAL);
      final NodeOrdinalRecord nodeOrdinalRecord =
          new NodeOrdinalRecord().setMemberId(membershipService.getLocalMember().id().id());
      final AppendEntry nodeOrdinalAppendEntry =
          RecordAppendEntryFactory.of(nodeOrdinalMetadata, nodeOrdinalRecord);

      final AdminRecordMetadata partitionResourceMetaMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(PartitionResourceMetaLifeCycle.CREATING)
              .valueType(AdminValueType.PARTITION_RESOURCE_META);
      final PartitionResourceMetaRecord partitionResourceMetaRecord =
          new PartitionResourceMetaRecord().setMaxPartitionResourceId(INITIAL_PARTITION_SOURCE);

      final AppendEntry partitionResourceMetaAppendEntry =
          RecordAppendEntryFactory.of(partitionResourceMetaMetadata, partitionResourceMetaRecord);

      final AdminRecordMetadata partitionResourceMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(PartitionResourceLifeCycle.APPLYING)
              .valueType(AdminValueType.PARTITION_RESOURCE);
      final PartitionResourceRecord partitionResourceRecord =
          new PartitionResourceRecord().setPartitionId(1).setPartitionGroup(ADMIN_RAFT_GROUP);

      final AppendEntry partitionResourceAppendEntry =
          RecordAppendEntryFactory.of(partitionResourceMetadata, partitionResourceRecord);

      // 初始化管理节点调度
      final ManageRaftCfg manage = brokerCfg.getManage();

      final AdminRecordMetadata adminMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(AdminClusterMetaLifeCycle.CREATING)
              .valueType(AdminValueType.ADMIN_CLUSTER_META);
      final AdminClusterMetaRecord clusterMetaRecord =
          new AdminClusterMetaRecord()
              .setMeta(
                  new PartitionInfoMetaRecord()
                      .fromMetadata(adminConfiguration.getAdminPartition()))
              .setCurrentReplicationFactor(1)
              .setReplicationFactor(1)
              .setVersion(1)
              .setCreateTime(logEventWriter.millis());
      final AppendEntry adminAppendEntry =
          RecordAppendEntryFactory.of(adminMetadata, clusterMetaRecord);

      final AdminRecordMetadata adminPlanMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(AdminDispatchPlanLifeCycle.CHANGE_REPLICATION)
              .valueType(AdminValueType.ADMIN_DISPATCH);
      final AdminDispatchPlanRecord clusterPlanMetaRecord =
          new AdminDispatchPlanRecord()
              .setInitialize(true)
              .setExpectReplicationFactor(manage.getReplicationFactor())
              .setDispatchPlanType(AdminDispatchType.CHANGE_REPLICATION);
      final AppendEntry adminPlanAppendEntry =
          RecordAppendEntryFactory.of(adminPlanMetadata, clusterPlanMetaRecord);

      // 初始化业务节点调度
      final BusinessRaftCfg raft = brokerCfg.getRaft();
      final PartitioningCfg partitioning = raft.getPartitioning();
      final AdminRecordMetadata businessMetadata =
          new AdminRecordMetadata()
              .recordType(RecordType.COMMAND)
              .recordVersion(1)
              .brokerVersion(BROKER_VERSION)
              .valueLifeCycle(BusinessDispatchPlanLifeCycle.CHANGE_PARTITION)
              .valueType(AdminValueType.BUSINESS_DISPATCH);

      final BusinessDispatchPlanRecord businessDispatchPlanRecord =
          new BusinessDispatchPlanRecord()
              .setApplyPlan(true)
              .setInitialize(true)
              .setExpectPartitionsCount(partitioning.getPartitionsCount())
              .setDispatchPlanType(BusinessDispatchType.CHANGE_PARTITION);
      final AppendEntry businessAppendEntry =
          RecordAppendEntryFactory.of(businessMetadata, businessDispatchPlanRecord);

      // 发送raft 日志
      logStreamWriter.tryAppend(
          WriteContext.INTERNAL,
          List.of(
              nodeOrdinalMetaAppendEntry,
              nodeOrdinalAppendEntry,
              partitionResourceMetaAppendEntry,
              partitionResourceAppendEntry,
              adminAppendEntry,
              adminPlanAppendEntry,
              businessAppendEntry));
    }
  }
}
