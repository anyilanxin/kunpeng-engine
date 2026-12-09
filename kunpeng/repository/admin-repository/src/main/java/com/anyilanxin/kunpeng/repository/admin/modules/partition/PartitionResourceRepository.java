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
package com.anyilanxin.kunpeng.repository.admin.modules.partition;

import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.ADMIN_RAFT_GROUP;

import com.anyilanxin.kunpeng.kvstore.ColumnFamily;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.kvstore.TransactionContext;
import com.anyilanxin.kunpeng.kvstore.types.CompositeKeyType;
import com.anyilanxin.kunpeng.kvstore.types.IntType;
import com.anyilanxin.kunpeng.kvstore.types.StringType;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.kunpeng.repository.admin.AdminRepositoryColumnFamilies;
import com.anyilanxin.kunpeng.repository.admin.modules.partition.record.PartitionResourceEntity;
import com.anyilanxin.kunpeng.repository.admin.modules.partition.record.PartitionResourceMetaEntity;
import com.anyilanxin.kunpeng.structpack.value.IntegerValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 分区资源与代理资源台账仓储实现。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class PartitionResourceRepository implements MutablePartitionResourceRepository {
  private static final int PARTITION_RESOURCE_META_KEY = 2;
  private final IntType partitionResourceMetaDbKey;
  private final PartitionResourceMetaEntity partitionResourceMetaValueType;
  private final PartitionResourceMetaRecord partitionResourceMetaBuffer;
  private final ColumnFamily<IntType, PartitionResourceMetaEntity>
      partitionResourceMetaColumnFamily;

  private final StringType partitionGroupDbKey;
  private final IntType partitionIdDbKey;
  private final PartitionResourceEntity partitionResourceValueType;
  private final PartitionResourceRecord partitionResourceBuffer;
  private final CompositeKeyType<StringType, IntType> partitionGroupIdCompositeKey;
  private final ColumnFamily<CompositeKeyType<StringType, IntType>, PartitionResourceEntity>
      partitionResourceColumnFamily;

  public PartitionResourceRepository(
      final KvStore<AdminRepositoryColumnFamilies> db, final TransactionContext transaction) {
    partitionResourceMetaDbKey = new IntType();
    partitionResourceMetaDbKey.wrapInt(PARTITION_RESOURCE_META_KEY);
    partitionResourceMetaValueType = new PartitionResourceMetaEntity();
    partitionResourceMetaBuffer = new PartitionResourceMetaRecord();
    partitionResourceMetaColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.PARTITION_RESOURCE_META,
            transaction,
            partitionResourceMetaDbKey,
            partitionResourceMetaValueType);

    partitionGroupDbKey = new StringType();
    partitionIdDbKey = new IntType();
    partitionResourceValueType = new PartitionResourceEntity();
    partitionResourceBuffer = new PartitionResourceRecord();
    partitionGroupIdCompositeKey = new CompositeKeyType<>(partitionGroupDbKey, partitionIdDbKey);
    partitionResourceColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.PARTITION_RESOURCE,
            transaction,
            partitionGroupIdCompositeKey,
            partitionResourceValueType);
  }

  @Override
  public void save(final PartitionResourceMetaRecord record) {
    partitionResourceMetaValueType.wrap(record);
    partitionResourceMetaColumnFamily.put(
        partitionResourceMetaDbKey, partitionResourceMetaValueType);
  }

  @Override
  public void update(final PartitionResourceMetaRecord record) {
    partitionResourceMetaValueType.wrap(record);
    partitionResourceMetaColumnFamily.put(
        partitionResourceMetaDbKey, partitionResourceMetaValueType);
  }

  @Override
  public void applied(final PartitionResourceRecord record) {
    partitionGroupDbKey.wrapString(record.getPartitionGroup());
    partitionIdDbKey.wrapInt(record.getPartitionId());
    partitionResourceValueType.wrap(record);
    partitionResourceColumnFamily.put(partitionGroupIdCompositeKey, partitionResourceValueType);
  }

  @Override
  public void transferred(final PartitionResourceRecord record) {
    // 目标分区合并转移资源标识符（含被缩分区降格的自身 resourceId）； 执行期与 ack 期会各应用一次，已持有的标识不重复追加
    partitionGroupDbKey.wrapString(record.getPartitionGroup());
    partitionIdDbKey.wrapInt(record.getPartitionId());
    if (partitionResourceColumnFamily.get(partitionGroupIdCompositeKey) != null) {
      final Set<Integer> existing = partitionResourceValueType.getProxiedResourceIds();
      for (final IntegerValue proxiedResourceId : record.proxiedResourceIds()) {
        if (!existing.contains(proxiedResourceId.getValue())) {
          partitionResourceValueType
              .proxiedResourceIds()
              .add()
              .setValue(proxiedResourceId.getValue());
        }
      }
      partitionResourceColumnFamily.put(partitionGroupIdCompositeKey, partitionResourceValueType);
    }

    // 原分区删除资源标识符
    partitionGroupDbKey.wrapString(record.getSourcePartitionGroup());
    partitionIdDbKey.wrapInt(record.getSourcePartitionId());
    partitionResourceColumnFamily.delete(partitionGroupIdCompositeKey);
  }

  @Override
  public void transferredRemove(final PartitionResourceRecord record) {
    final PartitionResourceRecord stored =
        getPartitionResource(record.getPartitionGroup(), record.getPartitionId());
    if (stored == null) {
      return;
    }
    // 代理资源集合无单条删除能力，移除已转移标识后整记录重写
    final PartitionResourceRecord updated =
        new PartitionResourceRecord()
            .setPartitionGroup(stored.getPartitionGroup())
            .setPartitionId(stored.getPartitionId())
            .setResourceId(stored.getResourceId())
            .setSourcePartitionGroup(stored.getSourcePartitionGroup())
            .setSourcePartitionId(stored.getSourcePartitionId());
    for (final Integer proxiedResourceId : stored.getProxiedResourceIds()) {
      if (proxiedResourceId != record.getResourceId()) {
        updated.proxiedResourceIds().add().setValue(proxiedResourceId);
      }
    }
    applied(updated);
  }

  @Override
  public PartitionResourceRecord getPartitionResource(
      final String partitionGroup, final int partitionId) {
    partitionGroupDbKey.wrapString(partitionGroup);
    partitionIdDbKey.wrapInt(partitionId);
    if (partitionResourceColumnFamily.get(partitionGroupIdCompositeKey) != null) {
      return partitionResourceValueType.unwrap(partitionResourceBuffer);
    }
    return null;
  }

  @Override
  public List<PartitionResourceRecord> getPartitionResources() {
    final List<PartitionResourceRecord> result = new ArrayList<>();
    partitionResourceColumnFamily.forEach(
        _ -> result.add(partitionResourceValueType.unwrap(new PartitionResourceRecord())));
    return result;
  }

  @Override
  public List<PartitionResourceRecord> getPartitionProxiedResources() {
    final List<PartitionResourceRecord> partitionResources = getPartitionResources();
    return partitionResources.stream()
        .filter(
            v ->
                !v.getProxiedResourceIds().isEmpty()
                    && !ADMIN_RAFT_GROUP.equalsIgnoreCase(v.getPartitionGroup()))
        .toList();
  }

  @Override
  public PartitionResourceMetaRecord getPartitionResourceMeta() {
    if (partitionResourceMetaColumnFamily.get(partitionResourceMetaDbKey) != null) {
      return partitionResourceMetaValueType.unwrap(partitionResourceMetaBuffer);
    }
    return null;
  }
}
