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

import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.bufferAsString;
import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.wrapString;

import com.anyilanxin.kunpeng.kvstore.types.StoreValue;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.structpack.AutoDeclareProperties;
import com.anyilanxin.kunpeng.structpack.UnpackedObject;
import com.anyilanxin.kunpeng.structpack.property.IntegerProperty;
import com.anyilanxin.kunpeng.structpack.property.StringProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.agrona.DirectBuffer;

/**
 * 节点序号实体，记录节点成员 ID 与节点序号。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class NodeOrdinalEntity extends UnpackedObject implements StoreValue {
  private final StringProperty memberIdProp = new StringProperty(1, "MEMBER_ID", "");
  private final IntegerProperty nodeOrdinalProp = new IntegerProperty(2, "SOURCE_ID", -1);

  public NodeOrdinalEntity() {
    super(2);
    // formatting:off
    declareProperty(memberIdProp)
      .declareProperty(nodeOrdinalProp);
    // formatting:on
  }

  public void wrap(final NodeOrdinalRecord record) {
    reset();
    setMemberId(record.getMemberId()).setNodeOrdinal(record.getNodeOrdinal());
  }

  public NodeOrdinalRecord unwrap(final NodeOrdinalRecord record) {
    record.reset();
    return record.setMemberId(getMemberId()).setNodeOrdinal(getNodeOrdinal());
  }

  /** 节点成员 ID */
  public String getMemberId() {
    return bufferAsString(memberIdProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getMemberIdBuffer() {
    return memberIdProp.getValue();
  }

  public NodeOrdinalEntity setMemberId(final String memberId) {
    if (memberId != null) {
      memberIdProp.setValue(wrapString(memberId));
    }
    return this;
  }

  public NodeOrdinalEntity setMemberId(final DirectBuffer memberId) {
    memberIdProp.setValue(memberId);
    return this;
  }

  /** 节点序号 */
  public int getNodeOrdinal() {
    return nodeOrdinalProp.getValue();
  }

  public NodeOrdinalEntity setNodeOrdinal(final int nodeOrdinal) {
    nodeOrdinalProp.setValue(nodeOrdinal);
    return this;
  }
}
