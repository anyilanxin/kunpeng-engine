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
package com.anyilanxin.orcheng.engine.query.business.definition;

/**
 * 流程定义详情查询请求（详情含 BPMN XML 供图渲染）。
 *
 * @param partitionId 目标分区，固定传部署分区（1），非法值直接抛异常
 * @param processDefinitionId 流程定义 id
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessDefinitionDetailQueryVo(int partitionId, long processDefinitionId) {}
