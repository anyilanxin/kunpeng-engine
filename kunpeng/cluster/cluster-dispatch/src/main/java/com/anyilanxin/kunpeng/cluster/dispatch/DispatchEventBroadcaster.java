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
package com.anyilanxin.kunpeng.cluster.dispatch;

import com.anyilanxin.kunpeng.broker.client.dispatch.DispatchEventSubjects;
import com.anyilanxin.kunpeng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.kunpeng.cluster.cluster.messaging.ClusterCommunicationService;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;

/**
 * 调度事件广播器：计划状态迁移与单步执行变化时向全集群 fire-and-forget 广播轻量 JSON，网关侧订阅后经 SSE 推给前端。
 *
 * <p>载荷字段固定为数字与枚举名，手拼无转义风险；不可靠广播（reliable=false）——丢消息由前端慢轮询兜底，下一事件自愈。
 *
 * <p>目标集合用 multicast 显式指定为全部成员（含本地成员）：{@code broadcast} 的语义是投给其他成员， 广播源成员本进程内的内嵌网关同样承载 SSE
 * 端点，单节点集群下广播源就是唯一成员——不自投会整链收不到事件。
 *
 * @author zxuanhong
 * @since 2026.12
 */
public final class DispatchEventBroadcaster {
  private final ClusterCommunicationService communicationService;
  private final ClusterMembershipService membershipService;

  public DispatchEventBroadcaster(
      final ClusterCommunicationService communicationService,
      final ClusterMembershipService membershipService) {
    this.communicationService = communicationService;
    this.membershipService = membershipService;
  }

  /** 广播一次调度状态变化：state ∈ EXECUTED / STEP / STEP_FAILED / COMPLETED / FAILED */
  public void announce(final long planId, final String state, final long order) {
    final String json =
        "{\"planId\":"
            + planId
            + ",\"state\":\""
            + state
            + "\",\"order\":"
            + order
            + ",\"ts\":"
            + System.currentTimeMillis()
            + "}";
    communicationService.multicast(
        DispatchEventSubjects.EVENT,
        json,
        value -> value.getBytes(StandardCharsets.UTF_8),
        membershipService.getMembers().stream()
            .map(member -> member.id())
            .collect(Collectors.toSet()),
        false);
  }
}
