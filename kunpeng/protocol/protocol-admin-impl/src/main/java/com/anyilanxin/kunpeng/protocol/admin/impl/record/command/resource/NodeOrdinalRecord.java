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

import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.bufferAsString;
import static com.anyilanxin.kunpeng.structpack.util.BufferUtil.wrapString;

import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalRecordValue;
import com.anyilanxin.kunpeng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.kunpeng.structpack.AutoDeclareProperties;
import com.anyilanxin.kunpeng.structpack.property.IntegerProperty;
import com.anyilanxin.kunpeng.structpack.property.StringProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.agrona.DirectBuffer;

/**
 * 节点序号记录，描述节点成员 ID 与节点序号。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class NodeOrdinalRecord extends UnifiedRecordValue<NodeOrdinalRecord>
    implements NodeOrdinalRecordValue {
  private final StringProperty memberIdProp = new StringProperty(1, "MEMBER_ID");
  private final IntegerProperty nodeOrdinalProp = new IntegerProperty(2, "SOURCE_ID", -1);

  public NodeOrdinalRecord() {
    super(2);
    // formatting:off
    declareProperty(memberIdProp)
      .declareProperty(nodeOrdinalProp);
    // formatting:on
  }

  /** 节点成员 ID */
  @Override
  public String getMemberId() {
    return bufferAsString(memberIdProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getMemberIdBuffer() {
    return memberIdProp.getValue();
  }

  public NodeOrdinalRecord setMemberId(final String memberId) {
    if (memberId != null) {
      memberIdProp.setValue(wrapString(memberId));
    }
    return this;
  }

  public NodeOrdinalRecord setMemberId(final DirectBuffer memberId) {
    memberIdProp.setValue(memberId);
    return this;
  }

  /** 节点序号 */
  @Override
  public int getNodeOrdinal() {
    return nodeOrdinalProp.getValue();
  }

  public NodeOrdinalRecord setNodeOrdinal(final int nodeOrdinal) {
    nodeOrdinalProp.setValue(nodeOrdinal);
    return this;
  }
}
