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

/**
 * Leader 动态自平衡集群消息 subject（全局唯一，新增前已 grep 确认无冲突）。
 *
 * <p>请求-应答走集群面 {@code ClusterCommunicationService.send}/{@code replyToAsync}；接收端注册在 {@code
 * ClusterBusinessService}（业务分区宿主），发送端是管理分区 leader 上的 {@code LeaderBalanceService}。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public final class LeaderBalanceSubjects {

  /**
   * 协调式 leader 转移请求：载荷 {@link LeaderBalanceTransferRequest}，应答 {@link
   * LeaderBalanceTransferResponse}
   */
  public static final String LEADER_BALANCE_TRANSFER = "leader-balance-transfer";

  private LeaderBalanceSubjects() {}
}
