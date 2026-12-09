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
package com.anyilanxin.kunpeng.repository.admin.modules.partition.record;

import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.bufferAsString;
import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.wrapString;

import com.anyilanxin.kunpeng.kvstore.types.StoreValue;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.kunpeng.structpack.AutoDeclareProperties;
import com.anyilanxin.kunpeng.structpack.UnpackedObject;
import com.anyilanxin.kunpeng.structpack.property.ArrayProperty;
import com.anyilanxin.kunpeng.structpack.property.IntegerProperty;
import com.anyilanxin.kunpeng.structpack.property.StringProperty;
import com.anyilanxin.kunpeng.structpack.value.IntegerValue;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.LinkedHashSet;
import java.util.Set;
import org.agrona.DirectBuffer;

/**
 * 分区资源实体，记录分区组、分区 ID、资源标识符与代理资源标识符集合。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class PartitionResourceEntity extends UnpackedObject implements StoreValue {
  private final StringProperty partitionGroupProp = new StringProperty(1, "PARTITION_GROUP", "");
  private final IntegerProperty partitionIdProp = new IntegerProperty(2, "PARTITION_ID", -1);
  private final IntegerProperty resourceIdProp = new IntegerProperty(3, "SOURCE_ID", -1);
  private final ArrayProperty<IntegerValue> proxiedResourceIdsProp =
      new ArrayProperty<>(4, "AGENT_SOURCE_IDS", IntegerValue::new);

  public PartitionResourceEntity() {
    super(4);
    // formatting:off
    declareProperty(partitionGroupProp)
      .declareProperty(partitionIdProp)
      .declareProperty(resourceIdProp)
      .declareProperty(proxiedResourceIdsProp);
    // formatting:on
  }

  public void wrap(final PartitionResourceRecord record) {
    reset();
    setPartitionGroup(record.getPartitionGroup())
        .setPartitionId(record.getPartitionId())
        .setResourceId(record.getResourceId());
    copyProxiedResourceIds(record.proxiedResourceIds(), proxiedResourceIdsProp);
  }

  public PartitionResourceRecord unwrap(final PartitionResourceRecord record) {
    record.reset();
    record
        .setPartitionGroup(getPartitionGroup())
        .setPartitionId(getPartitionId())
        .setResourceId(getResourceId());
    copyProxiedResourceIds(proxiedResourceIdsProp, record.proxiedResourceIds());
    return record;
  }

  private static void copyProxiedResourceIds(
      final ArrayProperty<IntegerValue> source, final ArrayProperty<IntegerValue> target) {
    for (final IntegerValue proxiedResourceId : source) {
      target.add().setValue(proxiedResourceId.getValue());
    }
  }

  /** 所属分区组 */
  public String getPartitionGroup() {
    return bufferAsString(partitionGroupProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getPartitionGroupBuffer() {
    return partitionGroupProp.getValue();
  }

  public PartitionResourceEntity setPartitionGroup(final String partitionGroup) {
    if (partitionGroup != null) {
      partitionGroupProp.setValue(wrapString(partitionGroup));
    }
    return this;
  }

  public PartitionResourceEntity setPartitionGroup(final DirectBuffer partitionGroup) {
    partitionGroupProp.setValue(partitionGroup);
    return this;
  }

  /** 所属分区 ID */
  public int getPartitionId() {
    return partitionIdProp.getValue();
  }

  public PartitionResourceEntity setPartitionId(final int partitionId) {
    partitionIdProp.setValue(partitionId);
    return this;
  }

  /** 资源标识符 */
  public int getResourceId() {
    return resourceIdProp.getValue();
  }

  public PartitionResourceEntity setResourceId(final int resourceId) {
    resourceIdProp.setValue(resourceId);
    return this;
  }

  /** 代理资源标识符集合(原始数组访问) */
  public ArrayProperty<IntegerValue> proxiedResourceIds() {
    return proxiedResourceIdsProp;
  }

  public Set<Integer> getProxiedResourceIds() {
    final Set<Integer> set = new LinkedHashSet<>(proxiedResourceIdsProp.size());
    for (final IntegerValue proxiedResourceId : proxiedResourceIdsProp) {
      set.add(proxiedResourceId.getValue());
    }
    return set;
  }
}
