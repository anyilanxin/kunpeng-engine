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
package com.anyilanxin.orcheng.cluster.config;

import static com.anyilanxin.orcheng.protocol.common.ClusterCommonConstant.PARTITION_SOURCE_KEY;

import com.anyilanxin.orcheng.cluster.raft.metadata.PartitionBusinessMeta;
import com.anyilanxin.orcheng.cluster.raft.partition.RaftPartition;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.ObjectMapper;

/**
 * 业务资源元数据工具：分区资源属性的解析与构造辅助。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessResourceMetaUtils {
  private static final ObjectMapper MAPPER = new ObjectMapper();

  /** 添加资源 */
  public static void addResourceInfo(final int resourceId, final RaftPartition raftPartition) {
    final PartitionResourceMeta newResourceMeta = new PartitionResourceMeta(resourceId, Set.of());
    updateResourceMeta(newResourceMeta, raftPartition);
  }

  /** 合并代理资源 */
  public static void mergeProxiedResources(
      final Set<Integer> proxiedResourceIds, final RaftPartition raftPartition) {
    final PartitionResourceMeta resourceMeta = getResourceMeta(raftPartition);
    final Set<Integer> newProxiedResourceIds = new HashSet<>(proxiedResourceIds);
    final int resourceId = resourceMeta.resourceId();
    if (!resourceMeta.proxiedResourceIds().isEmpty()) {
      newProxiedResourceIds.addAll(resourceMeta.proxiedResourceIds());
    }
    final PartitionResourceMeta newResourceMeta =
        new PartitionResourceMeta(resourceId, newProxiedResourceIds);
    updateResourceMeta(newResourceMeta, raftPartition);
  }

  /** 移除代理资源 */
  public static void removeProxiedResources(
      final Set<Integer> proxiedResourceIds, final RaftPartition raftPartition) {
    final PartitionResourceMeta resourceMeta = getResourceMeta(raftPartition);
    final Set<Integer> newProxiedResourceIds = new HashSet<>();
    final int resourceId = resourceMeta.resourceId();
    if (!resourceMeta.proxiedResourceIds().isEmpty()) {
      newProxiedResourceIds.addAll(resourceMeta.proxiedResourceIds());
    }
    newProxiedResourceIds.removeAll(proxiedResourceIds);
    final PartitionResourceMeta newResourceMeta =
        new PartitionResourceMeta(resourceId, newProxiedResourceIds);
    updateResourceMeta(newResourceMeta, raftPartition);
  }

  /** 读取分区资源 */
  public static PartitionResourceMeta getResourceMeta(final Map<String, String> entries) {
    final String resourceMetaStr = entries.get(PARTITION_SOURCE_KEY);
    if (StringUtils.isBlank(resourceMetaStr)) {
      return PartitionResourceMeta.createDefault();
    }
    return MAPPER.readValue(resourceMetaStr, PartitionResourceMeta.class);
  }

  /** 读取分区资源（本机 raft 投影读） */
  public static PartitionResourceMeta getResourceMeta(final RaftPartition raftPartition) {
    final String resourceMetaStr =
        raftPartition
            .businessMeta(RaftPartition.ReadMode.LEADER)
            .join()
            .entries()
            .get(PARTITION_SOURCE_KEY);
    if (StringUtils.isBlank(resourceMetaStr)) {
      return PartitionResourceMeta.createDefault();
    }
    return MAPPER.readValue(resourceMetaStr, PartitionResourceMeta.class);
  }

  /** 更新分区资源（本机 raft 投影读 + 全量覆盖写） */
  public static void updateResourceMeta(
      final PartitionResourceMeta partitionResourceMeta, final RaftPartition raftPartition) {
    final PartitionBusinessMeta partitionBusinessMeta =
        raftPartition.businessMeta(RaftPartition.ReadMode.LEADER).join();
    final Map<String, String> entries = new HashMap<>(partitionBusinessMeta.entries());
    entries.put(PARTITION_SOURCE_KEY, MAPPER.writeValueAsString(partitionResourceMeta));
    raftPartition.updateBusinessMeta(entries);
  }
}
