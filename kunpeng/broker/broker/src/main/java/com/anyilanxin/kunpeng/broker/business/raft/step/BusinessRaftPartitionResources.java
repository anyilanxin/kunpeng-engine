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
package com.anyilanxin.kunpeng.broker.business.raft.step;

import static com.anyilanxin.kunpeng.cluster.config.BusinessResourceMetaUtils.getResourceMeta;

import com.anyilanxin.kunpeng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.config.PartitionResourceMeta;
import com.anyilanxin.kunpeng.cluster.raft.RaftBusinessMetaListener;
import com.anyilanxin.kunpeng.cluster.raft.RaftServer;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.agrona.collections.IntHashSet;

/**
 * 业务分区资源
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessRaftPartitionResources
    implements RaftPartitionResources, RaftBusinessMetaListener {
  private final IntHashSet proxiedResourceIds = new IntHashSet();
  private int resourceId = 0;
  private final AtomicBoolean enable = new AtomicBoolean(false);
  private final Supplier<PartitionId> partitionId;

  public BusinessRaftPartitionResources(final Supplier<PartitionId> partitionId) {
    this.partitionId = partitionId;
  }

  @Override
  public void onStarted(
      final PartitionId partitionId,
      final Map<String, String> entries,
      final long currentTerm,
      final RaftServer.Role role) {
    enable.set(false);
    proxiedResourceIds.clear();
    resourceId = 0;
  }

  @Override
  public void onCompleted(
      final PartitionId partitionId,
      final Map<String, String> entries,
      final long currentTerm,
      final RaftServer.Role role) {
    final PartitionResourceMeta resourceMeta = getResourceMeta(entries);
    resourceId = resourceMeta.resourceId();
    proxiedResourceIds.addAll(resourceMeta.proxiedResourceIds());
    enable.set(true);
  }

  @Override
  public int getResourceId() {
    if (!enable.get()) {
      throw new RuntimeException("当前资源不可用");
    }
    if (resourceId == 0) {
      throw new RuntimeException("当前资源不可用");
    }
    return resourceId;
  }

  @Override
  public IntHashSet getProxiedResourceIds() {
    if (!enable.get()) {
      throw new RuntimeException("当前资源不可用");
    }
    return proxiedResourceIds;
  }

  @Override
  public PartitionId getPartitionId() {
    return partitionId.get();
  }
}
