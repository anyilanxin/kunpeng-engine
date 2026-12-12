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
package com.anyilanxin.orcheng.protocol.admin.impl.record.command.node;

import static com.anyilanxin.orcheng.structpack.util.BufferUtil.bufferAsString;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.wrapString;

import com.anyilanxin.orcheng.protocol.admin.record.command.node.NodeOrdinalApplyRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;
import com.anyilanxin.orcheng.structpack.property.IntegerProperty;
import com.anyilanxin.orcheng.structpack.property.StringProperty;
import com.fasterxml.jackson.annotation.JsonIgnore;
import org.agrona.DirectBuffer;

/**
 * 节点序号应用记录，携带目标节点成员 ID 与为其分配的节点序号，由调度侧下发给对应节点。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class NodeOrdinalApplyRecord extends UnifiedRecordValue<NodeOrdinalApplyRecord>
    implements NodeOrdinalApplyRecordValue {
  private final StringProperty memberIdProp = new StringProperty(1, "MEMBER_ID");
  private final IntegerProperty nodeOrdinalProp = new IntegerProperty(2, "SOURCE_ID", -1);

  public NodeOrdinalApplyRecord() {
    super(2);
    // formatting:off
    declareProperty(memberIdProp)
      .declareProperty(nodeOrdinalProp);
    // formatting:on
  }

  /** 目标节点成员 ID */
  @Override
  public String getMemberId() {
    return bufferAsString(memberIdProp.getValue());
  }

  @JsonIgnore
  public DirectBuffer getMemberIdBuffer() {
    return memberIdProp.getValue();
  }

  public NodeOrdinalApplyRecord setMemberId(final String memberId) {
    if (memberId != null) {
      memberIdProp.setValue(wrapString(memberId));
    }
    return this;
  }

  public NodeOrdinalApplyRecord setMemberId(final DirectBuffer memberId) {
    memberIdProp.setValue(memberId);
    return this;
  }

  /** 分配的节点序号 */
  @Override
  public int getNodeOrdinal() {
    return nodeOrdinalProp.getValue();
  }

  public NodeOrdinalApplyRecord setNodeOrdinal(final int nodeOrdinal) {
    nodeOrdinalProp.setValue(nodeOrdinal);
    return this;
  }

  @Override
  protected NodeOrdinalApplyRecord newRecord() {
    return new NodeOrdinalApplyRecord();
  }
}
