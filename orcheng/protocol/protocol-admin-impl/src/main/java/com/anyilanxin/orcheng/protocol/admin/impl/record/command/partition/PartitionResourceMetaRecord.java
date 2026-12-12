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

import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceMetaRecordValue;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;
import com.anyilanxin.orcheng.structpack.property.ArrayProperty;
import com.anyilanxin.orcheng.structpack.property.IntegerProperty;
import com.anyilanxin.orcheng.structpack.property.LongProperty;
import java.util.ArrayList;
import java.util.List;

/**
 * 分区资源元数据实体，记录元数据版本号、创建与更新时间，以及分区资源列表。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class PartitionResourceMetaRecord extends UnifiedRecordValue<PartitionResourceMetaRecord>
    implements PartitionResourceMetaRecordValue {
  private final IntegerProperty versionProp = new IntegerProperty(1, "VERSION", 0);
  private final LongProperty createTimeProp = new LongProperty(2, "CREATE_TIME", -1);
  private final LongProperty updateTimeProp = new LongProperty(3, "UPDATE_TIME", -1);
  private final ArrayProperty<PartitionResourceRecord> sourcesProp =
      new ArrayProperty<>(4, "SOURCES", PartitionResourceRecord::new);
  private final IntegerProperty maxPartitionResourceIdProp =
      new IntegerProperty(5, "MAX_PARTITION_SOURCE_ID", 0);

  public PartitionResourceMetaRecord() {
    super(5);
    // formatting:off
    declareProperty(versionProp)
      .declareProperty(createTimeProp)
      .declareProperty(updateTimeProp)
      .declareProperty(sourcesProp)
      .declareProperty(maxPartitionResourceIdProp);
    // formatting:on
  }

  @Override
  public int getVersion() {
    return versionProp.getValue();
  }

  public PartitionResourceMetaRecord setVersion(final int version) {
    versionProp.setValue(version);
    return this;
  }

  @Override
  public long getCreateTime() {
    return createTimeProp.getValue();
  }

  public PartitionResourceMetaRecord setCreateTime(final long createTime) {
    createTimeProp.setValue(createTime);
    return this;
  }

  @Override
  public long getUpdateTime() {
    return updateTimeProp.getValue();
  }

  public PartitionResourceMetaRecord setUpdateTime(final long updateTime) {
    updateTimeProp.setValue(updateTime);
    return this;
  }

  /** 已分配的最大分区资源标识符 */
  @Override
  public int getMaxPartitionResourceId() {
    return maxPartitionResourceIdProp.getValue();
  }

  public PartitionResourceMetaRecord setMaxPartitionResourceId(final int maxPartitionResourceId) {
    maxPartitionResourceIdProp.setValue(maxPartitionResourceId);
    return this;
  }

  /** 分区资源列表(原始数组访问) */
  public ArrayProperty<PartitionResourceRecord> sources() {
    return sourcesProp;
  }

  @Override
  public List<PartitionResourceRecordValue> getSources() {
    final List<PartitionResourceRecordValue> list = new ArrayList<>(sourcesProp.size());
    for (final PartitionResourceRecord source : sourcesProp) {
      list.add(source);
    }
    return list;
  }

  public List<PartitionResourceRecord> getSourcesRecord() {
    final List<PartitionResourceRecord> list = new ArrayList<>(sourcesProp.size());
    for (final PartitionResourceRecord source : sourcesProp) {
      list.add(source);
    }
    return list;
  }
}
