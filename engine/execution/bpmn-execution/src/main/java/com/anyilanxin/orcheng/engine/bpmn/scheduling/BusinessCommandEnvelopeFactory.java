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
package com.anyilanxin.orcheng.engine.bpmn.scheduling;

import com.anyilanxin.orcheng.actor.scheduling.CommandEnvelopeFactory;
import com.anyilanxin.orcheng.protocol.business.ValueLifeCycle;
import com.anyilanxin.orcheng.protocol.business.impl.RecordMetadata;
import com.anyilanxin.orcheng.protocol.business.record.RecordType;
import com.anyilanxin.orcheng.structpack.buffer.BufferWriter;

/**
 * business 域的命令信封工厂：为调度命令构造业务协议的记录元数据。
 *
 * @author zxuanhong
 * @since 2026.11.1
 */
public final class BusinessCommandEnvelopeFactory
    implements CommandEnvelopeFactory<ValueLifeCycle> {

  public BusinessCommandEnvelopeFactory() {}

  @Override
  public BufferWriter newCommandMetadata(
      final ValueLifeCycle lifeCycle, final long operationReference) {
    final RecordMetadata metadata = new RecordMetadata();
    // recordType 缺省为 NULL_VAL，处理端只分发 COMMAND/COMMAND_API，缺失会被静默跳过
    metadata
        .valueType(lifeCycle.getValueType())
        .recordType(RecordType.COMMAND)
        .valueLifeCycle(lifeCycle)
        .rejectionType("")
        .rejectionReason("")
        .recordVersion(RecordMetadata.DEFAULT_RECORD_VERSION)
        .brokerVersion(RecordMetadata.CURRENT_BROKER_VERSION)
        .operationReference(operationReference);
    return metadata;
  }
}
