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
package com.anyilanxin.kunpeng.engine.query.business.instance;

/**
 * 流程实例分页查询请求（跨进程 JSON 契约，字段名即契约）。
 *
 * @param partitionId 目标分区，必须显式指定（&gt;0），缺省或非法值直接抛异常
 * @param completed 查询范围：true=已完结（历史归档 INDEX，最新完结在前）；false=运行中（活跃列族，最新创建在前）
 * @param afterInstanceId cursor：上一页最后一条实例 id，0 表示首页
 * @param limit 页大小，0 取默认 50，上限 200，超上限直接抛异常
 * @param state 可选状态等值过滤（枚举名字符串，如 ACTIVATED/COMPLETED；null 或空串为不过滤）
 * @param definitionKey 可选等值过滤
 * @param tenantId 可选等值过滤
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessInstanceQueryVo(
    int partitionId,
    boolean completed,
    long afterInstanceId,
    int limit,
    String state,
    String definitionKey,
    String tenantId) {}
