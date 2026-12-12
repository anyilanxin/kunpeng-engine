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
package com.anyilanxin.orcheng.protocol.admin.impl.record.command.common;

import static com.anyilanxin.orcheng.structpack.util.BufferUtil.fromBytes;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.toBytes;

import com.anyilanxin.orcheng.protocol.admin.impl.record.command.node.NodeOrdinalApplyRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionBootstrapResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceDataTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import java.util.function.Supplier;

/**
 * 执行明细 Record 序列化：执行明细的 SBE 编解码。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@SuppressWarnings({"rawtypes", "unchecked"})
public class ExecutionRecordSerialize {
  private static final Supplier<UnifiedRecordValue>[] recordValues;

  static {
    recordValues = new Supplier[PartitionExecutionType.getMaxValue() + 1];
    recordValues[PartitionExecutionType.BOOTSTRAP.getValue()] = PartitionBootstrapRecord::new;
    recordValues[PartitionExecutionType.JOIN.getValue()] = PartitionJoinRecord::new;
    recordValues[PartitionExecutionType.LEAVE.getValue()] = PartitionLeaveRecord::new;
    recordValues[PartitionExecutionType.STOP.getValue()] = PartitionStopRecord::new;
    recordValues[PartitionExecutionType.CONFIG_CHANGE.getValue()] =
        PartitionConfigChangeRecord::new;
    recordValues[PartitionExecutionType.LEAVE_SOURCE_DATA_TRANSFER.getValue()] =
        PartitionLeaveResourceDataTransferRecord::new;
    recordValues[PartitionExecutionType.LEAVE_SOURCE_TRANSFER.getValue()] =
        PartitionLeaveResourceTransferRecord::new;
    recordValues[PartitionExecutionType.BOOTSTRAP_SOURCE_DATA_TRANSFER.getValue()] =
        PartitionBootstrapResourceDataTransferRecord::new;
    recordValues[PartitionExecutionType.BOOTSTRAP_SOURCE_TRANSFER.getValue()] =
        PartitionBootstrapResourceTransferRecord::new;
    recordValues[PartitionExecutionType.SOURCE_DATA_TRANSFER.getValue()] =
        PartitionResourceDataTransferRecord::new;
    recordValues[PartitionExecutionType.SOURCE_TRANSFER.getValue()] =
        PartitionResourceTransferRecord::new;
    recordValues[PartitionExecutionType.FREEZE.getValue()] = PartitionFreezeRecord::new;
    recordValues[PartitionExecutionType.RESUME.getValue()] = PartitionResumeRecord::new;
  }

  /** 解码 */
  public static <T extends UnifiedRecordValue> T decode(
      final byte[] bytes, final PartitionExecutionType executionType) {
    final UnifiedRecordValue unifiedRecordValue = recordValues[executionType.getValue()].get();
    return (T) fromBytes(bytes, unifiedRecordValue);
  }

  /** 解码 */
  public static <T extends UnifiedRecordValue> T decode(final byte[] bytes, final T recordValue) {
    return fromBytes(bytes, recordValue);
  }

  /** 编码 */
  public static <T extends UnifiedRecordValue> byte[] encode(final T recordValue) {
    return toBytes(recordValue);
  }

  public static PartitionExecutionAckRecord decodePartitionExecutionAck(final byte[] bytes) {
    final PartitionExecutionAckRecord unifiedRecordValue = new PartitionExecutionAckRecord();
    return fromBytes(bytes, unifiedRecordValue);
  }

  public static NodeOrdinalApplyRecord decodeNodeOrdinalApply(final byte[] bytes) {
    final NodeOrdinalApplyRecord unifiedRecordValue = new NodeOrdinalApplyRecord();
    return fromBytes(bytes, unifiedRecordValue);
  }
}
