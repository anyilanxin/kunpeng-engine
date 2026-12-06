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
package com.anyilanxin.kunpeng.broker.leaderbalance;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Leader 分布最小转移计划（纯函数、确定性输出）。
 *
 * <p>触发门：视图内每个分区都有在线 leader——视图内分区无 leader（或 leader 成员已离线）即视为选举未完成，
 * 返回空计划等待下一轮；视图外分区（无任何在线成员自报）即"分区所有节点下线"，天然排除不阻塞触发。
 *
 * <p>最小变更：只移动超载节点超出 {@code ⌈L/N⌉ + tolerance} 的盈余分区，接收方限于分区现有在线成员中 leader 最少者（平局取成员 id
 * 字典序），计划内逐次记账防止把接收方推过理想值。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public final class LeaderDistributionPlanner {

  private LeaderDistributionPlanner() {}

  /**
   * 分布快照：全部取自拓扑视图与成员在线名单（在线成员自报的分区条目），视图外分区不出现在 {@code members} 中。
   *
   * @param leaders 分区 → 现任 leader（视图内分区；无 leader 的分区值为 {@code null}）
   * @param members 分区 → 在线成员（视图上报者，含 leader 本人）
   * @param onlineBrokers 在线 broker 成员集合
   * @param frozen 数据手术冻结中的分区（进出两侧都排除）
   */
  public record Snapshot(
      Map<PartitionId, MemberId> leaders,
      Map<PartitionId, List<MemberId>> members,
      Set<MemberId> onlineBrokers,
      Set<PartitionId> frozen) {}

  /** 单次转移：分区、现任 leader 节点、目标节点（分区现有成员） */
  public record PlannedTransfer(int partitionId, MemberId from, MemberId to) {}

  /**
   * 计算本轮转移计划；空列表 = 无需或无法均衡（未触发/选举未完成/无可用接收方）。
   *
   * @param tolerance 触发容忍差：节点 leader 数超出 {@code ⌈L/N⌉ + tolerance} 才触发
   */
  public static List<PlannedTransfer> plan(final Snapshot snapshot, final int tolerance) {
    // 触发门：视图内任一分区缺在线 leader → 等待选举（分区全下线的不在 members 里，不阻塞）
    for (final var entry : snapshot.members().entrySet()) {
      final var leader = snapshot.leaders().get(entry.getKey());
      if (leader == null || !snapshot.onlineBrokers().contains(leader)) {
        return List.of();
      }
    }
    final var leaders = snapshot.leaders();
    final int totalLeaders = leaders.size();
    final int onlineCount = snapshot.onlineBrokers().size();
    if (totalLeaders == 0 || onlineCount == 0) {
      return List.of();
    }

    // 逐节点 leader 记账（TreeMap：节点序确定，输出确定性）
    final var counts = new TreeMap<MemberId, Integer>();
    for (final var node : snapshot.onlineBrokers()) {
      counts.put(node, 0);
    }
    for (final var leader : leaders.values()) {
      counts.merge(leader, 1, Integer::sum);
    }

    final var ideal = (totalLeaders + onlineCount - 1) / onlineCount;
    final var cap = ideal + tolerance;

    // 超载节点按（leader 数降序，成员 id 升序）处理；只挪各自盈余
    final var overfull =
        counts.entrySet().stream()
            .filter(entry -> entry.getValue() > cap)
            .sorted(
                Map.Entry.<MemberId, Integer>comparingByValue(Comparator.reverseOrder())
                    .thenComparing(Map.Entry.comparingByKey()))
            .map(Map.Entry::getKey)
            .toList();
    if (overfull.isEmpty()) {
      return List.of();
    }

    final var plan = new ArrayList<PlannedTransfer>();
    for (final var node : overfull) {
      var surplus = counts.get(node) - cap;
      // 候选分区按分区 id 升序（确定性）；冻结分区进出两侧都排除
      final var candidates =
          leaders.entrySet().stream()
              .filter(entry -> node.equals(entry.getValue()))
              .filter(entry -> !snapshot.frozen().contains(entry.getKey()))
              .sorted(
                  Map.Entry.comparingByKey(Comparator.comparingInt(partition -> partition.id())))
              .toList();
      for (final var candidate : candidates) {
        if (surplus <= 0) {
          break;
        }
        final var partition = candidate.getKey();
        final var target = pickReceiver(snapshot, counts, ideal, partition, node);
        if (target == null) {
          continue;
        }
        plan.add(new PlannedTransfer(partition.id(), node, target));
        counts.merge(node, -1, Integer::sum);
        counts.merge(target, 1, Integer::sum);
        surplus--;
      }
    }
    return List.copyOf(plan);
  }

  /** 接收方选择：分区现有在线成员中排除现任 leader，且当前 leader 数严格小于理想值（接收后不超过理想值）； 取 leader 数最少者，平局取成员 id 字典序小者。 */
  private static MemberId pickReceiver(
      final Snapshot snapshot,
      final Map<MemberId, Integer> counts,
      final int ideal,
      final PartitionId partition,
      final MemberId currentLeader) {
    MemberId target = null;
    int targetCount = Integer.MAX_VALUE;
    final var members = snapshot.members().getOrDefault(partition, List.of());
    for (final var member : members) {
      if (member.equals(currentLeader) || !snapshot.onlineBrokers().contains(member)) {
        continue;
      }
      final var count = counts.getOrDefault(member, 0);
      if (count >= ideal) {
        continue;
      }
      if (target == null
          || count < targetCount
          || (count == targetCount && member.id().compareTo(target.id()) < 0)) {
        target = member;
        targetCount = count;
      }
    }
    return target;
  }
}
