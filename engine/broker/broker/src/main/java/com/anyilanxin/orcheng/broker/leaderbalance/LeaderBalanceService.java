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
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.broker.leaderbalance;

import static com.anyilanxin.orcheng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GROUP;

import com.anyilanxin.orcheng.actor.runtime.Actor;
import com.anyilanxin.orcheng.actor.runtime.ScheduledTimer;
import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.BrokerLoggers;
import com.anyilanxin.orcheng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.cluster.cluster.messaging.ClusterCommunicationService;
import com.anyilanxin.orcheng.cluster.config.topology.PartitionMemberInfo;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.configuration.ZoneType;
import com.anyilanxin.orcheng.configuration.broker.LeaderBalanceCfg;
import com.anyilanxin.orcheng.utils.micrometer.Micrometers;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.slf4j.Logger;

/**
 * 业务分区 Leader 动态自平衡均衡器：仅运行在管理分区 leader 上（由 {@code LeaderBalanceTransitionStep}
 * 创建/关闭），周期巡检拓扑视图，分布失衡（超载超容忍 {@code ⌈L/N⌉+tolerance} 或饥饿低于下界 {@code ⌊L/N⌋}） 时产出最小转移计划并逐个执行 协调式
 * leader 转移。
 *
 * <p>成员集合零变更：转移目标限于分区现有在线成员；转移本体复用既有 rebalance 机器（准入→冻结写入→追平→ TimeoutNow），接收端 handler 见 {@code
 * ClusterBusinessService}。计划不持久化：转移是秒级、可重推导的收敛 操作，管理分区 leader 切换后由新 leader 上的均衡器重新快照重规划。
 *
 * <p>执行串行：一轮计划逐个转移，单个转移被拒（追平不达标、转移中、配置变更中等准入规则）只跳过该项不重试， 留待下一轮巡检重评估；超时上界 = 请求-应答超时。
 *
 * <p>失败退避（2026-12-07 实测补）：同一 (分区, 目标) 转移连续失败按 {@code 2^min(失败次数,4)} 轮指数跳过 （默认 30s 周期 = 1~8
 * 分钟），成功即复位——防止持续失败的转移被每轮重试，演变成冻结+选举风暴。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public final class LeaderBalanceService extends Actor {
  private static final Logger LOGGER = BrokerLoggers.CLUSTER_ADMIN;

  /** 单次转移请求-应答超时：转移含准入、冻结、追平（受复制滞后阈值约束）与一次选举，远大于单次选举超时；到达 该上界按失败记账留给下一轮。 */
  private static final Duration TRANSFER_TIMEOUT = Duration.ofSeconds(15);

  private final ClusterCommunicationService communicationService;
  private final ClusterTopologyService topologyService;
  private final ClusterMembershipService membershipService;
  private final MeterRegistry meterRegistry;
  private final Duration interval;
  private final int tolerance;

  /** 转移请求发送器（集群面请求-应答）；包私有便于测试注入替身 */
  final TransferRequester requester;

  private ScheduledTimer tickTimer;
  private boolean closed;

  /** 巡检轮次计数（失败退避的跳过窗口以此计） */
  private long tickRound;

  /** 转移失败退避记账：键=（分区, 目标成员），值=连续失败次数与恢复轮次 */
  private final Map<TransferKey, TransferBackoff> transferBackoffs = new HashMap<>();

  /** 转移请求发送器：向分区现任 leader 成员发起协调式转移并等待应答 */
  @FunctionalInterface
  interface TransferRequester {
    CompletableFuture<LeaderBalanceTransferResponse> request(
        MemberId currentLeader, LeaderBalanceTransferRequest request);
  }

  /** 退避键：分区 + 目标成员（现任 leader 会随选举漂移，不计入键） */
  private record TransferKey(int partitionId, MemberId target) {}

  /** 连续失败次数与允许再次尝试的轮次 */
  private record TransferBackoff(int failures, long resumeRound) {}

  public LeaderBalanceService(
      final ClusterCommunicationService communicationService,
      final ClusterTopologyService topologyService,
      final ClusterMembershipService membershipService,
      final MeterRegistry meterRegistry,
      final LeaderBalanceCfg configuration) {
    this(
        communicationService,
        topologyService,
        membershipService,
        meterRegistry,
        configuration,
        (currentLeader, request) ->
            communicationService.send(
                LeaderBalanceSubjects.LEADER_BALANCE_TRANSFER,
                request,
                LeaderBalanceTransferRequest::encode,
                LeaderBalanceTransferResponse::decode,
                currentLeader,
                TRANSFER_TIMEOUT));
  }

  LeaderBalanceService(
      final ClusterCommunicationService communicationService,
      final ClusterTopologyService topologyService,
      final ClusterMembershipService membershipService,
      final MeterRegistry meterRegistry,
      final LeaderBalanceCfg configuration,
      final TransferRequester requester) {
    this.communicationService = communicationService;
    this.topologyService = topologyService;
    this.membershipService = membershipService;
    this.meterRegistry = meterRegistry;
    this.interval = configuration.getInterval();
    this.tolerance = configuration.getTolerance();
    this.requester = requester;
  }

  @Override
  protected void onActorStarted() {
    // 首轮延迟一个周期：启动窗口期视图未收敛，立即巡检只会空转
    armTick();
  }

  @Override
  public ActorFuture<Void> closeAsync() {
    final ActorFuture<Void> future = actor.createFuture();
    actor.run(
        () -> {
          closed = true;
          if (tickTimer != null) {
            tickTimer.cancel();
          }
          // 在途转移请求不等待（有超时上界；转移本身幂等，新管理 leader 上的均衡器会重新收敛）
          future.complete(null);
        });
    return future;
  }

  private void armTick() {
    if (closed) {
      return;
    }
    tickTimer = actor.schedule(interval, this::tick);
  }

  private void tick() {
    if (closed) {
      return;
    }
    tickRound++;
    final var planned = LeaderDistributionPlanner.plan(snapshot(), tolerance);
    if (planned.isEmpty()) {
      incrementRounds("idle");
      armTick();
      return;
    }
    final var plan = planned.stream().filter(this::backoffAllows).toList();
    if (plan.isEmpty()) {
      LOGGER.info(
          "Leader balance round planned {} transfers, all suppressed by failure backoff",
          planned.size());
      incrementRounds("suppressed");
      armTick();
      return;
    }
    LOGGER.info(
        "Leader balance round planned {} transfers (tolerance: {})", plan.size(), tolerance);
    incrementRounds("planned");
    executeNext(plan, 0);
  }

  private void executeNext(
      final List<LeaderDistributionPlanner.PlannedTransfer> plan, final int index) {
    if (closed) {
      return;
    }
    if (index >= plan.size()) {
      armTick();
      return;
    }
    final var transfer = plan.get(index);
    LOGGER.info(
        "Transferring business partition {} leadership from {} to {}",
        transfer.partitionId(),
        transfer.from().id(),
        transfer.to().id());
    requester
        .request(
            transfer.from(),
            new LeaderBalanceTransferRequest(transfer.partitionId(), transfer.to().id()))
        .whenComplete(
            (response, error) ->
                actor.run(
                    () -> {
                      if (closed) {
                        return;
                      }
                      final var key = new TransferKey(transfer.partitionId(), transfer.to());
                      if (error != null) {
                        LOGGER.warn(
                            "Leader transfer of partition {} to {} failed",
                            transfer.partitionId(),
                            transfer.to().id(),
                            error);
                        incrementTransfers("failed");
                        recordTransferFailure(key);
                      } else if (!response.success()) {
                        // 准入拒绝（追平不达标/转移中/配置变更中等）或他人当选：跳过该项并退避，后续轮次重评估
                        LOGGER.info(
                            "Leader transfer of partition {} to {} was not applied: {}",
                            transfer.partitionId(),
                            transfer.to().id(),
                            response.detail());
                        incrementTransfers("rejected");
                        recordTransferFailure(key);
                      } else {
                        incrementTransfers("succeeded");
                        transferBackoffs.remove(key);
                      }
                      executeNext(plan, index + 1);
                    }));
  }

  /** 退避是否放行：无记账或在恢复轮次及之后 */
  private boolean backoffAllows(final LeaderDistributionPlanner.PlannedTransfer transfer) {
    final var backoff =
        transferBackoffs.get(new TransferKey(transfer.partitionId(), transfer.to()));
    return backoff == null || tickRound >= backoff.resumeRound();
  }

  /** 连续失败第 n 次后跳过 2^min(n,4) 轮巡检（默认 30s 周期 = 1~8 分钟），成功即复位；防持续失败变成每轮一撞的风暴 */
  private void recordTransferFailure(final TransferKey key) {
    final var previous = transferBackoffs.get(key);
    final var failures = (previous == null ? 0 : previous.failures()) + 1;
    transferBackoffs.put(
        key, new TransferBackoff(failures, tickRound + backoffRounds(failures) + 1));
  }

  private static long backoffRounds(final int consecutiveFailures) {
    return 1L << Math.min(consecutiveFailures, 4);
  }

  /** 从拓扑视图与在线成员名单装配分布快照（视图外分区=成员全下线，不进快照） */
  private LeaderDistributionPlanner.Snapshot snapshot() {
    final var groupView = topologyService.getRaftGroup(BUSINESS_RAFT_GROUP);
    final Map<PartitionId, MemberId> leaders = new HashMap<>();
    final Map<PartitionId, List<MemberId>> members = new HashMap<>();
    final Set<PartitionId> frozen = new HashSet<>();
    for (final var entry : groupView.entrySet()) {
      final var partition = entry.getKey();
      // leader 取视图仲裁结果（多成员自称 LEADER 时保留 term 更大者），不在成员条目里自判
      final var leaderInfo = topologyService.getPartitionLeaderInfo(partition);
      leaders.put(partition, leaderInfo == null ? null : leaderInfo.memberId());
      final var partitionMembers = new ArrayList<MemberId>(entry.getValue().size());
      for (final PartitionMemberInfo info : entry.getValue()) {
        partitionMembers.add(info.getMemberId());
      }
      members.put(partition, List.copyOf(partitionMembers));
      if (topologyService.isPartitionFrozen(partition)) {
        frozen.add(partition);
      }
    }
    final Set<MemberId> onlineBrokers =
        Set.copyOf(membershipService.getMemberIds(ZoneType.BROKER.getType()));
    return new LeaderDistributionPlanner.Snapshot(leaders, members, onlineBrokers, frozen);
  }

  private void incrementRounds(final String outcome) {
    if (meterRegistry != null) {
      Micrometers.counter(LeaderBalanceMetricsDoc.ROUNDS_TOTAL, meterRegistry, "outcome", outcome)
          .increment();
    }
  }

  private void incrementTransfers(final String result) {
    if (meterRegistry != null) {
      Micrometers.counter(LeaderBalanceMetricsDoc.TRANSFERS_TOTAL, meterRegistry, "result", result)
          .increment();
    }
  }
}
