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
package com.anyilanxin.orcheng.configuration.broker;

import java.time.Duration;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * 业务分区 Leader 动态自平衡配置（均衡器运行在管理分区 leader 上，父节点 {@code orcheng.broker.manage.leader-balance}）。
 *
 * <p>平衡语义：成员集合零变更——只把扎堆节点的 leader 角色（盈余部分）经既有协调式转移（冻结写入→追平→ TimeoutNow）转移到分区现有成员中的低载节点，不触碰副本分布、优先级与
 * source 归属（那属于 {@code CLUSTER_BALANCE} 调度类型）。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
public class LeaderBalanceCfg {

  /** 动态自平衡总开关，默认关闭 */
  private boolean enabled = DEFAULT_ENABLED;

  /** 巡检周期：触发门（全分区选出 leader）+ 偏斜判定按该周期重复 */
  private Duration interval = DEFAULT_INTERVAL;

  /**
   * 超载侧触发容忍差：任一节点 leader 数超过 {@code ⌈总数/在线节点数⌉ + tolerance} 才触发（防抖动）；触发后 也只挪回容忍带内，不做完美均摊。饥饿侧（leader
   * 数低于 {@code ⌊总数/在线节点数⌋}）不受此约束，永远补齐。
   */
  private int tolerance = DEFAULT_TOLERANCE;

  public static final boolean DEFAULT_ENABLED = false;
  public static final Duration DEFAULT_INTERVAL = Duration.ofSeconds(30);
  public static final int DEFAULT_TOLERANCE = 1;

  /** 校验归一化（由 {@link ManageRaftCfg#init} 调用） */
  void init() {
    if (interval == null || interval.isZero() || interval.isNegative()) {
      throw new IllegalArgumentException(
          "orcheng.broker.manage.leader-balance.interval must be a positive duration");
    }
    if (tolerance < 0) {
      throw new IllegalArgumentException(
          "orcheng.broker.manage.leader-balance.tolerance must not be negative");
    }
  }
}
