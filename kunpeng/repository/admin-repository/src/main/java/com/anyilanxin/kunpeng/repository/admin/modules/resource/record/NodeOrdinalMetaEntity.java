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
package com.anyilanxin.kunpeng.repository.admin.modules.resource.record;

import com.anyilanxin.kunpeng.kvstore.types.StoreValue;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.structpack.AutoDeclareProperties;
import com.anyilanxin.kunpeng.structpack.UnpackedObject;
import com.anyilanxin.kunpeng.structpack.property.IntegerProperty;
import com.anyilanxin.kunpeng.structpack.property.LongProperty;

/**
 * 节点序号元数据实体，记录元数据版本号、创建与更新时间。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class NodeOrdinalMetaEntity extends UnpackedObject implements StoreValue {
  private final IntegerProperty versionProp = new IntegerProperty(1, "VERSION", 0);
  private final LongProperty createTimeProp = new LongProperty(2, "CREATE_TIME", -1);
  private final LongProperty updateTimeProp = new LongProperty(3, "UPDATE_TIME", -1);
  private final IntegerProperty maxNodeOrdinalProp =
      new IntegerProperty(5, "MAX_NODE_SOURCE_ID", 0);

  public NodeOrdinalMetaEntity() {
    super(4);
    // formatting:off
    declareProperty(versionProp)
      .declareProperty(createTimeProp)
      .declareProperty(updateTimeProp)
      .declareProperty(maxNodeOrdinalProp);
    // formatting:on
  }

  public void wrap(final NodeOrdinalMetaRecord record) {
    reset();
    setVersion(record.getVersion())
        .setCreateTime(record.getCreateTime())
        .setUpdateTime(record.getUpdateTime())
        .setMaxNodeOrdinal(record.getMaxNodeOrdinal());
  }

  public NodeOrdinalMetaRecord unwrap(final NodeOrdinalMetaRecord record) {
    record.reset();
    return record
        .setVersion(getVersion())
        .setCreateTime(getCreateTime())
        .setUpdateTime(getUpdateTime())
        .setMaxNodeOrdinal(getMaxNodeOrdinal());
  }

  public int getVersion() {
    return versionProp.getValue();
  }

  public NodeOrdinalMetaEntity setVersion(final int version) {
    versionProp.setValue(version);
    return this;
  }

  public long getCreateTime() {
    return createTimeProp.getValue();
  }

  public NodeOrdinalMetaEntity setCreateTime(final long createTime) {
    createTimeProp.setValue(createTime);
    return this;
  }

  public long getUpdateTime() {
    return updateTimeProp.getValue();
  }

  public NodeOrdinalMetaEntity setUpdateTime(final long updateTime) {
    updateTimeProp.setValue(updateTime);
    return this;
  }

  /** 已分配的最大节点序号 */
  public int getMaxNodeOrdinal() {
    return maxNodeOrdinalProp.getValue();
  }

  public NodeOrdinalMetaEntity setMaxNodeOrdinal(final int maxNodeOrdinal) {
    maxNodeOrdinalProp.setValue(maxNodeOrdinal);
    return this;
  }
}
