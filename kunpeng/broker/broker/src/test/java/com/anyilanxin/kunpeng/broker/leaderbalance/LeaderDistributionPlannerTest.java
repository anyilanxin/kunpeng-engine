/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU Affero General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU Affero General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.broker.leaderbalance;

import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GROUP;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Leader 分布最小转移计划纯函数测试：触发门（选举未完成等待/全下线分区排除/leader 离线视为未选出）、偏斜判定与
 * 容忍差、最小盈余转移、接收方选择与确定性、冻结分区排除、饥饿侧触发（低于下界补齐/给出方不下探/结构性饥饿沉默/
 * 与超载侧组合）、wire 编解码往返。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
class LeaderDistributionPlannerTest {

  private static final MemberId NODE_1 = MemberId.from("node01");
  private static final MemberId NODE_2 = MemberId.from("node02");
  private static final MemberId NODE_3 = MemberId.from("node03");
  private static final MemberId NODE_4 = MemberId.from("node04");
  private static final MemberId NODE_5 = MemberId.from("node05");

  private static PartitionId partition(final int id) {
    return PartitionId.from(BUSINESS_RAFT_GROUP, id);
  }

  private static LeaderDistributionPlanner.Snapshot snapshot(
      final Map<PartitionId, MemberId> leaders,
      final Map<PartitionId, List<MemberId>> members,
      final Set<MemberId> online,
      final Set<PartitionId> frozen) {
    return new LeaderDistributionPlanner.Snapshot(
        new HashMap<>(leaders), new HashMap<>(members), Set.copyOf(online), Set.copyOf(frozen));
  }

  /** 每分区三成员的常规副本布局 */
  private static Map<PartitionId, List<MemberId>> replicaLayout(
      final int partitions, final List<MemberId> members) {
    final Map<PartitionId, List<MemberId>> result = new HashMap<>();
    for (var id = 1; id <= partitions; id++) {
      result.put(partition(id), List.copyOf(members));
    }
    return result;
  }

  @Test
  void waitsWhenAnyViewPartitionHasNoLeader() {
    // 分区 2 在视图内但无 leader（选举中）→ 等待，即使分区 1 已严重扎堆
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    final var members = new HashMap<>(replicaLayout(2, List.of(NODE_1, NODE_2, NODE_3)));
    members.put(partition(2), List.of(NODE_1, NODE_2, NODE_3));

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1))
        .isEmpty();
  }

  @Test
  void waitsWhenLeaderMemberIsOffline() {
    // 分区 1 的 leader NODE_3 已离线：视为未选出，等待重选举（不能把离线节点的 leader 计入分布）
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_3);
    final var members = replicaLayout(1, List.of(NODE_1, NODE_2, NODE_3));

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2), Set.of()), 1))
        .isEmpty();
  }

  @Test
  void excludesPartitionsWhoseMembersAreAllOffline() {
    // 分区 2 全成员下线：不在视图 members 里 → 不阻塞触发；分区 1 由 NODE_1 领导（单分区单在线节点，均匀），
    // 叠加分区 3 让 NODE_1 超载，验证均衡只动视图内分区
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(3), NODE_1);
    final var members = new HashMap<PartitionId, List<MemberId>>();
    members.put(partition(1), List.of(NODE_1, NODE_2, NODE_3));
    members.put(partition(3), List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 0);

    // L=2, N=3, ideal=1, cap=1：NODE_1 有 2 个 leader，盈余 1 → 挪一个到低载节点
    assertThat(plan).hasSize(1);
    assertThat(plan.get(0).from()).isEqualTo(NODE_1);
    assertThat(plan.get(0).to()).isEqualTo(NODE_2);
  }

  @Test
  void doesNotTriggerWithinTolerance() {
    // L=4, N=3, ideal=2, tolerance=1 → cap=3、floor=1；每节点 1~2 个既不超载也不饥饿，不触发
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(2), NODE_1);
    leaders.put(partition(3), NODE_2);
    leaders.put(partition(4), NODE_3);
    final var members = replicaLayout(4, List.of(NODE_1, NODE_2, NODE_3));

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1))
        .isEmpty();
  }

  @Test
  void movesOnlySurplusToLeastLoadedExistingMember() {
    // L=6, N=3, ideal=2, tolerance=1 → cap=3，floor=2；NODE_1 有 6：超载侧转出盈余 3（接收方 <ideal 逐次记账），
    // 饥饿侧再把 NODE_3 补到下界 → 终态 2/2/2 全均衡，共 4 次转移
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 6; id++) {
      leaders.put(partition(id), NODE_1);
    }
    final var members = replicaLayout(6, List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1);

    assertThat(plan).hasSize(4);
    final var toCounts = new HashMap<MemberId, Integer>();
    plan.forEach(transfer -> toCounts.merge(transfer.to(), 1, Integer::sum));
    assertThat(toCounts.get(NODE_2)).isEqualTo(2);
    assertThat(toCounts.get(NODE_3)).isEqualTo(2);
    assertThat(plan).allMatch(transfer -> transfer.from().equals(NODE_1));
  }

  @Test
  void skipsFrozenPartitionsOnBothSides() {
    // L=2, N=2, ideal=1, tolerance=0 → cap=1；NODE_1 超载 1：分区 1 冻结 → 候选只剩分区 2；两侧全冻结 → 无计划
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(2), NODE_1);
    final var members = replicaLayout(2, List.of(NODE_1, NODE_2));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2), Set.of(partition(1))), 0);

    assertThat(plan).hasSize(1);
    assertThat(plan.get(0).partitionId()).isEqualTo(2);
    assertThat(plan.get(0).from()).isEqualTo(NODE_1);
    assertThat(plan.get(0).to()).isEqualTo(NODE_2);

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2), Set.of(partition(1), partition(2))), 0))
        .isEmpty();
  }

  @Test
  void fillsHungryNodeBelowFloorWithoutOverfullTrigger() {
    // 实测场景复刻：L=6, N=5, tolerance=1 → cap=3、floor=1；分布 2/2/1/0/1 无任何超载节点，
    // 仅靠超载侧永远沉默——饥饿侧把 NODE_4（0 个 leader）从 NODE_2 补 1 个（NODE_4 是分区 2 现有成员）
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(2), NODE_2);
    leaders.put(partition(3), NODE_3);
    leaders.put(partition(4), NODE_5);
    leaders.put(partition(5), NODE_1);
    leaders.put(partition(6), NODE_2);
    final var members = new HashMap<PartitionId, List<MemberId>>();
    members.put(partition(1), List.of(NODE_1, NODE_2, NODE_3));
    members.put(partition(2), List.of(NODE_2, NODE_3, NODE_4));
    members.put(partition(3), List.of(NODE_3, NODE_4, NODE_5));
    members.put(partition(4), List.of(NODE_1, NODE_4, NODE_5));
    members.put(partition(5), List.of(NODE_1, NODE_2, NODE_3));
    members.put(partition(6), List.of(NODE_2, NODE_3, NODE_4));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3, NODE_4, NODE_5), Set.of()), 1);

    assertThat(plan).hasSize(1);
    assertThat(plan.get(0).partitionId()).isEqualTo(2);
    assertThat(plan.get(0).from()).isEqualTo(NODE_2);
    assertThat(plan.get(0).to()).isEqualTo(NODE_4);
  }

  @Test
  void doesNotTriggerWhenEveryNodeAtLeastFloor() {
    // L=6, N=5, tolerance=1：完美分布 2/1/1/1/1——无超载（cap=3）也无饥饿（floor=1）→ 不动
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(2), NODE_2);
    leaders.put(partition(3), NODE_3);
    leaders.put(partition(4), NODE_4);
    leaders.put(partition(5), NODE_5);
    leaders.put(partition(6), NODE_1);
    final var members = replicaLayout(6, List.of(NODE_1, NODE_2, NODE_3, NODE_4, NODE_5));

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3, NODE_4, NODE_5), Set.of()), 1))
        .isEmpty();
  }

  @Test
  void structuralHungerStaysSilentWhenNoEligibleGiver() {
    // L=7, N=3, floor=2：NODE_3 只有 1 个 leader 且其所在分区仅它自己是成员（无给出方可选）→
    // 成员零变更约束下无法补齐，饥饿侧保持沉默（结构性分布归 CLUSTER_BALANCE 域）
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 3; id++) {
      leaders.put(partition(id), NODE_1);
    }
    for (var id = 4; id <= 6; id++) {
      leaders.put(partition(id), NODE_2);
    }
    leaders.put(partition(7), NODE_3);
    final var members = new HashMap<PartitionId, List<MemberId>>();
    for (var id = 1; id <= 6; id++) {
      members.put(partition(id), List.of(NODE_1, NODE_2));
    }
    members.put(partition(7), List.of(NODE_3));

    assertThat(
            LeaderDistributionPlanner.plan(
                snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1))
        .isEmpty();
  }

  @Test
  void hungerGiverNeverDropsBelowFloor() {
    // L=6, N=3, tolerance=1 → cap=3、floor=2；分布 3/3/0：两个给出方各补 1 个（排序快照滞后于逐次记账，
    // NODE_1 补完第一个后已到下界——后续 NODE_1 的候选被实时复核跳过，换 NODE_2 的分区 4）
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 3; id++) {
      leaders.put(partition(id), NODE_1);
    }
    for (var id = 4; id <= 6; id++) {
      leaders.put(partition(id), NODE_2);
    }
    final var members = replicaLayout(6, List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1);

    assertThat(plan).hasSize(2);
    assertThat(plan.get(0).partitionId()).isEqualTo(1);
    assertThat(plan.get(0).from()).isEqualTo(NODE_1);
    assertThat(plan.get(0).to()).isEqualTo(NODE_3);
    assertThat(plan.get(1).partitionId()).isEqualTo(4);
    assertThat(plan.get(1).from()).isEqualTo(NODE_2);
    assertThat(plan.get(1).to()).isEqualTo(NODE_3);
  }

  @Test
  void hungerSkipsFrozenPartitions() {
    // 同 hungerGiverNeverDropsBelowFloor 布局但分区 1 冻结：候选顺延到分区 2
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 3; id++) {
      leaders.put(partition(id), NODE_1);
    }
    for (var id = 4; id <= 6; id++) {
      leaders.put(partition(id), NODE_2);
    }
    final var members = replicaLayout(6, List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of(partition(1))), 1);

    assertThat(plan).hasSize(2);
    assertThat(plan.get(0).partitionId()).isEqualTo(2);
    assertThat(plan.get(0).from()).isEqualTo(NODE_1);
    assertThat(plan.get(1).partitionId()).isEqualTo(4);
    assertThat(plan.get(1).from()).isEqualTo(NODE_2);
  }

  @Test
  void overfullAndHungerComposeInOneRound() {
    // L=6, N=3, tolerance=1：分布 4/1/1——超载侧先转出盈余 1（分区 1 → NODE_2），饥饿侧再把 NODE_3 补 1
    // （分区 2 → NODE_3，NODE_1 已被超载侧记账到 3 仍 >floor=2）→ 终态 2/2/2
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 4; id++) {
      leaders.put(partition(id), NODE_1);
    }
    leaders.put(partition(5), NODE_2);
    leaders.put(partition(6), NODE_3);
    final var members = replicaLayout(6, List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 1);

    assertThat(plan).hasSize(2);
    assertThat(plan.get(0).partitionId()).isEqualTo(1);
    assertThat(plan.get(0).from()).isEqualTo(NODE_1);
    assertThat(plan.get(0).to()).isEqualTo(NODE_2);
    assertThat(plan.get(1).partitionId()).isEqualTo(2);
    assertThat(plan.get(1).from()).isEqualTo(NODE_1);
    assertThat(plan.get(1).to()).isEqualTo(NODE_3);
  }

  @Test
  void receiverMustBeExistingOnlineMember() {
    // 接收方只能从分区现有成员选：分区 1 成员只有 NODE_1/NODE_2，NODE_3 虽然零负载也不可选
    final var leaders = new HashMap<PartitionId, MemberId>();
    leaders.put(partition(1), NODE_1);
    leaders.put(partition(2), NODE_1);
    final var members = new HashMap<PartitionId, List<MemberId>>();
    members.put(partition(1), List.of(NODE_1, NODE_2));
    members.put(partition(2), List.of(NODE_1, NODE_2, NODE_3));

    final var plan =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 0);

    assertThat(plan).isNotEmpty();
    assertThat(plan.get(0).partitionId()).isEqualTo(1);
    assertThat(plan.get(0).to()).isEqualTo(NODE_2);
  }

  @Test
  void deterministicOutputForSameInput() {
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 5; id++) {
      leaders.put(partition(id), id % 2 == 0 ? NODE_1 : NODE_3);
    }
    final var members = replicaLayout(5, List.of(NODE_1, NODE_2, NODE_3));

    final var first =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 0);
    final var second =
        LeaderDistributionPlanner.plan(
            snapshot(leaders, members, Set.of(NODE_1, NODE_2, NODE_3), Set.of()), 0);

    assertThat(first).isEqualTo(second);
  }

  @Test
  void transferRequestRoundTripsThroughWire() {
    final var request = new LeaderBalanceTransferRequest(42, "node07");
    final var decoded = LeaderBalanceTransferRequest.decode(request.encode());
    assertThat(decoded.partitionId()).isEqualTo(42);
    assertThat(decoded.targetMember()).isEqualTo("node07");
  }

  @Test
  void transferResponseRoundTripsThroughWire() {
    final var ok = new LeaderBalanceTransferResponse(true, "");
    final var decodedOk = LeaderBalanceTransferResponse.decode(ok.encode());
    assertThat(decodedOk.success()).isTrue();
    assertThat(decodedOk.detail()).isEmpty();

    final var rejected = new LeaderBalanceTransferResponse(false, "LAG_TOO_HIGH");
    final var decodedRejected = LeaderBalanceTransferResponse.decode(rejected.encode());
    assertThat(decodedRejected.success()).isFalse();
    assertThat(decodedRejected.detail()).isEqualTo("LAG_TOO_HIGH");
  }

  @Test
  void malformedWirePayloadsFailFast() {
    assertThatThrownBy(() -> LeaderBalanceTransferRequest.decode(new byte[3]))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> LeaderBalanceTransferRequest.decode(new byte[] {0, 0, 0, 1, 0, 0, 0, 9}))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> LeaderBalanceTransferResponse.decode(new byte[2]))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
