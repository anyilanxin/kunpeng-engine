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
package com.anyilanxin.orcheng.engine.query;

/**
 * 引擎查询请求信封（跨进程 JSON 契约，字段名即契约）：查询类型 + 目标分区 + 请求语言 + 领域请求体。
 *
 * @param type 查询类型名（{@link QueryTypes} 常量，路由到对应 {@link QueryProcessor}）
 * @param partitionId 目标分区：流程定义查询固定传部署分区（1），其余查询显式指定（&gt;0），非法值报错回包
 * @param language 请求语言 tag（{@code
 *     com.anyilanxin.orcheng.protocol.common.LanguageType#tag()}）；null=未携带（响应消息
 *     语言由消费端按集群兜底语言处理，供后续多语言消息目录消费）
 * @param payload 领域请求体（按处理器声明的请求类型在分发前反序列化）
 * @author zxuanhong
 * @since 2026.9.0
 */
public record EngineQueryRequest(String type, int partitionId, String language, Object payload) {}
