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
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.anyilanxin.kunpeng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.cluster.messaging.ClusterCommunicationService;
import com.anyilanxin.kunpeng.cluster.config.topology.PartitionMemberInfo;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.PartitionLeaderInfo;
import com.anyilanxin.kunpeng.configuration.broker.LeaderBalanceCfg;
import com.anyilanxin.kunpeng.actor.runtime.ActorScheduler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 均衡器服务流程测试（真实 ActorScheduler 驱动）：巡检产出转移计划、串行执行、拒绝后本轮继续下一项、失败退避（同一
 * (分区,目标) 指数跳过若干轮而非每轮一撞）、
 * 成功收敛后不再触发、关闭后停止巡检。视图经 mock 拓扑返回，转移"成功"由 fake 请求器回写到视图模拟真实
 * leader 切换。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
class LeaderBalanceServiceTest {

  private static final MemberId NODE_1 = MemberId.from("node01");
  private static final MemberId NODE_2 = MemberId.from("node02");
  private static final MemberId NODE_3 = MemberId.from("node03");

  private static final Duration TEST_INTERVAL = Duration.ofMillis(20);

  private ActorScheduler scheduler;

  private ClusterCommunicationService communicationService;
  private ClusterTopologyService topologyService;
  private ClusterMembershipService membershipService;

  /** 分区 → 现任 leader 的动态视图（fake 请求器"成功"时回写，模拟真实转移生效） */
  private final AtomicReference<Map<PartitionId, MemberId>> leadersView = new AtomicReference<>();

  /** 已发出的转移请求（leader 视角的目标成员 + 请求体） */
  private final ConcurrentLinkedQueue<LeaderBalanceTransferRequest> sentRequests =
      new ConcurrentLinkedQueue<>();

  @BeforeEach
  void setUp() {
    scheduler = ActorScheduler.newActorScheduler().setSchedulerName("leader-balance-test").build();
    scheduler.start();
    communicationService = mock(ClusterCommunicationService.class);
    topologyService = mock(ClusterTopologyService.class);
    membershipService = mock(ClusterMembershipService.class);
  }

  @AfterEach
  void tearDown() {
    if (scheduler != null) {
      scheduler.close();
    }
  }

  @Test
  void convergesByTransferringOnlySurplusLeaders() {
    // 5 分区 3 在线节点，NODE_1 全揽：ideal=2、cap=3 → 只转出 2 个盈余，目标均为分区现有成员
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 5; id++) {
      leaders.put(partition(id), NODE_1);
    }
    final var service = startService(leaders, succeedAndApply());

    await("收敛到容忍带内", () -> leaderCount(leadersView.get(), NODE_1) <= 3);
    // 每个请求的目标都是该分区现有成员（成员零变更）
    assertThat(sentRequests)
        .allSatisfy(request -> assertThat(request.targetMember()).isIn("node01", "node02", "node03"));
    // 每个在线节点最终 leader 数都在容忍带内
    final var settled = leadersView.get();
    for (final var node : List.of(NODE_1, NODE_2, NODE_3)) {
      assertThat(leaderCount(settled, node)).isLessThanOrEqualTo(3);
    }
    closeQuietly(service);
  }

  @Test
  void rejectedTransferSkipsToNextCandidateAndRetriesAfterBackoff() {
    // 首个请求被拒（不回写视图），同轮第二个照常执行；被拒的 (分区,目标) 指数退避若干轮后重试直至收敛
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 5; id++) {
      leaders.put(partition(id), NODE_1);
    }
    final var rejections = new AtomicInteger(1);
    final var requester =
        (LeaderBalanceService.TransferRequester)
            (currentLeader, request) -> {
              sentRequests.add(request);
              if (rejections.getAndDecrement() > 0) {
                return CompletableFuture.completedFuture(
                    new LeaderBalanceTransferResponse(false, "LAG_TOO_HIGH"));
              }
              leadersView.get().put(partition(request.partitionId()), MemberId.from(request.targetMember()));
              return CompletableFuture.completedFuture(new LeaderBalanceTransferResponse(true, ""));
            };
    final var service = startService(leaders, requester);

    await("收敛到容忍带内", () -> leaderCount(leadersView.get(), NODE_1) <= 3);
    // 首轮 2 个请求（一拒一成），退避窗口（跳过 2 轮）过后重试被拒项：总计 3 次请求完成收敛
    assertThat(sentRequests).hasSize(3);
    closeQuietly(service);
  }

  @Test
  void failedTransferIsBackedOffInsteadOfHammeringEveryRound() {
    // 持续失败的 (分区, 目标)：按 2^min(失败次数,4) 轮指数退避，不能退化成每轮一撞
    // （75 个巡检轮内对同一对的尝试次数须远小于轮数；无退避时≈每轮一次）
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 3; id++) {
      leaders.put(partition(id), NODE_1);
    }
    for (var id = 4; id <= 5; id++) {
      leaders.put(partition(id), NODE_2);
    }
    final var requester =
        (LeaderBalanceService.TransferRequester)
            (currentLeader, request) -> {
              sentRequests.add(request);
              return CompletableFuture.completedFuture(
                  new LeaderBalanceTransferResponse(false, "LAG_TOO_HIGH"));
            };
    final var service = startService(leaders, requester);

    awaitQuietly(Duration.ofMillis(1500));
    final var attempts =
        sentRequests.stream().filter(request -> request.targetMember().equals("node03")).count();
    assertThat(attempts)
        .as("退避把对同一 (分区,目标) 的尝试压缩到个位数（轮次指数间隔）")
        .isLessThanOrEqualTo(10);
    closeQuietly(service);
  }

  @Test
  void noTransfersWhileAnyPartitionHasNoLeader() {
    // 分区 5 无 leader（选举中）：触发门等待，即使其余 4 分区全部扎堆在 NODE_1
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 4; id++) {
      leaders.put(partition(id), NODE_1);
    }
    startService(leaders, succeedAndApply());

    awaitQuietly(Duration.ofMillis(200));
    assertThat(sentRequests).isEmpty();
  }

  @Test
  void closeAsyncStopsFutureTicks() {
    final var leaders = new HashMap<PartitionId, MemberId>();
    for (var id = 1; id <= 5; id++) {
      leaders.put(partition(id), NODE_1);
    }
    final var service = startService(leaders, succeedAndApply());
    closeQuietly(service);

    awaitQuietly(Duration.ofMillis(200));
    final var sizeAfterClose = sentRequests.size();
    awaitQuietly(Duration.ofMillis(200));
    assertThat(sentRequests).hasSize(sizeAfterClose);
  }

  // ===== 装配 =====

  private LeaderBalanceService.TransferRequester succeedAndApply() {
    return (currentLeader, request) -> {
      sentRequests.add(request);
      leadersView.get().put(partition(request.partitionId()), MemberId.from(request.targetMember()));
      return CompletableFuture.completedFuture(new LeaderBalanceTransferResponse(true, ""));
    };
  }

  private LeaderBalanceService startService(
      final Map<PartitionId, MemberId> initialLeaders,
      final LeaderBalanceService.TransferRequester requester) {
    leadersView.set(new HashMap<>(initialLeaders));
    final var groupView = new HashMap<PartitionId, List<PartitionMemberInfo>>();
    for (var id = 1; id <= 5; id++) {
      final var partition = partition(id);
      final var members = new ArrayList<PartitionMemberInfo>();
      for (final var node : List.of(NODE_1, NODE_2, NODE_3)) {
        final var info = new PartitionMemberInfo();
        info.setMemberId(node);
        info.setPartitionId(partition);
        members.add(info);
      }
      groupView.put(partition, members);
    }
    when(topologyService.getRaftGroup(BUSINESS_RAFT_GROUP)).thenReturn(groupView);
    when(topologyService.getPartitionLeaderInfo(org.mockito.ArgumentMatchers.<PartitionId>any()))
        .thenAnswer(
            invocation ->
                leadersView.get().containsKey(invocation.getArgument(0))
                    ? new PartitionLeaderInfo(
                        leadersView.get().get(invocation.getArgument(0)), 1L, null)
                    : null);
    when(membershipService.getMemberIds("broker"))
        .thenReturn(new HashSet<>(Set.of(NODE_1, NODE_2, NODE_3)));

    final var configuration = new LeaderBalanceCfg();
    configuration.setInterval(TEST_INTERVAL);
    final var service =
        new LeaderBalanceService(
            communicationService, topologyService, membershipService, null, configuration, requester);
    scheduler.submitActor(service).join(5, TimeUnit.SECONDS);
    return service;
  }

  private void closeQuietly(final LeaderBalanceService service) {
    try {
      service.closeAsync().join(5, TimeUnit.SECONDS);
    } catch (final Exception ignored) {
      // 关闭失败不影响断言主体
    }
  }

  private static PartitionId partition(final int id) {
    return PartitionId.from(BUSINESS_RAFT_GROUP, id);
  }

  private static int leaderCount(final Map<PartitionId, MemberId> leaders, final MemberId node) {
    return (int) leaders.values().stream().filter(node::equals).count();
  }

  private static void await(final String what, final Condition condition) {
    final var deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
    while (!condition.satisfied()) {
      if (System.nanoTime() > deadline) {
        throw new AssertionError("Timed out waiting for: " + what);
      }
      awaitQuietly(Duration.ofMillis(10));
    }
  }

  private static void awaitQuietly(final Duration duration) {
    try {
      Thread.sleep(duration.toMillis());
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @FunctionalInterface
  private interface Condition {
    boolean satisfied();
  }
}
