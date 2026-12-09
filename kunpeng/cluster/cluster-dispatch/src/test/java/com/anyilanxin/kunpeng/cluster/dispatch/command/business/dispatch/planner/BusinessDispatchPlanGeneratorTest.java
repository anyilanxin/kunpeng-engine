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
package com.anyilanxin.kunpeng.cluster.dispatch.command.business.dispatch.planner;

import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GROUP;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.cluster.dispatch.command.business.dispatch.planner.generator.ChangePartitionDispatchPlanGenerator;
import com.anyilanxin.kunpeng.cluster.dispatch.command.business.dispatch.planner.generator.ChangeReplicationDispatchPlanGenerator;
import com.anyilanxin.kunpeng.cluster.dispatch.command.business.dispatch.planner.generator.ClusterBalanceDispatchPlanGenerator;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.*;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceDataTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchType;
import com.anyilanxin.kunpeng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.kunpeng.repository.admin.modules.partition.ImmutablePartitionResourceRepository;
import java.util.*;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 各调度策略 {@code createPlan} 算法测试。
 *
 * <p>只验证单个策略的计划生成逻辑：执行明细 ID 使用本地自增序列生成，分区 Leader 通过 {@link ClusterTopologyService}
 * 桩返回。 拓扑桩约定：分区 Leader 固定为 sortedMembers[(分区 ID - 1) % size]，分区资源默认为空（未分配资源）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class BusinessDispatchPlanGeneratorTest {
  private static final String GROUP = BUSINESS_RAFT_GROUP;
  private static final MemberId M0 = MemberId.from("member-0");
  private static final MemberId M1 = MemberId.from("member-1");
  private static final MemberId M2 = MemberId.from("member-2");

  @Test
  void balanceShouldDeriveJoinsAndLeavesFromTargetLayout() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CLUSTER_BALANCE, 10L).setExpectReplicationFactor(2);
    partition(planRecord, 1, "member-0", "member-0", "member-2");
    partition(planRecord, 2, "member-1", "member-1", "member-2");

    final BusinessDispatchPlanRecord plan =
        balanceGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertThat(plan.getDispatchPlanId()).isEqualTo(10L);
    assertThat(plan.getDispatchPlanType()).isEqualTo(BusinessDispatchType.CLUSTER_BALANCE);
    assertOrderAndIds(plan, 2);

    // p1 按 round-robin 目标布局先补充新成员 m1，再移除多余成员 m2（先扩后缩）
    final PartitionJoinRecord join = payload(plan, 0, PartitionExecutionType.JOIN);
    assertThat(join.getPartitionMeta().getPartitionId()).isEqualTo(1);
    assertThat(join.getPartitionMeta().toMetadata().members()).containsExactly(M0, M1);
    assertThat(join.getPartitionMeta().toMetadata().getPrimary()).contains(M0);
    assertThat(join.executionMemberId()).isEqualTo("member-1");
    assertThat(join.getPartitionType()).isEqualTo(com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionType.BUSINESS);
    assertThat(join.getDispatchPlanId()).isEqualTo(10L);
    assertThat(join.getDispatchPlanExecutionId()).isEqualTo(1L);
    assertThat(executionEntry(plan, 0).getDispatchMemberId()).isEqualTo("member-1");

    final PartitionLeaveRecord leave = payload(plan, 1, PartitionExecutionType.LEAVE);
    assertThat(leave.toPartitionId()).isEqualTo(PartitionId.from(GROUP, 1));
    assertThat(leave.executionMemberId()).isEqualTo("member-2");
    assertThat(executionEntry(plan, 1).getDispatchMemberId()).isEqualTo("member-2");

    // p2 成员与目标布局一致，无差异不产生操作；最终拓扑为 round-robin 目标布局
    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(2);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-1");
    assertThat(memberIds(finalMeta.get(1))).containsExactly("member-1", "member-2");
    assertThat(finalMeta.get(0).getPrimaryMemberId()).isEqualTo("member-0");
    assertThat(finalMeta.get(1).getPrimaryMemberId()).isEqualTo("member-1");
  }

  @Test
  void changePartitionShouldInitializeAllPartitionsFromEmptyMeta() {
    // 全量初始化：oldMeta 为空，分区 ID 从 1 起按 round-robin 生成，引导不携带快照镜像（集群无既有数据）
    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(
                planRecord(BusinessDispatchType.CHANGE_PARTITION, 60L)
                    .setExpectPartitionsCount(3)
                    .setExpectReplicationFactor(2),
                Set.of(M0, M1, M2));

    assertThat(plan.getDispatchPlanType()).isEqualTo(BusinessDispatchType.CHANGE_PARTITION);
    assertThat(plan.getExpectPartitionsCount()).isEqualTo(3);
    assertOrderAndIds(plan, 6);

    // p1：主成员 m0 引导，m1 加入；引导拓扑为单节点，完整最终拓扑由 targetMeta 携带
    final PartitionBootstrapRecord bootstrap1 =
        payload(plan, 0, PartitionExecutionType.BOOTSTRAP);
    assertThat(bootstrap1.getPartitionMeta().getPartitionId()).isEqualTo(1);
    assertThat(bootstrap1.getPartitionMeta().getPartitionGroup()).isEqualTo(GROUP);
    assertThat(bootstrap1.getPartitionMeta().getPrimaryMemberId()).isEqualTo("member-0");
    assertThat(bootstrap1.executionMemberId()).isEqualTo("member-0");
    assertThat(bootstrap1.isBootstrapSnapshot()).isFalse();
    assertThat(bootstrap1.getPartitionMeta().toMetadata().members()).containsExactly(M0);
    assertThat(bootstrap1.getTargetMeta().toMetadata().members())
        .containsExactlyInAnyOrder(M0, M1);

    final PartitionJoinRecord join1 = payload(plan, 1, PartitionExecutionType.JOIN);
    assertThat(join1.getPartitionMeta().getPartitionId()).isEqualTo(1);
    assertThat(join1.executionMemberId()).isEqualTo("member-1");

    // p2：主成员 m1 引导，m2 加入
    final PartitionBootstrapRecord bootstrap2 =
        payload(plan, 2, PartitionExecutionType.BOOTSTRAP);
    assertThat(bootstrap2.getPartitionMeta().getPartitionId()).isEqualTo(2);
    assertThat(bootstrap2.executionMemberId()).isEqualTo("member-1");
    assertThat(bootstrap2.isBootstrapSnapshot()).isFalse();
    final PartitionJoinRecord join2 = payload(plan, 3, PartitionExecutionType.JOIN);
    assertThat(join2.executionMemberId()).isEqualTo("member-2");

    // p3：主成员 m2 引导，m0 加入
    final PartitionBootstrapRecord bootstrap3 =
        payload(plan, 4, PartitionExecutionType.BOOTSTRAP);
    assertThat(bootstrap3.getPartitionMeta().getPartitionId()).isEqualTo(3);
    assertThat(bootstrap3.executionMemberId()).isEqualTo("member-2");
    final PartitionJoinRecord join3 = payload(plan, 5, PartitionExecutionType.JOIN);
    assertThat(join3.getPartitionMeta().getPartitionId()).isEqualTo(3);
    assertThat(join3.executionMemberId()).isEqualTo("member-0");

    // 最终拓扑：全量初始化分区（p3 成员 [m2, m0]，主成员 m2）
    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(3);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-1");
    assertThat(memberIds(finalMeta.get(2))).containsExactly("member-2", "member-0");
    assertThat(finalMeta.get(2).getPrimaryMemberId()).isEqualTo("member-2");
  }

  @Test
  void changePartitionShouldScaleUpWithSnapshotBootstrap() {
    // 扩容：在现有最大分区 ID 上递增，新增分区从既有分区镜像引导（bootstrapSnapshot = true）
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 20L)
            .setExpectPartitionsCount(3)
            .setExpectReplicationFactor(2);
    partition(planRecord, 1, "member-0", "member-0", "member-1");

    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 4);

    // 新分区 p2（现有最大 ID 1 递增）：主成员 m0 引导（镜像），m1 加入
    final PartitionBootstrapRecord bootstrap = payload(plan, 0, PartitionExecutionType.BOOTSTRAP);
    assertThat(bootstrap.getPartitionMeta().getPartitionId()).isEqualTo(2);
    assertThat(bootstrap.getPartitionMeta().getPrimaryMemberId()).isEqualTo("member-0");
    assertThat(bootstrap.executionMemberId()).isEqualTo("member-0");
    assertThat(bootstrap.isBootstrapSnapshot()).isTrue();
    assertThat(bootstrap.getTargetMeta().toMetadata().members())
        .containsExactlyInAnyOrder(M0, M1);

    final PartitionJoinRecord join1 = payload(plan, 1, PartitionExecutionType.JOIN);
    assertThat(join1.getPartitionMeta().getPartitionId()).isEqualTo(2);
    assertThat(join1.executionMemberId()).isEqualTo("member-1");

    // 新分区 p3：主成员 m1 引导（镜像），m2 加入
    final PartitionBootstrapRecord bootstrap2 = payload(plan, 2, PartitionExecutionType.BOOTSTRAP);
    assertThat(bootstrap2.getPartitionMeta().getPartitionId()).isEqualTo(3);
    assertThat(bootstrap2.executionMemberId()).isEqualTo("member-1");
    assertThat(bootstrap2.isBootstrapSnapshot()).isTrue();
    final PartitionJoinRecord join2 = payload(plan, 3, PartitionExecutionType.JOIN);
    assertThat(join2.executionMemberId()).isEqualTo("member-2");

    // 最终拓扑：原分区 + 新增分区
    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(3);
    assertThat(finalMeta.get(0).getPartitionId()).isEqualTo(1);
    assertThat(memberIds(finalMeta.get(1))).containsExactly("member-0", "member-1");
    assertThat(memberIds(finalMeta.get(2))).containsExactly("member-1", "member-2");
  }

  @Test
  void changePartitionShouldReturnEmptyPlanWhenCountsEqual() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 21L).setExpectPartitionsCount(2);
    partition(planRecord, 1, "member-0", "member-0", "member-1");
    partition(planRecord, 2, "member-1", "member-1", "member-2");

    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertThat(plan.executionPlan()).isEmpty();
    assertThat(metaOf(plan)).hasSize(2);
  }

  @Test
  void scaleDownShouldLeaveNonLeadersThenMergeThenStopLeaderThenTransferResource() {
    // 缩容序列（03 号文档 §4）：双侧收敛单副本 → 接收侧冻结（drain=false）→ 销毁侧冻结（drain=true）→
    // 合并 → STOP → 资源转移 → 计划末尾统一 RESUME + re-JOIN 恢复期望副本
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 30L).setExpectPartitionsCount(2);
    partition(planRecord, 1, "member-0", "member-0", "member-1", "member-2");
    partition(planRecord, 2, "member-1", "member-1", "member-2", "member-0");
    partition(planRecord, 3, "member-2", "member-2", "member-0", "member-1");

    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 12);

    // 阶段一：双侧非 Leader 离开——被缩分区 p3 [m0,m1]、接收分区 p1 [m1,m2]（按 ID 升序）；
    // p2 未命中合并映射，全程不动
    assertLeave(plan, 0, 3, "member-0");
    assertLeave(plan, 1, 3, "member-1");
    assertLeave(plan, 2, 1, "member-1");
    assertLeave(plan, 3, 1, "member-2");

    // 阶段二：接收分区 p1 冻结（存活侧仅引擎静止）→ 被缩分区 p3 冻结（销毁侧两段排水）→ 数据合并至 p1
    assertFreeze(plan, 4, 1, "member-0", false);
    assertFreeze(plan, 5, 3, "member-2", true);
    assertDataTransfer(plan, 6, 3, 1, "member-2");

    // 阶段三：p3 Leader 停止分区并销毁（最后一个成员不走 leave 协议，排水已完成删除无损）
    assertStop(plan, 7, 3, "member-2");

    // 阶段四：资源标识符转移至保留分区 p1 Leader（源分区销毁后再转移）
    assertResourceTransfer(plan, 8, 1, 3, "member-0");

    // 阶段五：计划末尾统一恢复——仅接收分区 p1 RESUME + re-JOIN（保留分区原成员，ID 升序）
    assertResume(plan, 9, 1, "member-0");
    assertJoin(plan, 10, 1, "member-1");
    assertJoin(plan, 11, 1, "member-2");

    // 最终拓扑：保留分区维持完整副本，被缩分区移除
    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(2);
    assertThat(finalMeta.get(0).getPartitionId()).isEqualTo(1);
    assertThat(finalMeta.get(1).getPartitionId()).isEqualTo(2);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-1", "member-2");
    assertThat(memberIds(finalMeta.get(1))).containsExactly("member-1", "member-2", "member-0");
  }

  @Test
  void scaleDownShouldRoundRobinTargetsWhenRemovingMultiplePartitions() {
    // 多分区缩容：多来源逐对交错"冻结→合并"，接收分区只冻结一次；STOP 与资源转移按序批量；末尾统一恢复
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 31L).setExpectPartitionsCount(1);
    partition(planRecord, 1, "member-0", "member-0", "member-1", "member-2");
    partition(planRecord, 2, "member-1", "member-1", "member-2", "member-0");
    partition(planRecord, 3, "member-2", "member-2", "member-0", "member-1");

    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 18);

    // 阶段一：双侧非 Leader 离开——p2 [m0,m2]、p3 [m0,m1]、接收分区 p1 [m1,m2]
    assertLeave(plan, 0, 2, "member-0");
    assertLeave(plan, 1, 2, "member-2");
    assertLeave(plan, 2, 3, "member-0");
    assertLeave(plan, 3, 3, "member-1");
    assertLeave(plan, 4, 1, "member-1");
    assertLeave(plan, 5, 1, "member-2");

    // 阶段二：p1 冻结一次 → 逐对"销毁侧冻结→合并"（p2、p3 依次合并至 p1，接收侧不重复折腾）
    assertFreeze(plan, 6, 1, "member-0", false);
    assertFreeze(plan, 7, 2, "member-1", true);
    assertDataTransfer(plan, 8, 2, 1, "member-1");
    assertFreeze(plan, 9, 3, "member-2", true);
    assertDataTransfer(plan, 10, 3, 1, "member-2");

    // 阶段三：p2、p3 Leader 停止分区并销毁
    assertStop(plan, 11, 2, "member-1");
    assertStop(plan, 12, 3, "member-2");

    // 阶段四：资源标识符依次转移至 p1 Leader
    assertResourceTransfer(plan, 13, 1, 2, "member-0");
    assertResourceTransfer(plan, 14, 1, 3, "member-0");

    // 阶段五：p1 统一恢复
    assertResume(plan, 15, 1, "member-0");
    assertJoin(plan, 16, 1, "member-1");
    assertJoin(plan, 17, 1, "member-2");

    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(1);
    assertThat(finalMeta.get(0).getPartitionId()).isEqualTo(1);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-1", "member-2");
  }

  @Test
  void scaleDownShouldCarryResourceIdentityIntoMergeAndTransferRecords() {
    // 分区已分配资源时，资源标识符（resourceId + 代理资源集合）填充到数据转移与标识符转移明细
    final ImmutablePartitionResourceRepository partitionResourceRepository =
        mock(ImmutablePartitionResourceRepository.class);
    final PartitionResourceRecord partitionResource = mock(PartitionResourceRecord.class);
    when(partitionResource.getResourceId()).thenReturn(7);
    when(partitionResource.getProxiedResourceIds()).thenReturn(Set.of(8, 9));
    when(partitionResourceRepository.getPartitionResource(GROUP, 3))
        .thenReturn(partitionResource);

    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 32L).setExpectPartitionsCount(1);
    partition(planRecord, 1, "member-0", "member-0", "member-1", "member-2");
    partition(planRecord, 3, "member-2", "member-2", "member-0", "member-1");

    final BusinessDispatchPlanRecord plan =
        changePartitionGenerator(
                topologyWithLeaders("member-0", "member-1", "member-2"), partitionResourceRepository)
            .createPlan(planRecord, Set.of(M0, M1, M2));

    // 双侧 LEAVE×4 → FREEZE(p1)→FREEZE(p3)→MERGE(idx6) → STOP(idx7) → TRANSFER(idx8) → RESUME+JOIN×2
    assertOrderAndIds(plan, 12);
    final PartitionLeaveResourceDataTransferRecord dataMerge =
        payload(plan, 6, PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER);
    assertThat(dataMerge.getProxiedResourceIds()).containsExactlyInAnyOrder(7, 8, 9);
    final PartitionLeaveResourceTransferRecord resourceTransfer =
        payload(plan, 8, PartitionExecutionType.LEAVE_SOURCE_TRANSFER);
    assertThat(resourceTransfer.getProxiedResourceIds()).containsExactlyInAnyOrder(7, 8, 9);
  }

  @Test
  void scaleDownShouldRejectWhenLeaderUnknown() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_PARTITION, 33L).setExpectPartitionsCount(2);
    partition(planRecord, 1, "member-0", "member-0", "member-1", "member-2");
    partition(planRecord, 2, "member-1", "member-1", "member-2", "member-0");
    partition(planRecord, 3, "member-2", "member-2", "member-0", "member-1");

    // 拓扑桩未 stub Leader（返回 null），制定缩容计划应失败
    assertThatThrownBy(
            () ->
                changePartitionGenerator(mock(ClusterTopologyService.class))
                    .createPlan(planRecord, Set.of(M0, M1, M2)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("暂无 Leader");
  }

  @Test
  void replicationShouldJoinMembersFromPoolWhenScalingUp() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_REPLICATION, 40L)
            .setOldReplicationFactor(2)
            .setExpectReplicationFactor(3);
    partition(planRecord, 1, "member-0", "member-0", "member-1");
    partition(planRecord, 2, "member-1", "member-1", "member-2");

    final BusinessDispatchPlanRecord plan =
        changeReplicationGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 2);

    // 各分区按成员 ID 升序补足：p1 补 m2，p2 补 m0；原有成员重排为 3、2，新成员为 1
    final PartitionJoinRecord join1 = payload(plan, 0, PartitionExecutionType.JOIN);
    assertThat(join1.getPartitionMeta().getPartitionId()).isEqualTo(1);
    assertThat(join1.executionMemberId()).isEqualTo("member-2");

    final PartitionJoinRecord join2 = payload(plan, 1, PartitionExecutionType.JOIN);
    assertThat(join2.getPartitionMeta().getPartitionId()).isEqualTo(2);
    assertThat(join2.executionMemberId()).isEqualTo("member-0");

    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-1", "member-2");
    assertThat(memberIds(finalMeta.get(1))).containsExactly("member-1", "member-2", "member-0");
    assertThat(priorityOf(finalMeta.get(0), "member-0")).isEqualTo(3);
    assertThat(priorityOf(finalMeta.get(0), "member-1")).isEqualTo(2);
    assertThat(priorityOf(finalMeta.get(0), "member-2")).isEqualTo(1);
    assertThat(priorityOf(finalMeta.get(1), "member-1")).isEqualTo(3);
    assertThat(priorityOf(finalMeta.get(1), "member-2")).isEqualTo(2);
    assertThat(priorityOf(finalMeta.get(1), "member-0")).isEqualTo(1);
    assertThat(finalMeta)
        .allSatisfy(partition -> assertThat(partition.getTargetPriority()).isEqualTo(3));
  }

  /**
   * 1→3 扩容：原有成员升到 3，两个新成员依次拿 2、1；奇数分区反转新成员顺序，使次优先级错开落到不同新成员上。
   * 加入顺序仍按成员 ID 升序，不随优先级变化。
   */
  @Test
  void replicationShouldAlternateNewMemberOrderWhenScalingFromOneToThree() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_REPLICATION, 41L)
            .setOldReplicationFactor(1)
            .setExpectReplicationFactor(3);
    partition(planRecord, 1, "member-0", "member-0");
    partition(planRecord, 2, "member-1", "member-1");

    final BusinessDispatchPlanRecord plan =
        changeReplicationGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 4);
    assertJoin(plan, 0, 1, "member-1");
    assertJoin(plan, 1, 1, "member-2");
    assertJoin(plan, 2, 2, "member-0");
    assertJoin(plan, 3, 2, "member-2");

    // JOIN 负载携带重排后的拓扑：新成员据此拿到自己的优先级与目标优先级
    final PartitionJoinRecord join = payload(plan, 1, PartitionExecutionType.JOIN);
    assertThat(priorityOf(join.getPartitionMeta(), "member-2")).isEqualTo(2);
    assertThat(join.getPartitionMeta().getTargetPriority()).isEqualTo(3);

    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    // 奇数分区 1：新成员顺序反转，m2 拿 2、m1 拿 1
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0", "member-2", "member-1");
    assertThat(priorityOf(finalMeta.get(0), "member-0")).isEqualTo(3);
    assertThat(priorityOf(finalMeta.get(0), "member-2")).isEqualTo(2);
    assertThat(priorityOf(finalMeta.get(0), "member-1")).isEqualTo(1);
    // 偶数分区 2：新成员 m0、m2 依次拿 2、1
    assertThat(memberIds(finalMeta.get(1))).containsExactly("member-1", "member-0", "member-2");
    assertThat(priorityOf(finalMeta.get(1), "member-1")).isEqualTo(3);
    assertThat(priorityOf(finalMeta.get(1), "member-0")).isEqualTo(2);
    assertThat(priorityOf(finalMeta.get(1), "member-2")).isEqualTo(1);

    assertThat(finalMeta)
        .allSatisfy(partition -> assertThat(partition.getTargetPriority()).isEqualTo(3));
    assertThat(finalMeta.get(0).getPrimaryMemberId()).isEqualTo("member-0");
    assertThat(finalMeta.get(1).getPrimaryMemberId()).isEqualTo("member-1");
  }

  /** 原有成员优先级相同（旧规则扩容留下的布局）时按成员 ID 升序排名 */
  @Test
  void replicationShouldBreakEqualPrioritiesByMemberId() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_REPLICATION, 42L)
            .setOldReplicationFactor(2)
            .setExpectReplicationFactor(3);
    // 记录里 m2 排在 m1 前面，两者优先级同为 1
    final PartitionInfoMetaRecord partition = planRecord.oldMeta().add();
    partition
        .setPartitionGroup(GROUP)
        .setPartitionId(2)
        .setTargetPriority(1)
        .setPrimaryMemberId("member-1");
    partition.members().add().setMemberId("member-2").setPriority(1);
    partition.members().add().setMemberId("member-1").setPriority(1);

    final BusinessDispatchPlanRecord plan =
        changeReplicationGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 1);
    assertJoin(plan, 0, 2, "member-0");

    final PartitionInfoMetaRecord finalMeta = metaOf(plan).getFirst();
    assertThat(memberIds(finalMeta)).containsExactly("member-1", "member-2", "member-0");
    assertThat(priorityOf(finalMeta, "member-1")).isEqualTo(3);
    assertThat(priorityOf(finalMeta, "member-2")).isEqualTo(2);
    assertThat(priorityOf(finalMeta, "member-0")).isEqualTo(1);
    assertThat(finalMeta.getTargetPriority()).isEqualTo(3);
    assertThat(finalMeta.getPrimaryMemberId()).isEqualTo("member-1");
  }

  @Test
  void replicationShouldLeaveNonLeadersOnlyWhenScalingDown() {
    final BusinessDispatchPlanRecord planRecord =
        planRecord(BusinessDispatchType.CHANGE_REPLICATION, 50L)
            .setOldReplicationFactor(3)
            .setExpectReplicationFactor(1);
    partition(planRecord, 1, "member-0", "member-0", "member-1", "member-2");

    final BusinessDispatchPlanRecord plan =
        changeReplicationGenerator(topologyWithLeaders("member-0", "member-1", "member-2"))
            .createPlan(planRecord, Set.of(M0, M1, M2));

    assertOrderAndIds(plan, 2);

    // 目标副本数 1：Leader m0 保留，按 ID 升序移除非 Leader m1、m2
    final PartitionLeaveRecord leave1 = payload(plan, 0, PartitionExecutionType.LEAVE);
    assertThat(leave1.toPartitionId()).isEqualTo(PartitionId.from(GROUP, 1));
    assertThat(leave1.executionMemberId()).isEqualTo("member-1");
    assertThat(executionEntry(plan, 0).getDispatchMemberId()).isEqualTo("member-1");

    final PartitionLeaveRecord leave2 = payload(plan, 1, PartitionExecutionType.LEAVE);
    assertThat(leave2.executionMemberId()).isEqualTo("member-2");
    assertThat(executionEntry(plan, 1).getDispatchMemberId()).isEqualTo("member-2");

    // 最终拓扑：仅剩 Leader 单副本
    final List<PartitionInfoMetaRecord> finalMeta = metaOf(plan);
    assertThat(finalMeta).hasSize(1);
    assertThat(memberIds(finalMeta.get(0))).containsExactly("member-0");
    assertThat(finalMeta.get(0).getPrimaryMemberId()).isEqualTo("member-0");
  }

  /** 计划记录桩：仅携带 createPlan 消费的调度类型与计划 ID，变更参数由各用例按需链式设置 */
  private static BusinessDispatchPlanRecord planRecord(
      final BusinessDispatchType dispatchType, final long dispatchPlanId) {
    return new BusinessDispatchPlanRecord()
        .setDispatchPlanType(dispatchType)
        .setDispatchPlanId(dispatchPlanId);
  }

  /** 向计划记录的 oldMeta 追加一个分区拓扑记录，成员优先级按入参顺序递减 */
  private static PartitionInfoMetaRecord partition(
      final BusinessDispatchPlanRecord plan,
      final int id,
      final String primary,
      final String... members) {
    final PartitionInfoMetaRecord partition = plan.oldMeta().add();
    partition.setPartitionGroup(GROUP).setPartitionId(id).setTargetPriority(members.length);
    partition.setPrimaryMemberId(primary);
    for (int i = 0; i < members.length; i++) {
      partition.members().add().setMemberId(members[i]).setPriority(members.length - i);
    }
    return partition;
  }

  /** 成员 ID 升序排列（拓扑桩的 Leader 约定依赖该顺序） */
  private static List<MemberId> sortedMembers(final String... memberIds) {
    return Arrays.stream(memberIds)
        .map(MemberId::from)
        .sorted(Comparator.comparing(MemberId::id))
        .toList();
  }

  /** 拓扑桩：分区 Leader 固定为 sortedMembers[(分区 ID - 1) % size] */
  private static ClusterTopologyService topologyWithLeaders(final String... memberIds) {
    final List<MemberId> sorted = sortedMembers(memberIds);
    final ClusterTopologyService topologyService = mock(ClusterTopologyService.class);
    when(topologyService.getPartitionLeader(any(PartitionId.class)))
        .thenAnswer(
            invocation -> {
              final PartitionId partitionId = invocation.getArgument(0);
              return sorted.get((partitionId.id() - 1) % sorted.size());
            });
    return topologyService;
  }

  private static ClusterBalanceDispatchPlanGenerator balanceGenerator(
      final ClusterTopologyService topologyService) {
    final long[] executionIdSeq = {0};
    return new ClusterBalanceDispatchPlanGenerator(
        () -> ++executionIdSeq[0],
        topologyService,
        mock(ImmutablePartitionResourceRepository.class));
  }

  private static ChangePartitionDispatchPlanGenerator changePartitionGenerator(
      final ClusterTopologyService topologyService) {
    return changePartitionGenerator(
        topologyService, mock(ImmutablePartitionResourceRepository.class));
  }

  private static ChangePartitionDispatchPlanGenerator changePartitionGenerator(
      final ClusterTopologyService topologyService,
      final ImmutablePartitionResourceRepository partitionResourceRepository) {
    final long[] executionIdSeq = {0};
    return new ChangePartitionDispatchPlanGenerator(
        () -> ++executionIdSeq[0], topologyService, partitionResourceRepository);
  }

  private static ChangeReplicationDispatchPlanGenerator changeReplicationGenerator(
      final ClusterTopologyService topologyService) {
    final long[] executionIdSeq = {0};
    return new ChangeReplicationDispatchPlanGenerator(
        () -> ++executionIdSeq[0],
        topologyService,
        mock(ImmutablePartitionResourceRepository.class));
  }

  private static void assertLeave(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int partitionId,
      final String executionMemberId) {
    final PartitionLeaveRecord leave = payload(plan, order, PartitionExecutionType.LEAVE);
    assertThat(leave.toPartitionId()).isEqualTo(PartitionId.from(GROUP, partitionId));
    assertThat(leave.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  private static void assertStop(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int partitionId,
      final String executionMemberId) {
    final PartitionStopRecord stop = payload(plan, order, PartitionExecutionType.STOP);
    assertThat(stop.toPartitionId()).isEqualTo(PartitionId.from(GROUP, partitionId));
    assertThat(stop.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  /** 断言冻结明细：目标分区、执行成员与 drain 类别（true=销毁侧两段排水，false=存活侧仅引擎静止） */
  private static void assertFreeze(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int partitionId,
      final String executionMemberId,
      final boolean drain) {
    final PartitionFreezeRecord freeze = payload(plan, order, PartitionExecutionType.FREEZE);
    assertThat(freeze.toPartitionId()).isEqualTo(PartitionId.from(GROUP, partitionId));
    assertThat(freeze.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(freeze.isDrain()).isEqualTo(drain);
    assertThat(freeze.getExecutionType()).isEqualTo(PartitionExecutionType.FREEZE);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  /** 断言恢复明细：目标分区与执行成员（数据手术收尾，计划末尾统一下发） */
  private static void assertResume(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int partitionId,
      final String executionMemberId) {
    final PartitionResumeRecord resume = payload(plan, order, PartitionExecutionType.RESUME);
    assertThat(resume.toPartitionId()).isEqualTo(PartitionId.from(GROUP, partitionId));
    assertThat(resume.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(resume.getExecutionType()).isEqualTo(PartitionExecutionType.RESUME);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  /** 断言重加入明细：恢复期望副本（JOIN 负载携带分区完整拓扑，分区号取自 meta） */
  private static void assertJoin(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int partitionId,
      final String executionMemberId) {
    final PartitionJoinRecord join = payload(plan, order, PartitionExecutionType.JOIN);
    assertThat(join.getPartitionMeta().getPartitionId()).isEqualTo(partitionId);
    assertThat(join.getPartitionMeta().getPartitionGroup()).isEqualTo(GROUP);
    assertThat(join.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  private static void assertDataTransfer(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int sourcePartitionId,
      final int targetPartitionId,
      final String executionMemberId) {
    final PartitionLeaveResourceDataTransferRecord dataTransfer =
        payload(plan, order, PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER);
    assertThat(dataTransfer.getPartitionId()).isEqualTo(sourcePartitionId);
    assertThat(dataTransfer.getTargetPartitionGroup()).isEqualTo(GROUP);
    assertThat(dataTransfer.getTargetPartitionId()).isEqualTo(targetPartitionId);
    assertThat(dataTransfer.executionMemberId()).isEqualTo(executionMemberId);
  }

  private static void assertResourceTransfer(
      final BusinessDispatchPlanRecord plan,
      final int order,
      final int targetPartitionId,
      final int sourcePartitionId,
      final String executionMemberId) {
    final PartitionLeaveResourceTransferRecord resourceTransfer =
        payload(plan, order, PartitionExecutionType.LEAVE_SOURCE_TRANSFER);
    assertThat(resourceTransfer.getPartitionId()).isEqualTo(targetPartitionId);
    assertThat(resourceTransfer.getSourcePartitionId()).isEqualTo(sourcePartitionId);
    assertThat(resourceTransfer.executionMemberId()).isEqualTo(executionMemberId);
    assertThat(executionEntry(plan, order).getDispatchMemberId()).isEqualTo(executionMemberId);
  }

  private static List<PartitionInfoMetaRecord> metaOf(final BusinessDispatchPlanRecord plan) {
    final List<PartitionInfoMetaRecord> meta = new ArrayList<>();
    plan.meta().forEach(meta::add);
    return meta;
  }

  private static List<String> memberIds(final PartitionInfoMetaRecord partition) {
    final List<String> ids = new ArrayList<>();
    partition.members().forEach(member -> ids.add(member.getMemberId()));
    return ids;
  }

  private static int priorityOf(final PartitionInfoMetaRecord partition, final String memberId) {
    return partition.members().stream()
        .filter(member -> member.getMemberId().equals(memberId))
        .findFirst()
        .orElseThrow()
        .getPriority();
  }

  private static BusinessDispatchPlanExecutionRecord executionEntry(
      final BusinessDispatchPlanRecord plan, final int order) {
    for (final BusinessDispatchPlanExecutionRecord record : plan.executionPlan()) {
      if (record.getExecutionOrder() == order) {
        return record;
      }
    }
    throw new AssertionError("缺少执行明细: " + order);
  }

  @SuppressWarnings("unchecked")
  private static <T extends UnifiedRecordValue> T payload(
      final BusinessDispatchPlanRecord plan, final int order, final PartitionExecutionType type) {
    return (T)
        ExecutionRecordSerialize.decode(executionEntry(plan, order).getPlanData(), type);
  }

  /** 断言执行明细顺序连续、执行 ID 唯一（标识符转移明细预构造后置下发，ID 与顺序不一一对应） */
  private static void assertOrderAndIds(
      final BusinessDispatchPlanRecord plan, final int expectedSize) {
    assertThat(plan.executionPlan()).hasSize(expectedSize);
    final Set<Long> executionIds = new HashSet<>();
    for (int order = 0; order < expectedSize; order++) {
      final BusinessDispatchPlanExecutionRecord entry = executionEntry(plan, order);
      assertThat(entry.getExecutionOrder()).isEqualTo(order);
      executionIds.add(entry.getDispatchPlanExecutionId());
    }
    assertThat(executionIds).hasSize(expectedSize);
  }
}
