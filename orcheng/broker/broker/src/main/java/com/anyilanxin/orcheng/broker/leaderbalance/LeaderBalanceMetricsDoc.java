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

import com.anyilanxin.orcheng.utils.micrometer.CustomMeterDocumentation;
import io.micrometer.core.instrument.Meter.Type;

/**
 * 业务分区 Leader 动态自平衡（均衡器）指标定义。转移级过程指标（暂停时长/单次转移耗时）见集群模块 {@code
 * RebalanceMetricsDoc}，此处只收均衡器自身的巡检与决策结果。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public enum LeaderBalanceMetricsDoc implements CustomMeterDocumentation {
  /** 巡检轮次（按结果打标签：planned=产出并执行转移计划；suppressed=有计划但全被失败退避拦下；idle=未触发/等待选举） */
  ROUNDS_TOTAL(
      "zeebe_cluster_leader_balance_rounds_total",
      "Leader balance check rounds, by outcome (planned/suppressed/idle)",
      Type.COUNTER),
  /** 单次 leader 转移结果（succeeded=目标当选；rejected=准入拒绝或他人当选；failed=通信失败） */
  TRANSFERS_TOTAL(
      "zeebe_cluster_leader_balance_transfers_total",
      "Leader balance coordinated transfers, by result (succeeded/rejected/failed)",
      Type.COUNTER);

  private final String name;
  private final String description;
  private final Type type;

  LeaderBalanceMetricsDoc(final String name, final String description, final Type type) {
    this.name = name;
    this.description = description;
    this.type = type;
  }

  @Override
  public String getName() {
    return name;
  }

  @Override
  public String getDescription() {
    return description;
  }

  @Override
  public Type getType() {
    return type;
  }
}
