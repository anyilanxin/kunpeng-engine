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
package com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.processor;

import static com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.ExecutionRecordSerialize.decode;
import static com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.ExecutionRecordSerialize.encode;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.copyInto;

import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.cluster.config.topology.PartitionMemberInfo;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.cluster.dispatch.ClusterDispatchLoggers;
import com.anyilanxin.orcheng.cluster.dispatch.DispatchEventBroadcaster;
import com.anyilanxin.orcheng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.AbstractBusinessDispatchProcessor;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.planner.ExecutionRecordFactory;
import com.anyilanxin.orcheng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.*;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.DispatchPlanState;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionRecordValue;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionInfoMetaRecordValue;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionType;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchPlanExecutionLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceMetaLifeCycle;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.repository.admin.AdminImmutableRepository;
import com.anyilanxin.orcheng.repository.admin.modules.business.ImmutableBusinessRepository;
import com.anyilanxin.orcheng.repository.admin.modules.key.ImmutableKeyRepository;
import com.anyilanxin.orcheng.repository.admin.modules.partition.ImmutablePartitionResourceRepository;
import com.anyilanxin.orcheng.structpack.value.IntegerValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.slf4j.Logger;

/**
 * 业务面调度计划执行中命令处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessDispatchClusterExecutingProcessor extends AbstractBusinessDispatchProcessor {
  protected final LogEventWriter writer;
  private final ImmutableBusinessRepository repositoryBusiness;
  private final ImmutablePartitionResourceRepository partitionResourceRepository;
  private final ImmutableKeyRepository repositoryKey;
  private final ClusterTopologyService clusterTopologyService;
  public static final Logger LOGGER = ClusterDispatchLoggers.CLUSTER_DISPATCH;

  public BusinessDispatchClusterExecutingProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
    final AdminImmutableRepository repository = writer.getRepository();
    repositoryBusiness = repository.businessRepository();
    partitionResourceRepository = repository.partitionResourceRepository();
    repositoryKey = repository.keyRepository();
    clusterTopologyService = writer.getClusterTopologyService();
  }

  @Override
  public void processRecord(final AdminLogRecord<BusinessDispatchPlanRecord> record) {
    final BusinessDispatchPlanRecord planRecord = record.getValue();
    final BusinessDispatchPlanRecord dispatchPlan =
        repositoryBusiness.getDispatchPlan(planRecord.getDispatchPlanId());
    if (dispatchPlan == null) {
      throw new RuntimeException("计划不存在");
    }
    if (dispatchPlan.executionPlan().isEmpty()) {
      LOGGER.info("\n\n------->调度计划执行内容为空，直接完成<-------\n");
      dispatchPlan.setDispatchState(DispatchPlanState.SUCCEED);
      writer.addEvent(
          dispatchPlan.getDispatchPlanId(),
          BusinessDispatchPlanLifeCycle.COMPLETED,
          record.getRequestId(),
          dispatchPlan);
    } else {
      handleBootstrapExecutionResource(dispatchPlan, record.getRequestId());
      LOGGER.info("\n\n------->调度计划生成成功<-------\n");
      final StringBuffer stringBuffer = new StringBuffer();
      for (final BusinessDispatchPlanExecutionRecord executionRecord :
          dispatchPlan.executionPlan()) {
        stringBuffer
            .append("\n")
            .append("执行 id:")
            .append(executionRecord.getDispatchPlanExecutionId())
            .append("\n")
            .append("调度 order:")
            .append(executionRecord.getExecutionOrder())
            .append("\n")
            .append("调度 type:")
            .append(executionRecord.getExecutionType())
            .append("\n");
      }
      stringBuffer.append("\n");
      LOGGER.info("\n------->完整执行信息<-------\n{}", stringBuffer);
      dispatchPlan.setDispatchState(DispatchPlanState.EXECUTED);
      writer.addEvent(
          dispatchPlan.getDispatchPlanId(),
          BusinessDispatchPlanLifeCycle.EXECUTED,
          record.getRequestId(),
          dispatchPlan);
      writer.announceDispatch(DispatchEventBroadcaster.BUSINESS, dispatchPlan.getDispatchPlanId());
      final BusinessDispatchPlanExecutionRecord planExecutionRecord =
          dispatchPlan.executionPlan().get(0);
      writer.addCommand(
          planExecutionRecord.getDispatchPlanExecutionId(),
          BusinessDispatchPlanExecutionLifeCycle.EXECUTING,
          record.getRequestId(),
          planExecutionRecord);
    }
  }

  /**
   * 引导分区资源处理：遍历原始执行计划重建新数组，遇到引导明细即查询可迁移的代理资源（事件同步应用， 上一条引导发出的转移移除已生效，本次查询不会再包含已迁移资源），迁移资源升格为分区自身
   * resourceId， 源分区指向捐赠分区，无资源可迁移时自动申请新资源； 接受迁移的引导明细后追加捐赠分区数据手术序列 （收敛单副本 → 冻结 → 拆分拉取 → 删除被移走数据 → 恢复
   * → re-JOIN，见 {@link #appendTransferExecutions}）。 若一条转移明细都未插入，原明细上的变更 （resourceId 回填、planData
   * 重编码）已直接生效，无需替换数组。
   */
  private void handleBootstrapExecutionResource(
      final BusinessDispatchPlanRecord dispatchPlan, final long requestId) {
    final List<BusinessDispatchPlanExecutionRecord> rebuilt = new ArrayList<>();
    for (final BusinessDispatchPlanExecutionRecord executionRecord : dispatchPlan.executionPlan()) {
      if (executionRecord.getExecutionType() != PartitionExecutionType.BOOTSTRAP) {
        final BusinessDispatchPlanExecutionRecord planExecutionRecord =
            new BusinessDispatchPlanExecutionRecord();
        copyInto(executionRecord, planExecutionRecord);
        rebuilt.add(planExecutionRecord);
        if (executionRecord.getExecutionType() == PartitionExecutionType.LEAVE_SOURCE_TRANSFER) {
          final byte[] planData = executionRecord.getPlanData();
          final PartitionLeaveResourceTransferRecord leaveResourceTransferRecord =
              decode(planData, PartitionExecutionType.LEAVE_SOURCE_TRANSFER);
          final PartitionResourceRecord value = new PartitionResourceRecord();
          value.setSourcePartitionId(leaveResourceTransferRecord.getSourcePartitionId());
          value.setSourcePartitionGroup(leaveResourceTransferRecord.getSourcePartitionGroup());
          value.setPartitionGroup(leaveResourceTransferRecord.getPartitionGroup());
          value.setPartitionId(leaveResourceTransferRecord.getPartitionId());
          for (final IntegerValue proxiedResourceId :
              leaveResourceTransferRecord.proxiedResourceIds()) {
            value.proxiedResourceIds().add().setValue(proxiedResourceId.getValue());
          }
          writer.addEvent(PartitionResourceLifeCycle.TRANSFERRED_ADD, requestId, value);
        }
      } else {
        final PartitionBootstrapRecord bootstrapRecord =
            decode(executionRecord.getPlanData(), PartitionExecutionType.BOOTSTRAP);
        final PartitionInfoMetaRecord targetMeta = bootstrapRecord.getTargetMeta();
        if (!bootstrapRecord.isBootstrapSnapshot()) {
          final PartitionResourceRecord partitionResource = applyNewResource(targetMeta, requestId);
          final BusinessDispatchPlanExecutionRecord planExecutionRecord =
              fillBootstrapResource(executionRecord, bootstrapRecord, partitionResource);
          rebuilt.add(planExecutionRecord);
        } else {
          final PartitionResourceRecord transferPartitionResource =
              nextTransfer(targetMeta, requestId);
          if (transferPartitionResource != null) {
            final BusinessDispatchPlanExecutionRecord planExecutionRecord =
                fillBootstrapResource(executionRecord, bootstrapRecord, transferPartitionResource);
            rebuilt.add(planExecutionRecord);
            appendTransferExecutions(
                executionRecord.getDispatchPlanId(),
                bootstrapRecord,
                transferPartitionResource,
                dispatchPlan.getMeta(),
                rebuilt);
          } else {
            final PartitionResourceRecord partitionResource =
                applyNewResource(targetMeta, requestId);
            final BusinessDispatchPlanExecutionRecord planExecutionRecord =
                fillBootstrapResource(executionRecord, bootstrapRecord, partitionResource);
            rebuilt.add(planExecutionRecord);
          }
        }
      }
    }
    if (rebuilt.size() == dispatchPlan.executionPlan().size()) {
      return;
    }
    dispatchPlan.executionPlan().reset();
    dispatchPlan.setExecutionPlan(rebuilt);
    renumberExecutionOrder(dispatchPlan);
  }

  private BusinessDispatchPlanExecutionRecord fillBootstrapResource(
      final BusinessDispatchPlanExecutionRecord executionRecord,
      final PartitionBootstrapRecord bootstrapRecord,
      final PartitionResourceRecord partitionResource) {
    bootstrapRecord.setResourceId(partitionResource.getResourceId());
    executionRecord.setPlanData(encode(bootstrapRecord));
    final BusinessDispatchPlanExecutionRecord planExecutionRecord =
        new BusinessDispatchPlanExecutionRecord();
    copyInto(executionRecord, planExecutionRecord);
    return planExecutionRecord;
  }

  /**
   * 选取可迁移代理资源数量最多的分区，取其首个代理资源升格为引导分区自身 resourceId：发 APPLIED 事件落库新分区资源， 发 TRANSFERRED_REMOVE
   * 事件从捐赠分区资源记录中移除该资源，返回指向捐赠分区的资源记录；无可用资源返回 null
   */
  private PartitionResourceRecord nextTransfer(
      final PartitionInfoMetaRecord targetMeta, final long requestId) {
    final PartitionResourceRecord partitionResourceRecord =
        partitionResourceRepository.getPartitionProxiedResources().stream()
            .max(Comparator.comparingInt(resource -> resource.getProxiedResourceIds().size()))
            .orElse(null);
    if (partitionResourceRecord == null) {
      return null;
    }
    final IntegerValue proxiedResourceIdValue = partitionResourceRecord.proxiedResourceIds().get(0);
    final int proxiedResourceId = proxiedResourceIdValue.getValue();
    final PartitionResourceRecord partitionResource =
        new PartitionResourceRecord()
            .setPartitionGroup(targetMeta.getPartitionGroup())
            .setPartitionId(targetMeta.getPartitionId())
            .setResourceId(proxiedResourceId)
            .setSourcePartitionGroup(partitionResourceRecord.getPartitionGroup())
            .setSourcePartitionId(partitionResourceRecord.getPartitionId());
    // 标记捐赠分区该代理资源已被迁出，应用侧从捐赠分区资源记录中移除
    final PartitionResourceRecord donatorRemove =
        new PartitionResourceRecord()
            .setPartitionGroup(partitionResourceRecord.getPartitionGroup())
            .setPartitionId(partitionResourceRecord.getPartitionId())
            .setResourceId(proxiedResourceId);
    writer.addEvent(PartitionResourceLifeCycle.APPLIED, requestId, partitionResource);
    writer.addEvent(PartitionResourceLifeCycle.TRANSFERRED_REMOVE, requestId, donatorRemove);
    return partitionResource;
  }

  /** 无迁移资源可复用时自动申请新资源：资源标识符从全局元数据递增分配 */
  private PartitionResourceRecord applyNewResource(
      final PartitionInfoMetaRecord partitionMeta, final long requestId) {
    final PartitionResourceMetaRecord resourceMeta =
        partitionResourceRepository.getPartitionResourceMeta();
    resourceMeta.setMaxPartitionResourceId(resourceMeta.getMaxPartitionResourceId() + 1);
    final PartitionResourceRecord partitionResource =
        new PartitionResourceRecord()
            .setPartitionGroup(partitionMeta.getPartitionGroup())
            .setPartitionId(partitionMeta.getPartitionId())
            .setResourceId(resourceMeta.getMaxPartitionResourceId());
    writer.addEvent(PartitionResourceMetaLifeCycle.UPDATED, requestId, resourceMeta);
    writer.addEvent(PartitionResourceLifeCycle.APPLIED, requestId, partitionResource);
    return partitionResource;
  }

  /**
   * 引导明细后追加捐赠分区数据手术序列（见 cluster-dispatch-design 技能 03 号文档 §5）： donor 收敛单副本（LEAVE followers）→
   * 冻结（drain=false 存活侧）→ 拆分数据转移（引导分区成员按资源 id 拉取镜像并安装）→ 删除被移走数据并移除资源台账（donor leader）→ 恢复 → re-JOIN
   * 恢复期望副本。 RESUME 先于 re-JOIN 保证领导确定性（JOIN 发给 follower 本人，不依赖 Leader 身份）。
   */
  private void appendTransferExecutions(
      final long dispatchPlanId,
      final PartitionBootstrapRecord bootstrapRecord,
      final PartitionResourceRecord transferPartitionResource,
      final List<PartitionInfoMetaRecordValue> planMeta,
      final List<BusinessDispatchPlanExecutionRecord> rebuilt) {
    final PartitionId sourcePartitionId =
        PartitionId.from(
            transferPartitionResource.getSourcePartitionGroup(),
            transferPartitionResource.getSourcePartitionId());
    final MemberId sourceLeader = clusterTopologyService.getPartitionLeader(sourcePartitionId);
    if (sourceLeader == null) {
      throw new IllegalArgumentException(
          "捐赠分区 %s-%d 暂无 Leader，无法制定资源转移明细"
              .formatted(sourcePartitionId.group(), sourcePartitionId.id()));
    }
    final PartitionInfoMetaRecord donorMeta = findDonorMeta(planMeta, sourcePartitionId);
    // donor 收敛单副本：逐 follower LEAVE（发给 follower 本人）
    final List<PartitionMemberInfo> donorMembers =
        clusterTopologyService.getPartitionMemberInfo(sourcePartitionId);
    for (final PartitionMemberInfo donorMember : donorMembers) {
      if (!sourceLeader.equals(donorMember.getMemberId())) {
        appendExecution(
            rebuilt,
            ExecutionRecordFactory.leave(
                dispatchPlanId,
                repositoryKey.nextKey(),
                donorMember.getMemberId().id(),
                sourcePartitionId));
      }
    }
    // donor 冻结（存活侧 drain=false：只需引擎静止，不等 sink 排干）
    appendExecution(
        rebuilt,
        ExecutionRecordFactory.freeze(
            dispatchPlanId, repositoryKey.nextKey(), sourceLeader.id(), sourcePartitionId, false));
    // 拆分数据转移：引导节点从捐赠分区（sourcePartition）按资源 id 拉取拆分镜像，在引导分区成员执行
    final PartitionInfoMetaRecord partitionMeta = bootstrapRecord.getPartitionMeta();
    final PartitionBootstrapResourceDataTransferRecord dataTransfer =
        new PartitionBootstrapResourceDataTransferRecord()
            .setPartitionType(PartitionType.BUSINESS)
            .setExecutionType(PartitionExecutionType.BOOTSTRAP_SOURCE_DATA_TRANSFER)
            .setExecutionMemberId(bootstrapRecord.executionMemberId())
            .setPartitionGroup(partitionMeta.getPartitionGroup())
            .setPartitionId(partitionMeta.getPartitionId())
            .setSourcePartitionGroup(transferPartitionResource.getSourcePartitionGroup())
            .setResourceId(transferPartitionResource.getResourceId())
            .setSourcePartitionId(transferPartitionResource.getSourcePartitionId())
            .setDispatchPlanId(dispatchPlanId)
            .setDispatchPlanExecutionId(repositoryKey.nextKey());
    appendExecution(rebuilt, dataTransfer);
    // 删除 donor 被移走数据并标记资源已迁出：仅需捐赠分区 leader 执行（数据删除幂等），busimeta 变更经 raft 同步副本
    final PartitionBootstrapResourceTransferRecord resourceTransfer =
        new PartitionBootstrapResourceTransferRecord()
            .setPartitionType(PartitionType.BUSINESS)
            .setExecutionType(PartitionExecutionType.BOOTSTRAP_SOURCE_TRANSFER)
            .setExecutionMemberId(sourceLeader.id())
            .setPartitionGroup(sourcePartitionId.group())
            .setPartitionId(sourcePartitionId.id())
            .setDispatchPlanId(dispatchPlanId)
            .setDispatchPlanExecutionId(repositoryKey.nextKey())
            .setResourceId(transferPartitionResource.getResourceId());
    appendExecution(rebuilt, resourceTransfer);
    // donor 恢复（仍在单副本时执行，Leader 与计划指定一致），随后 re-JOIN 恢复期望副本
    appendExecution(
        rebuilt,
        ExecutionRecordFactory.resume(
            dispatchPlanId, repositoryKey.nextKey(), sourceLeader.id(), sourcePartitionId));
    for (final PartitionMemberInfo donorMember : donorMembers) {
      if (!sourceLeader.equals(donorMember.getMemberId())) {
        appendExecution(
            rebuilt,
            ExecutionRecordFactory.join(
                dispatchPlanId,
                repositoryKey.nextKey(),
                donorMember.getMemberId().id(),
                donorMeta));
      }
    }
  }

  /** 从计划目标拓扑中取捐赠分区条目（re-JOIN 明细的分区元数据来源）；缺失即编排前置不满足，直接抛出 */
  private PartitionInfoMetaRecord findDonorMeta(
      final List<PartitionInfoMetaRecordValue> planMeta, final PartitionId sourcePartitionId) {
    for (final PartitionInfoMetaRecordValue partitionMeta : planMeta) {
      if (partitionMeta.getPartitionId() == sourcePartitionId.id()
          && partitionMeta.getPartitionGroup().equals(sourcePartitionId.group())) {
        return (PartitionInfoMetaRecord) partitionMeta;
      }
    }
    throw new IllegalArgumentException(
        "计划目标拓扑中不存在捐赠分区 %s-%d，无法制定 re-JOIN 明细"
            .formatted(sourcePartitionId.group(), sourcePartitionId.id()));
  }

  /** 向重建数组追加一条执行明细并填充公共字段（id、负载、目标成员），字段与计划制定侧 addExecution 保持一致 */
  private void appendExecution(
      final List<BusinessDispatchPlanExecutionRecord> rebuilt, final UnifiedRecordValue payload) {
    final PartitionExecutionRecordValue executionPayload = (PartitionExecutionRecordValue) payload;
    final BusinessDispatchPlanExecutionRecord executionRecord =
        new BusinessDispatchPlanExecutionRecord();
    rebuilt.add(executionRecord);
    executionRecord
        .setDispatchPlanId(executionPayload.getDispatchPlanId())
        .setDispatchPlanExecutionId(executionPayload.getDispatchPlanExecutionId())
        .setPlanData(encode(payload))
        .setDispatchMemberId(executionPayload.executionMemberId())
        .setPartitionType(PartitionType.BUSINESS)
        .setExecutionType(executionPayload.getExecutionType())
        .setExecutionMemberId(executionPayload.executionMemberId());
  }

  /** 插入转移明细后按列表顺序重编全部明细的执行顺序 */
  private void renumberExecutionOrder(final BusinessDispatchPlanRecord dispatchPlan) {
    int order = 0;
    for (final BusinessDispatchPlanExecutionRecord executionRecord : dispatchPlan.executionPlan()) {
      executionRecord.setExecutionOrder(order++);
    }
  }

  @Override
  public BusinessDispatchPlanLifeCycle valueLifeCycle() {
    return BusinessDispatchPlanLifeCycle.EXECUTING;
  }
}
