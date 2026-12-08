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
package com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource;

import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalMetaRecordValue;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalRecordValue;
import com.anyilanxin.kunpeng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.kunpeng.structpack.AutoDeclareProperties;
import com.anyilanxin.kunpeng.structpack.property.ArrayProperty;
import com.anyilanxin.kunpeng.structpack.property.IntegerProperty;
import com.anyilanxin.kunpeng.structpack.property.LongProperty;
import java.util.ArrayList;
import java.util.List;

/**
 * 节点序号元数据实体，记录元数据版本号、创建与更新时间，以及节点序号列表。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class NodeOrdinalMetaRecord extends UnifiedRecordValue<NodeOrdinalMetaRecord>
    implements NodeOrdinalMetaRecordValue {
  private final IntegerProperty versionProp = new IntegerProperty(1, "VERSION", 0);
  private final LongProperty createTimeProp = new LongProperty(2, "CREATE_TIME", -1);
  private final LongProperty updateTimeProp = new LongProperty(3, "UPDATE_TIME", -1);
  private final ArrayProperty<NodeOrdinalRecord> nodeOrdinalsProp =
      new ArrayProperty<>(4, "SOURCES", NodeOrdinalRecord::new);
  private final IntegerProperty maxNodeOrdinalProp =
      new IntegerProperty(5, "MAX_NODE_SOURCE_ID", 0);

  public NodeOrdinalMetaRecord() {
    super(5);
    // formatting:off
    declareProperty(versionProp)
      .declareProperty(createTimeProp)
      .declareProperty(updateTimeProp)
      .declareProperty(nodeOrdinalsProp)
      .declareProperty(maxNodeOrdinalProp);
    // formatting:on
  }

  @Override
  public int getVersion() {
    return versionProp.getValue();
  }

  public NodeOrdinalMetaRecord setVersion(final int version) {
    versionProp.setValue(version);
    return this;
  }

  @Override
  public long getCreateTime() {
    return createTimeProp.getValue();
  }

  public NodeOrdinalMetaRecord setCreateTime(final long createTime) {
    createTimeProp.setValue(createTime);
    return this;
  }

  @Override
  public long getUpdateTime() {
    return updateTimeProp.getValue();
  }

  public NodeOrdinalMetaRecord setUpdateTime(final long updateTime) {
    updateTimeProp.setValue(updateTime);
    return this;
  }

  /** 已分配的最大节点序号 */
  @Override
  public int getMaxNodeOrdinal() {
    return maxNodeOrdinalProp.getValue();
  }

  public NodeOrdinalMetaRecord setMaxNodeOrdinal(final int maxNodeOrdinal) {
    maxNodeOrdinalProp.setValue(maxNodeOrdinal);
    return this;
  }

  /** 节点序号列表(原始数组访问) */
  public ArrayProperty<NodeOrdinalRecord> nodeOrdinals() {
    return nodeOrdinalsProp;
  }

  @Override
  public List<NodeOrdinalRecordValue> getNodeOrdinals() {
    final List<NodeOrdinalRecordValue> list = new ArrayList<>(nodeOrdinalsProp.size());
    for (final NodeOrdinalRecord nodeOrdinal : nodeOrdinalsProp) {
      list.add(nodeOrdinal);
    }
    return list;
  }

  public List<NodeOrdinalRecord> getNodeOrdinalsRecord() {
    final List<NodeOrdinalRecord> list = new ArrayList<>(nodeOrdinalsProp.size());
    for (final NodeOrdinalRecord nodeOrdinal : nodeOrdinalsProp) {
      list.add(nodeOrdinal);
    }
    return list;
  }
}
