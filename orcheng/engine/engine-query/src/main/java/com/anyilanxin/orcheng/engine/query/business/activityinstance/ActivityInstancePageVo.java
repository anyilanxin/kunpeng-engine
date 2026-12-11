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
package com.anyilanxin.orcheng.engine.query.business.activityinstance;

import com.anyilanxin.orcheng.engine.query.PagedResult;
import java.util.List;

/**
 * 活动实例分页查询响应（单分区页；消费方轮询全分区时以分区外层循环聚合；nextCursor 为 null 表示本分区翻尽）。
 *
 * @param rows 当前页活动实例行
 * @param nextCursor cursor：下一页起点（上一页最后一条活动实例 id），本分区翻尽为 null
 * @author zxuanhong
 * @since 2026.12.0
 */
public record ActivityInstancePageVo(List<Row> rows, Long nextCursor) implements PagedResult {

  /**
   * 活动实例行（非终态）。
   *
   * @param activityInstanceId 活动实例 id
   * @param processInstanceId 流程实例 id
   * @param rootProcessInstanceId 根流程实例 id
   * @param processDefinitionKey 流程定义 key
   * @param activityDefinitionKey 活动定义 key（元素 id）
   * @param activityDefinitionName 活动名称
   * @param activityDefinitionType 活动类型（BPMN 类型名）
   * @param state 实例状态
   * @param taskId 关联任务 id（用户任务类元素，无关联为 -1）
   * @param assignee 办理人（用户任务类元素）
   * @param startTime 开始时间（毫秒时间戳）
   * @param incidentId 关联事件 id（无关联为 -1）
   */
  public record Row(
      long activityInstanceId,
      long processInstanceId,
      long rootProcessInstanceId,
      String processDefinitionKey,
      String activityDefinitionKey,
      String activityDefinitionName,
      String activityDefinitionType,
      String state,
      long taskId,
      String assignee,
      long startTime,
      long incidentId) {}
}
