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
package com.anyilanxin.kunpeng.cluster.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Set;

/**
 * 分区资源元数据 record：分区资源标识符与代理资源标识符集合（嵌记录 key 高位的发号空间，按号路由到拥有分区）。 JSON 字段名经 @JsonProperty
 * 保留旧名（sourceId/agentSourceIds）以兼容 raft 持久元数据存量数据。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public record PartitionResourceMeta(
    @JsonProperty("sourceId") int resourceId,
    @JsonProperty("agentSourceIds") Set<Integer> proxiedResourceIds) {

  public static PartitionResourceMeta createDefault() {
    return new PartitionResourceMeta(-1, Set.of());
  }
}
