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
package com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition;

import static com.anyilanxin.orcheng.structpack.util.BufferUtil.bufferAsString;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.wrapString;

import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;
import com.anyilanxin.orcheng.structpack.property.ArrayProperty;
import com.anyilanxin.orcheng.structpack.property.IntegerProperty;
import com.anyilanxin.orcheng.structpack.property.StringProperty;
import com.anyilanxin.orcheng.structpack.value.IntegerValue;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.LinkedHashSet;
import java.util.Set;
import org.agrona.DirectBuffer;

/**
 * 分区资源记录，描述分区组、分区 ID、资源标识符、代理资源标识符集合与来源分区组、来源分区 ID。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class PartitionResourceRecord extends UnifiedRecordValue<PartitionResourceRecord>
    implements PartitionResourceRecordValue {
  private final StringProperty partitionGroupProp = new StringProperty(1, "PARTITION_GROUP", "");
  private final IntegerProperty partitionIdProp = new IntegerProperty(2, "PARTITION_ID", -1);
  private final IntegerProperty resourceIdProp = new IntegerProperty(3, "SOURCE_ID", -1);
  private final ArrayProperty<IntegerValue> proxiedResourceIdsProp =
      new ArrayProperty<>(4, "AGENT_SOURCE_IDS", IntegerValue::new);
  private final StringProperty sourcePartitionGroupProp =
      new StringProperty(5, "SOURCE_PARTITION_GROUP", "");
  private final IntegerProperty sourcePartitionIdProp =
      new IntegerProperty(6, "SOURCE_PARTITION_ID", -1);

  public PartitionResourceRecord() {
    super(6);
    // formatting:off
    declareProperty(partitionGroupProp)
      .declareProperty(partitionIdProp)
      .declareProperty(resourceIdProp)
      .declareProperty(proxiedResourceIdsProp)
      .declareProperty(sourcePartitionGroupProp)
      .declareProperty(sourcePartitionIdProp);
    // formatting:on
  }

  /** 所属分区组 */
  @Override
  public String getPartitionGroup() {
    return bufferAsString(partitionGroupProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getPartitionGroupBuffer() {
    return partitionGroupProp.getValue();
  }

  public PartitionResourceRecord setPartitionGroup(final String partitionGroup) {
    if (partitionGroup != null) {
      partitionGroupProp.setValue(wrapString(partitionGroup));
    }
    return this;
  }

  public PartitionResourceRecord setPartitionGroup(final DirectBuffer partitionGroup) {
    partitionGroupProp.setValue(partitionGroup);
    return this;
  }

  /** 所属分区 ID */
  @Override
  public int getPartitionId() {
    return partitionIdProp.getValue();
  }

  public PartitionResourceRecord setPartitionId(final int partitionId) {
    partitionIdProp.setValue(partitionId);
    return this;
  }

  /** 资源标识符 */
  @Override
  public int getResourceId() {
    return resourceIdProp.getValue();
  }

  public PartitionResourceRecord setResourceId(final int resourceId) {
    resourceIdProp.setValue(resourceId);
    return this;
  }

  /** 代理资源标识符集合(原始数组访问) */
  public ArrayProperty<IntegerValue> proxiedResourceIds() {
    return proxiedResourceIdsProp;
  }

  @Override
  public Set<Integer> getProxiedResourceIds() {
    final Set<Integer> set = new LinkedHashSet<>(proxiedResourceIdsProp.size());
    for (final IntegerValue proxiedResourceId : proxiedResourceIdsProp) {
      set.add(proxiedResourceId.getValue());
    }
    return set;
  }

  /** 目标分区组 */
  @Override
  public String getSourcePartitionGroup() {
    return bufferAsString(sourcePartitionGroupProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getSourcePartitionGroupBuffer() {
    return sourcePartitionGroupProp.getValue();
  }

  public PartitionResourceRecord setSourcePartitionGroup(final String targetPartitionGroup) {
    if (targetPartitionGroup != null) {
      sourcePartitionGroupProp.setValue(wrapString(targetPartitionGroup));
    }
    return this;
  }

  public PartitionResourceRecord setSourcePartitionGroup(final DirectBuffer targetPartitionGroup) {
    sourcePartitionGroupProp.setValue(targetPartitionGroup);
    return this;
  }

  /** 原分区 ID */
  @Override
  public int getSourcePartitionId() {
    return sourcePartitionIdProp.getValue();
  }

  public PartitionResourceRecord setSourcePartitionId(final int targetPartitionId) {
    sourcePartitionIdProp.setValue(targetPartitionId);
    return this;
  }
}
