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
package com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.planner.generator;

import static com.anyilanxin.orcheng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GROUP;

import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.planner.AbstractDispatchPlanGenerator;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.planner.ExecutionRecordFactory;
import com.anyilanxin.orcheng.cluster.raft.partition.PartitionMetadata;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.PartitionInfoMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchType;
import com.anyilanxin.orcheng.repository.admin.modules.key.ImmutableKeyRepository;
import com.anyilanxin.orcheng.repository.admin.modules.partition.ImmutablePartitionResourceRepository;
import java.util.*;

/**
 * CHANGE_PARTITION 调度计划生成器：分区总数由历史值调整至期望值，副本因子不变。
 *
 * <p>历史拓扑取自计划记录的 oldMeta：
 *
 * <ul>
 *   <li>oldMeta 为空：全量初始化计划（与 isInitialize 无关），分区 ID 从 1 起生成整个集群分区， 引导不携带快照镜像（集群无既有数据）；
 *   <li>期望值大于历史值：在现有最大分区 ID 上递增扩容，新增分区按 round-robin 分配成员， 引导携带快照镜像（从既有分区引导数据）；
 *   <li>期望值小于历史值：保留分区 ID 最小的期望数量个分区；双侧（被缩分区与接收分区）非 Leader 成员先经正常 leave
 *       协议离开收敛单副本，接收分区冻结（存活侧仅引擎静止）后逐对"冻结被缩分区（销毁侧引擎+sink 两段排水）→ 数据合并"， 被缩分区 Leader 停止销毁、资源标识符转移至保留分区
 *       Leader，计划末尾接收分区统一 RESUME 并 re-JOIN 恢复期望副本（完整序列见 cluster-dispatch-design 技能 03 号文档）；已是
 *       Leader 单副本的分区（如单副本分区） 无非 Leader 离开步骤，仅冻结、合并、销毁与转移；
 *   <li>期望值等于历史值：生成空计划。
 * </ul>
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class ChangePartitionDispatchPlanGenerator extends AbstractDispatchPlanGenerator {

  public ChangePartitionDispatchPlanGenerator(
      final ImmutableKeyRepository repositoryKey,
      final ClusterTopologyService clusterTopologyService,
      final ImmutablePartitionResourceRepository partitionResourceRepository) {
    super(repositoryKey, clusterTopologyService, partitionResourceRepository);
  }

  @Override
  public BusinessDispatchType dispatchType() {
    return BusinessDispatchType.CHANGE_PARTITION;
  }

  @Override
  public BusinessDispatchPlanRecord createPlan(
      final BusinessDispatchPlanRecord plan, final Set<MemberId> memberIds) {
    final int expectPartitionsCount = plan.getExpectPartitionsCount();
    final List<PartitionInfoMetaRecord> oldPartitions = oldPartitions(plan);
    if (oldPartitions.isEmpty()) {
      return createInitializePlan(plan, memberIds, expectPartitionsCount);
    }
    final int currentCount = oldPartitions.size();
    if (expectPartitionsCount > currentCount) {
      return createScaleUpPlan(
          plan, memberIds, oldPartitions, expectPartitionsCount - currentCount);
    }
    if (expectPartitionsCount < currentCount) {
      return createScaleDownPlan(plan, oldPartitions, expectPartitionsCount);
    }
    return assembleFromDiff(plan, oldPartitions, new ArrayList<>(oldPartitions))
        .setExpectPartitionsCount(expectPartitionsCount);
  }

  /** 初始化计划：oldMeta 为空（与 isInitialize 无关）；分区 ID 从 1 起生成整个集群分区，引导不携带快照镜像 */
  private BusinessDispatchPlanRecord createInitializePlan(
      final BusinessDispatchPlanRecord plan,
      final Set<MemberId> memberIds,
      final int expectPartitionsCount) {
    final int replicationFactor = plan.getExpectReplicationFactor();
    final List<PartitionId> newPartitionIds = new ArrayList<>(expectPartitionsCount);
    for (int i = 1; i <= expectPartitionsCount; i++) {
      newPartitionIds.add(PartitionId.from(BUSINESS_RAFT_GROUP, i));
    }
    final Map<Integer, PartitionMetadata> newLayout =
        distribute(memberIds, newPartitionIds, replicationFactor);
    final List<PartitionInfoMetaRecord> target = new ArrayList<>(newLayout.size());
    for (final PartitionMetadata metadata : newLayout.values()) {
      target.add(partitionMeta(metadata));
    }
    return assembleFromDiff(plan, List.of(), target)
        .setExpectPartitionsCount(expectPartitionsCount);
  }

  /** 扩容计划：在现有最大分区 ID 上递增新增分区，按 round-robin 分配成员 */
  private BusinessDispatchPlanRecord createScaleUpPlan(
      final BusinessDispatchPlanRecord plan,
      final Set<MemberId> memberIds,
      final List<PartitionInfoMetaRecord> oldPartitions,
      final int delta) {
    final int replicationFactor = plan.getExpectReplicationFactor();
    final String partitionGroup = oldPartitions.getFirst().getPartitionGroup();
    final int basePartitionId =
        oldPartitions.stream()
            .mapToInt(PartitionInfoMetaRecord::getPartitionId)
            .max()
            .orElseThrow();
    final List<PartitionId> newPartitionIds = new ArrayList<>(delta);
    for (int i = 1; i <= delta; i++) {
      newPartitionIds.add(PartitionId.from(partitionGroup, basePartitionId + i));
    }
    final Map<Integer, PartitionMetadata> newLayout =
        distribute(memberIds, newPartitionIds, replicationFactor);
    // 目标拓扑：当前分区 + 新增分区
    final List<PartitionInfoMetaRecord> target = new ArrayList<>(oldPartitions);
    for (final PartitionMetadata metadata : newLayout.values()) {
      target.add(partitionMeta(metadata));
    }
    return assembleFromDiff(plan, oldPartitions, target)
        .setExpectPartitionsCount(plan.getExpectPartitionsCount());
  }

  /**
   * 缩容计划：保留分区 ID 最小的期望数量个分区。完整序列（见 cluster-dispatch-design 技能 03 号文档 §4）：
   *
   * <ol>
   *   <li>双侧收敛单副本——被缩分区与接收分区的非 Leader 成员全部 leave（合并直接写接收分区 Leader RocksDB、绕过 raft
   *       日志，多副本下手术窗口内任何选举都会让手术效果丢失/分歧）；
   *   <li>逐对手术（串行交错冻结）——接收分区首次合并前冻结一次（drain=false，存活侧仅引擎静止）， 每个被缩分区冻结（drain=true，销毁侧 引擎+sink
   *       两段排水，销毁前日志完整外发）后合并；交错序使未冻结的被缩分区此间继续服务；
   *   <li>被缩分区 Leader 本地停止销毁（最后一个成员无法走 leave 协议）；
   *   <li>资源标识符转移至保留分区 Leader（源分区销毁后再转移，避免资源标识符双归属）；
   *   <li>计划末尾统一恢复——接收分区 RESUME 解冻并 re-JOIN 恢复期望副本：接收 N 份来源只在最终 状态上做一次 follower 快照安装，follower
   *       永远看不到手术中间态。
   * </ol>
   */
  private BusinessDispatchPlanRecord createScaleDownPlan(
      final BusinessDispatchPlanRecord plan,
      final List<PartitionInfoMetaRecord> oldPartitions,
      final int expectPartitionsCount) {
    // 分区按 ID 升序，保留前 expectPartitionsCount 个，移除其余分区
    final List<PartitionInfoMetaRecord> keptPartitions =
        oldPartitions.subList(0, expectPartitionsCount);
    final List<PartitionInfoMetaRecord> removedPartitions =
        oldPartitions.subList(expectPartitionsCount, oldPartitions.size());

    final BusinessDispatchPlanRecord dispatchPlan =
        newPlan(plan).setExpectPartitionsCount(expectPartitionsCount);
    final long dispatchPlanId = plan.getDispatchPlanId();
    // 接收分区 = 合并映射实际命中的保留分区（removedCount < keptCount 时仅前若干个命中，
    // 未命中者不参与手术——无谓的收敛/恢复只徒增停服窗口与副本折腾）
    final List<PartitionInfoMetaRecord> receivingTargets =
        new ArrayList<>(Math.min(removedPartitions.size(), keptPartitions.size()));
    final Set<Integer> receivingTargetIds = new HashSet<>();
    for (int i = 0; i < removedPartitions.size(); i++) {
      final PartitionInfoMetaRecord target = keptPartitions.get(i % keptPartitions.size());
      if (receivingTargetIds.add(target.getPartitionId())) {
        receivingTargets.add(target);
      }
    }
    // 第一阶段：双侧收敛单副本（被缩分区 + 接收分区，非 Leader 成员走正常 leave 协议离开）
    for (final PartitionInfoMetaRecord partition : removedPartitions) {
      addNonLeaderLeaves(dispatchPlan, dispatchPlanId, partition);
    }
    for (final PartitionInfoMetaRecord partition : receivingTargets) {
      addNonLeaderLeaves(dispatchPlan, dispatchPlanId, partition);
    }
    // 第二阶段：逐对手术（串行交错冻结）；资源标识符转移明细一并预构造，待源分区销毁后（第四阶段）再下发
    final List<PartitionLeaveResourceTransferRecord> resourceTransfers =
        new ArrayList<>(removedPartitions.size());
    final List<String> resourceTransferMembers = new ArrayList<>(removedPartitions.size());
    final Set<Integer> frozenTargets = new HashSet<>();
    for (int i = 0; i < removedPartitions.size(); i++) {
      final PartitionInfoMetaRecord source = removedPartitions.get(i);
      final PartitionInfoMetaRecord target = keptPartitions.get(i % keptPartitions.size());
      final MemberId sourceLeader = requireLeader(source);
      final MemberId targetLeader = requireLeader(target);
      // 接收分区首次接收前冻结一次，之后保持单副本+冻结承接多份来源，无收敛/恢复折腾
      if (frozenTargets.add(target.getPartitionId())) {
        addExecution(
            dispatchPlan,
            ExecutionRecordFactory.freeze(
                dispatchPlanId, nextExecutionId(), targetLeader.id(), partitionIdOf(target), false),
            targetLeader.id());
      }
      // 销毁侧冻结：drain=true 两段排水，被缩分区日志在销毁前完整送达外部 sink
      addExecution(
          dispatchPlan,
          ExecutionRecordFactory.freeze(
              dispatchPlanId, nextExecutionId(), sourceLeader.id(), partitionIdOf(source), true),
          sourceLeader.id());
      // 资源标识符随数据一并转移：按计划期快照读取被缩分区的资源信息填充到合并与转移明细， 自身 resourceId
      // 降格为代理资源并入集合（尚未分配资源时保持空集合）
      final PartitionResourceRecord partitionResource =
          partitionResourceRepository.getPartitionResource(
              source.getPartitionGroup(), source.getPartitionId());
      final PartitionLeaveResourceDataTransferRecord dataMerge =
          ExecutionRecordFactory.dataMerge(
              dispatchPlanId,
              nextExecutionId(),
              sourceLeader.id(),
              partitionIdOf(source),
              partitionIdOf(target));
      final PartitionLeaveResourceTransferRecord resourceTransfer =
          ExecutionRecordFactory.resourceTransfer(
              dispatchPlanId,
              nextExecutionId(),
              targetLeader.id(),
              partitionIdOf(target),
              partitionIdOf(source));
      if (partitionResource != null) {
        dataMerge.proxiedResourceIds().add().setValue(partitionResource.getResourceId());
        resourceTransfer.proxiedResourceIds().add().setValue(partitionResource.getResourceId());
        for (final Integer proxiedResourceId : partitionResource.getProxiedResourceIds()) {
          dataMerge.proxiedResourceIds().add().setValue(proxiedResourceId);
          resourceTransfer.proxiedResourceIds().add().setValue(proxiedResourceId);
        }
      }
      addExecution(dispatchPlan, dataMerge, sourceLeader.id());
      resourceTransfers.add(resourceTransfer);
      resourceTransferMembers.add(targetLeader.id());
    }
    // 第三阶段：被缩分区 Leader 停止分区并销毁（排水已完成，日志删除对外部无损）
    for (final PartitionInfoMetaRecord partition : removedPartitions) {
      final MemberId leader = requireLeader(partition);
      addExecution(
          dispatchPlan,
          ExecutionRecordFactory.stop(
              dispatchPlanId, nextExecutionId(), leader.id(), partitionIdOf(partition)),
          leader.id());
    }
    // 第四阶段：分区资源标识符转移至保留分区 Leader
    for (int i = 0; i < resourceTransfers.size(); i++) {
      addExecution(dispatchPlan, resourceTransfers.get(i), resourceTransferMembers.get(i));
    }
    // 第五阶段：计划末尾统一恢复——接收分区解冻 + re-JOIN 恢复期望副本（未命中合并映射的保留分区全程不动）
    for (final PartitionInfoMetaRecord target : receivingTargets) {
      final MemberId targetLeader = requireLeader(target);
      addExecution(
          dispatchPlan,
          ExecutionRecordFactory.resume(
              dispatchPlanId, nextExecutionId(), targetLeader.id(), partitionIdOf(target)),
          targetLeader.id());
      for (final MemberId member : nonLeadersOf(target)) {
        addExecution(
            dispatchPlan,
            ExecutionRecordFactory.join(dispatchPlanId, nextExecutionId(), member.id(), target),
            member.id());
      }
    }
    // 最终拓扑：保留分区维持原拓扑，被缩分区移除
    dispatchPlan.setMeta(new ArrayList<>(keptPartitions));
    return dispatchPlan;
  }

  /** 分区非 Leader 成员逐个生成 leave 明细（成员仍在配置中，走正常 leave 协议，分区收敛为 Leader 单副本） */
  private void addNonLeaderLeaves(
      final BusinessDispatchPlanRecord dispatchPlan,
      final long dispatchPlanId,
      final PartitionInfoMetaRecord partition) {
    for (final MemberId member : nonLeadersOf(partition)) {
      addExecution(
          dispatchPlan,
          ExecutionRecordFactory.leave(
              dispatchPlanId, nextExecutionId(), member.id(), partitionIdOf(partition)),
          member.id());
    }
  }

  /** 分区中非 Leader 的成员列表（按成员 ID 升序） */
  private List<MemberId> nonLeadersOf(final PartitionInfoMetaRecord partition) {
    final MemberId leader = requireLeader(partition);
    final List<MemberId> nonLeaders = new ArrayList<>();
    for (final MemberId member : membersOf(partition)) {
      if (!member.equals(leader)) {
        nonLeaders.add(member);
      }
    }
    nonLeaders.sort(MEMBER_ORDER);
    return nonLeaders;
  }
}
