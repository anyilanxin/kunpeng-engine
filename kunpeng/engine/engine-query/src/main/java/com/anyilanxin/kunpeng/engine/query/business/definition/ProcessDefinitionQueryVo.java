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
package com.anyilanxin.kunpeng.engine.query.business.definition;

/**
 * 流程定义分页查询请求（跨进程 JSON 契约，字段名即契约）。
 *
 * @param partitionId 目标分区（任意分区可执行——定义经分发全分区可得；分页期间由消费方 cursor 钉住同一分区）
 * @param afterDefinitionId cursor：上一页最后一条定义 id，0 表示首页
 * @param limit 页大小，0 取默认 50，上限 200，超上限直接抛异常
 * @param tenantId 可选等值过滤（null 或空串为不过滤）
 * @param definitionKey 可选等值过滤（null 或空串为不过滤）
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessDefinitionQueryVo(
    int partitionId, long afterDefinitionId, int limit, String tenantId, String definitionKey) {}
