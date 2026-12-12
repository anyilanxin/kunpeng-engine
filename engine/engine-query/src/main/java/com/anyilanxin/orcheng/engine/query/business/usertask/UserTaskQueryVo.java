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

/**
 * 用户任务分页查询请求（跨进程 JSON 契约，字段名即契约）。只查活跃用户任务（任务终态即删活跃行，历史任务经实例详情归档可查）。
 *
 * @param partitionId 目标分区，必须显式指定（&gt;0），缺省或非法值直接抛异常
 * @param afterTaskId cursor：上一页最后一条任务 id，0 表示首页
 * @param limit 页大小，0 取默认 50，上限 200，超上限直接抛异常
 * @param state 可选状态等值过滤（枚举名字符串，如 ACTIVE/CREATING；null 或空串为不过滤）
 * @param assignee 可选等值过滤（办理人）
 * @param definitionKey 可选等值过滤（流程定义 key）
 * @param tenantId 可选等值过滤
 * @author zxuanhong
 * @since 2026.9.0
 */
public record UserTaskQueryVo(
    int partitionId,
    long afterTaskId,
    int limit,
    String state,
    String assignee,
    String definitionKey,
    String tenantId) {}
