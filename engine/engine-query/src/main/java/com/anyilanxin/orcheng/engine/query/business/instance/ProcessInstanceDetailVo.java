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
package com.anyilanxin.orcheng.engine.query.business.instance;

import java.util.List;

/**
 * 流程实例详情响应：基础信息 + 变量（按作用域快照）+ 流转明细（活动实例）。运行中实例读活跃列族，已完结实例读历史归档 （completed 标记来源，消费方按需呈现流程图与变量树）。
 *
 * @param id 流程实例 id
 * @param definitionKey 流程定义 key
 * @param definitionName 流程定义名称
 * @param definitionId 流程定义 id（按此现查定义列族取 XML 渲染流程图）
 * @param state 实例状态（枚举名）
 * @param completed 是否已完结（true=数据来自历史归档）
 * @param startTime 开始时间（epoch 毫秒）
 * @param endTime 结束时间（epoch 毫秒，未结束为 0）
 * @param businessKey 业务键
 * @param startUser 发起人
 * @param tenantId 租户
 * @param variables 变量快照（按作用域，全集）
 * @param activities 流转明细（活动实例）
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessInstanceDetailVo(
    long id,
    String definitionKey,
    String definitionName,
    long definitionId,
    String state,
    boolean completed,
    long startTime,
    long endTime,
    String businessKey,
    String startUser,
    String tenantId,
    List<VariableScope> variables,
    List<Activity> activities) {

  /**
   * 作用域变量快照。
   *
   * @param scopeId 作用域 id（流程级=实例 id，活动级=活动实例 id）
   * @param variables 该作用域全部变量（名到值）
   */
  public record VariableScope(long scopeId, java.util.Map<String, Object> variables) {}

  /**
   * 流转明细行（活动实例终态或当前态）。
   *
   * @param id 活动实例 id
   * @param activityDefinitionKey 活动定义 key（BPMN 图元素 id）
   * @param activityDefinitionName 活动名称
   * @param activityType 活动类型（BPMN 元素类型枚举名）
   * @param parentActivityInstanceId 父活动实例 id（顶层为 0）
   * @param state 活动状态（枚举名）
   * @param startTime 进入时间（epoch 毫秒）
   * @param endTime 离开时间（epoch 毫秒，进行中为 0）
   */
  public record Activity(
      long id,
      String activityDefinitionKey,
      String activityDefinitionName,
      String activityType,
      long parentActivityInstanceId,
      String state,
      long startTime,
      long endTime) {}
}
