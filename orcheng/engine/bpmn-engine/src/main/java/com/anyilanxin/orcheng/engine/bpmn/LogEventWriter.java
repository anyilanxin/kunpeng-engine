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
package com.anyilanxin.orcheng.engine.bpmn;

import static com.anyilanxin.orcheng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GLOBAL_SOURCE;
import static com.anyilanxin.orcheng.protocol.common.Protocol.DEPLOYMENT_PARTITION;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.bufferAsString;

import com.anyilanxin.orcheng.actor.scheduling.SchedulerCheckerAware;
import com.anyilanxin.orcheng.actor.scheduling.TimerClock;
import com.anyilanxin.orcheng.bpm.parse.bpmn.BpmnFactory;
import com.anyilanxin.orcheng.bpm.parse.bpmn.BpmnValidator;
import com.anyilanxin.orcheng.bpm.parse.bpmn.transformation.BpmnTransformer;
import com.anyilanxin.orcheng.bpm.parse.dmn.DmnFactory;
import com.anyilanxin.orcheng.bpm.parse.dmn.DmnValidator;
import com.anyilanxin.orcheng.bpm.parse.dmn.transformation.DmnTransformer;
import com.anyilanxin.orcheng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.orcheng.engine.bpmn.command.behavior.Behavior;
import com.anyilanxin.orcheng.engine.bpmn.command.behavior.impl.BehaviorImpl;
import com.anyilanxin.orcheng.engine.bpmn.command.distribute.parallel.DistributeParallelChecker;
import com.anyilanxin.orcheng.engine.bpmn.command.distribute.serial.DistributeSerialChecker;
import com.anyilanxin.orcheng.engine.bpmn.command.historycleanup.HistoryCleanupDueDateChecker;
import com.anyilanxin.orcheng.engine.bpmn.command.job.JobTimeoutChecker;
import com.anyilanxin.orcheng.engine.bpmn.command.timer.TimerDueDateChecker;
import com.anyilanxin.orcheng.engine.bpmn.command.timer.TimerTriggerMetrics;
import com.anyilanxin.orcheng.engine.dmn.DmnEngine;
import com.anyilanxin.orcheng.engine.dmn.DmnEngineFactory;
import com.anyilanxin.orcheng.engine.script.ScriptEngine;
import com.anyilanxin.orcheng.protocol.business.ValueLifeCycle;
import com.anyilanxin.orcheng.protocol.business.ValueType;
import com.anyilanxin.orcheng.protocol.business.impl.RecordMetadata;
import com.anyilanxin.orcheng.protocol.business.impl.eventlog.BusinessLogRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.DefaultRecordValueMapper;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.empty.EmptyResponseRecord;
import com.anyilanxin.orcheng.protocol.business.record.RecordType;
import com.anyilanxin.orcheng.protocol.business.record.RecordValueMapper;
import com.anyilanxin.orcheng.protocol.business.record.commandapi.CommandApiValueLifeCycle;
import com.anyilanxin.orcheng.protocol.business.record.commandapi.record.empty.CommandApiEmptyValueLifeCycle;
import com.anyilanxin.orcheng.protocol.common.LanguageType;
import com.anyilanxin.orcheng.protocol.common.Protocol;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.protocol.common.VersionInfo;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.BusinessRepositoryFactory;
import com.anyilanxin.orcheng.repository.business.ImmutableBusinessRepository;
import com.anyilanxin.orcheng.repository.business.modules.key.MutableKeyGeneratorRepository;
import com.anyilanxin.orcheng.utils.VersionUtil;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.agrona.DirectBuffer;
import org.agrona.collections.IntHashSet;
import org.springframework.beans.factory.BeanFactory;

/**
 * 日志事件写入器：将事件 Record 追加写入分区日志。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class LogEventWriter {
  // Broker 版本在启动时即固定；解析 semver 字符串开销不小（正则 + 3 次
  // Integer.parseInt + 分配），因此只解析缓存一次，避免每次写事件都重新解析。
  public static final VersionInfo BROKER_VERSION = VersionInfo.parse(VersionUtil.getVersion());

  /**
   * job 超时扫描单轮上限。截断即零延迟续扫，上限太小会让每轮固定开销（定时器到期 → 唤醒 → 车道执行 → RocksDB 读 → 追加）占比过高： 上限 10 时积压期约 1000
   * 轮/秒。
   */
  private static final int JOB_TIMEOUT_SCAN_BATCH_SIZE = 100;

  private final BusinessRepository repository;
  private final ProcessingCollectSupplier collectSupplier;
  private final int partitionId;
  private final RaftPartitionResources partitionResources;
  private final BeanFactory beanFactory;
  private final BpmnTransformer bpmnTransformer;
  private final BpmnValidator bpmnValidator;
  private final DmnTransformer dmnTransformer;
  private final DmnValidator dmnValidator;
  private final DmnEngine dmnEngine;
  private final InterPartitionCommandSender commandSender;
  private final MutableKeyGeneratorRepository keyGenerator;
  private final Behavior behavior;
  private final MeterRegistry meterRegistry;
  private final RecordValueMapper valueMapper = DefaultRecordValueMapper.getInstance();
  private final TimerClock clock;
  private final TimerTriggerMetrics timerTriggerMetrics;
  private final boolean isLeaderPartition;
  private final List<SchedulerCheckerAware<ValueLifeCycle>> checkerAwareList = new ArrayList<>();
  private TimerDueDateChecker timerChecker;
  private final BusinessRepositoryFactory repositoryFactory;
  private final JobDeliveryPort deliveryPort;

  public LogEventWriter(
      final BusinessRepositoryFactory repositoryFactory,
      final TimerClock clock,
      final BusinessRepository repository,
      final ProcessingCollectSupplier collectSupplier,
      final RaftPartitionResources partitionResources,
      final int partitionId,
      final BeanFactory beanFactory,
      final InterPartitionCommandSender commandSender,
      final JobDeliveryPort deliveryPort,
      final MeterRegistry meterRegistry) {
    this.partitionResources = partitionResources;
    this.repository = repository;
    this.deliveryPort = deliveryPort;
    this.meterRegistry = meterRegistry;
    this.repositoryFactory = repositoryFactory;
    this.clock = clock;
    timerTriggerMetrics = new TimerTriggerMetrics(meterRegistry, partitionId);
    this.collectSupplier = collectSupplier;
    this.partitionId = partitionId;
    this.beanFactory = beanFactory;
    final ScriptEngine expressionLanguage = BpmnFactory.createExpressionLanguage(beanFactory);
    bpmnTransformer = BpmnFactory.createTransformer(expressionLanguage);
    bpmnValidator = BpmnFactory.createValidator(beanFactory, 12 * 1024);

    dmnTransformer = DmnFactory.createTransformer(expressionLanguage);
    dmnValidator = new DmnValidator();
    dmnEngine =
        DmnEngineFactory.getInstance()
            .feelEngine(expressionLanguage)
            .meterRegistry(meterRegistry)
            .build();

    this.commandSender = commandSender;
    initCheckerAware(repositoryFactory);
    keyGenerator = repository.keyGeneratorRepository();

    behavior = new BehaviorImpl(this, timerChecker, commandSender);
    isLeaderPartition = partitionId == DEPLOYMENT_PARTITION;
  }

  private void initCheckerAware(final BusinessRepositoryFactory repositoryFactory) {
    // 5 个检查器都只在同一 compute 车道线程上顺序执行，共用一份仓库实例（主处理 actor 的 repository 与车道线程并发，保持独立）
    final BusinessRepository checkerRepository = repositoryFactory.create();

    final JobTimeoutChecker jobChecker =
        new JobTimeoutChecker(
            checkerRepository.jobRepository(),
            Duration.ofSeconds(1),
            JOB_TIMEOUT_SCAN_BATCH_SIZE,
            clock);

    timerChecker = new TimerDueDateChecker(checkerRepository.timerEventRepository(), clock);

    final HistoryCleanupDueDateChecker historyCleanupDueDateChecker =
        new HistoryCleanupDueDateChecker(checkerRepository.historyCleanupRepository(), clock);

    final DistributeParallelChecker distributeParallelProcessor =
        new DistributeParallelChecker(checkerRepository.distributeParallelRepository());
    final DistributeSerialChecker distributeSerialProcessor =
        new DistributeSerialChecker(checkerRepository.distributeSerialRepository());

    checkerAwareList.add(jobChecker);
    checkerAwareList.add(timerChecker);
    checkerAwareList.add(distributeParallelProcessor);
    checkerAwareList.add(distributeSerialProcessor);
    checkerAwareList.add(historyCleanupDueDateChecker);
  }

  /** 当前命令链授权元数据（信封 JSON，null=未携带）：分发层每条记录边界重置，本链生成记录自动携带 */
  private DirectBuffer currentAuthorizationMetadata;

  /** 当前命令链请求语言（UNSET=未携带）：分发层每条记录边界重置，本链生成记录自动携带（a→b 同步继承） */
  private LanguageType currentLanguage = LanguageType.UNSET;

  /** 分发层注入当前命令链的授权元数据信封；null 清空（跨落库/时间边界的记录链自然丢失，v3 规则） */
  public LogEventWriter authorizationMetadata(final DirectBuffer authorizationMetadata) {
    this.currentAuthorizationMetadata = authorizationMetadata;
    return this;
  }

  /**
   * @return 当前命令链授权元数据 JSON 文本；未携带为空串
   */
  public String currentAuthorizationMetadata() {
    return currentAuthorizationMetadata == null ? "" : bufferAsString(currentAuthorizationMetadata);
  }

  /** 分发层注入当前命令链的请求语言；UNSET=未携带（跨落库/时间边界生成的记录自然丢失，消费端走集群兜底语言） */
  public LogEventWriter language(final LanguageType language) {
    this.currentLanguage = language == null ? LanguageType.UNSET : language;
    return this;
  }

  /**
   * @return 当前命令链请求语言；未携带为 {@link LanguageType#UNSET}
   */
  public LanguageType currentLanguage() {
    return currentLanguage;
  }

  /** 生成记录信封携带当前命令链授权元数据（未携带时不写入） */
  private void applyAuthorizationMetadata(final RecordMetadata metadata) {
    if (currentAuthorizationMetadata != null) {
      metadata.authorizationMetadata(currentAuthorizationMetadata);
    }
  }

  /** 生成记录信封携带当前命令链请求语言（UNSET 原样编码，语义与授权元数据未携带对齐） */
  private void applyLanguage(final RecordMetadata metadata) {
    metadata.language(currentLanguage);
  }

  public void addCommand(
      final ValueLifeCycle lifeCycle, final long requestId, final UnifiedRecordValue recordValue) {
    addCommand(-1, lifeCycle, requestId, recordValue);
  }

  public void addCommand(
      final long key,
      final ValueLifeCycle lifeCycle,
      final long requestId,
      final UnifiedRecordValue recordValue) {
    final RecordMetadata metadata = new RecordMetadata();
    metadata
        .valueLifeCycle(lifeCycle)
        .recordType(RecordType.COMMAND)
        .valueType(lifeCycle.getValueType())
        .recordVersion(1)
        .brokerVersion(BROKER_VERSION)
        .batchOperationReference(-1)
        .operationReference(-1)
        .requestId(requestId);
    applyAuthorizationMetadata(metadata);
    applyLanguage(metadata);
    collectSupplier.get().addCommand(key, valueMapper.copyValue(lifeCycle, recordValue), metadata);
  }

  public void addCommandWrite(final UnifiedRecordValue recordValue, final RecordMetadata metadata) {
    collectSupplier.get().addCommandWrite(recordValue, metadata);
  }

  public void addCommand(
      final long key,
      final ValueLifeCycle lifeCycle,
      final long requestId,
      final long batchOperationReference,
      final UnifiedRecordValue recordValue) {
    final RecordMetadata metadata = new RecordMetadata();
    metadata
        .valueLifeCycle(lifeCycle)
        .recordType(RecordType.COMMAND)
        .valueType(lifeCycle.getValueType())
        .recordVersion(1)
        .brokerVersion(BROKER_VERSION)
        .batchOperationReference(batchOperationReference)
        .operationReference(-1)
        .requestId(requestId);
    applyAuthorizationMetadata(metadata);
    applyLanguage(metadata);
    collectSupplier.get().addCommand(key, valueMapper.copyValue(lifeCycle, recordValue), metadata);
  }

  public void addCommand(
      final long key,
      final ValueLifeCycle lifeCycle,
      final long requestId,
      final long operationReference,
      final long batchOperationReference,
      final UnifiedRecordValue recordValue) {
    final RecordMetadata metadata = new RecordMetadata();
    metadata
        .valueLifeCycle(lifeCycle)
        .recordType(RecordType.COMMAND)
        .valueType(lifeCycle.getValueType())
        .recordVersion(1)
        .brokerVersion(BROKER_VERSION)
        .operationReference(operationReference)
        .batchOperationReference(batchOperationReference)
        .requestId(requestId);
    applyAuthorizationMetadata(metadata);
    applyLanguage(metadata);
    collectSupplier.get().addCommand(key, valueMapper.copyValue(lifeCycle, recordValue), metadata);
  }

  public void addSideEffect(final SideEffectProducer producer) {
    collectSupplier.get().addSideEffect(producer);
  }

  public void addEvent(
      final long key,
      final ValueLifeCycle lifeCycle,
      final long requestId,
      final UnifiedRecordValue recordValue) {
    // addEvent（写日志）与 addState（应用仓储）都只读 metadata 字段，引擎 actor 单线程执行，
    // 共享同一实例是安全的。
    final RecordMetadata metadata = new RecordMetadata();

    metadata
        .valueLifeCycle(lifeCycle)
        .recordType(RecordType.EVENT)
        .valueType(lifeCycle.getValueType())
        .recordVersion(1)
        .brokerVersion(BROKER_VERSION)
        .batchOperationReference(-1)
        .operationReference(-1)
        .requestId(requestId);
    applyAuthorizationMetadata(metadata);
    applyLanguage(metadata);
    final UnifiedRecordValue value = valueMapper.copyValue(lifeCycle, recordValue);
    collectSupplier.get().addEvent(key, value, metadata);
    collectSupplier.get().addState(key, value, metadata);
    // 变量记录落库后失效批次快照缓存：任何写入方（含 VariableBehavior 之外的处理器）都经此钩子
    if (lifeCycle.getValueType() == ValueType.VARIABLE) {
      behavior.variableBehavior().invalidateScope(key);
    }
  }

  public void adResponse(
      final CommandApiValueLifeCycle lifeCycle,
      final long requestId,
      final UnifiedRecordValue recordValue) {
    collectSupplier.get().adResponse(lifeCycle, requestId, recordValue);
  }

  public void adEmptyResponse(final long requestId, final long key) {
    final EmptyResponseRecord empty = new EmptyResponseRecord();
    empty.setKey(key);
    collectSupplier.get().adResponse(CommandApiEmptyValueLifeCycle.RESPONSE, requestId, empty);
  }

  public void adEmptyResponse(final BusinessLogRecord record) {
    final EmptyResponseRecord empty = new EmptyResponseRecord();
    empty.setKey(record.getKey());
    collectSupplier
        .get()
        .adResponse(CommandApiEmptyValueLifeCycle.RESPONSE, record.getRequestId(), empty);
  }

  public void adErrorResponse(final long requestId, final int code, final String message) {
    collectSupplier.get().adErrorResponse(requestId, code, message);
  }

  public ImmutableBusinessRepository getRepository() {
    return repository;
  }

  public MutableKeyGeneratorRepository getKeyRepository() {
    return repository.keyGeneratorRepository();
  }

  public InterPartitionCommandSender getCommandSender() {
    return commandSender;
  }

  public int getResourceId() {
    return partitionResources.getResourceId();
  }

  /** 本分区编号（job 可消费广播等按分区寻址的出口使用） */
  public int getPartitionId() {
    return partitionId;
  }

  public IntHashSet getProxiedResourceIds() {
    return partitionResources.getProxiedResourceIds();
  }

  public BeanFactory getBeanFactory() {
    return beanFactory;
  }

  public BpmnTransformer getBpmnTransformer() {
    return bpmnTransformer;
  }

  public BpmnValidator getBpmnValidator() {
    return bpmnValidator;
  }

  public DmnTransformer getDmnTransformer() {
    return dmnTransformer;
  }

  public DmnValidator getDmnValidator() {
    return dmnValidator;
  }

  public DmnEngine getDmnEngine() {
    return dmnEngine;
  }

  public IntHashSet getActivityResourceIds() {
    return commandSender.getActivityResourceIds();
  }

  public IntHashSet getActivityPartitionIds() {
    return commandSender.getActivityPartitionIds();
  }

  public long nextGlobalKey() {
    return keyGenerator.nextKey(BUSINESS_RAFT_GLOBAL_SOURCE);
  }

  public long nextKey(final int resourceId) {
    return keyGenerator.nextKey(resourceId);
  }

  public long nextResourceKey() {
    return keyGenerator.nextKey(getResourceId());
  }

  public boolean isLeaderPartition() {
    return isLeaderPartition;
  }

  public long nextResourceKey(final long key) {
    final int resourceId = Protocol.decodeResourceId(key);
    if (resourceId == 1) {
      return keyGenerator.nextKey(getResourceId());
    } else {
      return keyGenerator.nextKey(resourceId);
    }
  }

  public Behavior behavior() {
    return behavior;
  }

  /** 引擎侧 job 流推送端口（broker 层装配注入；null = 派发面未装配） */
  public JobDeliveryPort getJobDeliveryPort() {
    return deliveryPort;
  }

  public TimerClock clock() {
    return clock;
  }

  public long millis() {
    return clock.millis();
  }

  /** 记录 BPMN timer 从 dueDate 到一次有效处理尝试的延迟；失败重试会形成多次样本。 */
  public void observeTimerDueLag(final long dueDate) {
    timerTriggerMetrics.observeDueLag(dueDate, millis());
  }

  List<SchedulerCheckerAware<ValueLifeCycle>> schedulerCheckerAwares() {
    return checkerAwareList;
  }
}
