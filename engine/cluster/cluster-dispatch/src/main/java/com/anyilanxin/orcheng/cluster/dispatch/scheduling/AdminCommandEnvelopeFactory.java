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
package com.anyilanxin.orcheng.cluster.dispatch.scheduling;

import com.anyilanxin.orcheng.actor.scheduling.CommandEnvelopeFactory;
import com.anyilanxin.orcheng.protocol.admin.AdminValueLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.impl.AdminRecordMetadata;
import com.anyilanxin.orcheng.protocol.admin.record.RecordType;
import com.anyilanxin.orcheng.structpack.buffer.BufferWriter;

/**
 * admin 域的命令信封工厂：为调度命令构造管理面协议的记录元数据。
 *
 * @author zxuanhong
 * @since 2026.11.1
 */
public final class AdminCommandEnvelopeFactory
    implements CommandEnvelopeFactory<AdminValueLifeCycle> {

  public AdminCommandEnvelopeFactory() {}

  @Override
  public BufferWriter newCommandMetadata(
      final AdminValueLifeCycle lifeCycle, final long operationReference) {
    final AdminRecordMetadata metadata = new AdminRecordMetadata();
    // recordType 缺省为 NULL_VAL，处理端只分发 COMMAND/COMMAND_API，缺失会被静默跳过
    metadata
        .valueType(lifeCycle.getValueType())
        .recordType(RecordType.COMMAND)
        .valueLifeCycle(lifeCycle)
        .rejectionType("")
        .rejectionReason("")
        .recordVersion(AdminRecordMetadata.DEFAULT_RECORD_VERSION)
        .brokerVersion(AdminRecordMetadata.CURRENT_BROKER_VERSION)
        .operationReference(operationReference);
    return metadata;
  }
}
