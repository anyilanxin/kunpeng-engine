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
package com.anyilanxin.orcheng.engine.query.business.usertask;

import java.util.List;

/**
 * 用户任务分页查询响应。
 *
 * @param rows 当页行
 * @param nextCursor 末行任务 id，还有下一页时非空，否则 null
 * @author zxuanhong
 * @since 2026.9.0
 */
public record UserTaskPageVo(List<Row> rows, Long nextCursor) {

  /**
   * 用户任务列表行。
   *
   * @param id 任务 id（分页 cursor 载体）
   * @param processInstanceId 流程实例 id
   * @param definitionKey 流程定义 key
   * @param taskDefinitionKey 任务定义 key（BPMN 图元素 id）
   * @param taskDefinitionName 任务名称
   * @param assignee 办理人（无办理人为 null）
   * @param owner 任务属主（无属主为 null）
   * @param state 任务状态（枚举名）
   * @param priority 优先级
   * @param dueDate 截止时间（epoch 毫秒，无截止为 0）
   * @param followUpDate 跟进时间（epoch 毫秒，无跟进为 0）
   * @param startTime 创建时间（epoch 毫秒）
   * @param endTime 完成时间（epoch 毫秒，未完成为 0）
   * @param tenantId 租户
   */
  public record Row(
      long id,
      long processInstanceId,
      String definitionKey,
      String taskDefinitionKey,
      String taskDefinitionName,
      String assignee,
      String owner,
      String state,
      int priority,
      long dueDate,
      long followUpDate,
      long startTime,
      long endTime,
      String tenantId) {}
}
