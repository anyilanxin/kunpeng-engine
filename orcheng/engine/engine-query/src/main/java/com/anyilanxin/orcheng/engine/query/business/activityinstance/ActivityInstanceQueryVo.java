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

/**
 * 活动实例分页查询请求（按流程定义 + 活动定义 key 滚动扫描某分区上的活动实例，只回非终态行）。
 *
 * @param partitionId 目标分区（实例按 key 分区分布，消费方拓扑轮询全分区聚合）
 * @param processDefinitionId 流程定义 id
 * @param activityDefinitionKey 活动定义 key（元素 id）
 * @param afterActivityInstanceId cursor：上一页最后一条活动实例 id，0 表示首页
 * @param limit 页大小，0 取默认 50，上限 200，超上限直接抛异常
 * @author zxuanhong
 * @since 2026.12.0
 */
public record ActivityInstanceQueryVo(
    int partitionId,
    long processDefinitionId,
    String activityDefinitionKey,
    long afterActivityInstanceId,
    int limit) {}
