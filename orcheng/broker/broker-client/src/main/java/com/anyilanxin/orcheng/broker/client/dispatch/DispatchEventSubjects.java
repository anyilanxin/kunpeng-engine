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
package com.anyilanxin.orcheng.broker.client.dispatch;

/**
 * 调度事件广播的消息主题：管理分区调度引擎在计划状态迁移与单步执行变化时 fire-and-forget 广播轻量 JSON （planId/state/order/ts），网关侧（webapp
 * 控制台）订阅后经 SSE 推给前端触发准实时刷新；丢消息由前端慢轮询兜底。
 *
 * @author zxuanhong
 * @since 2026.12
 */
public final class DispatchEventSubjects {
  /** B→全集群（广播）：调度计划/执行状态变化通知（fire-and-forget，载荷为轻量 JSON 字符串） */
  public static final String EVENT = "dispatch-event";

  private DispatchEventSubjects() {}
}
