/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.protocol.business.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.anyilanxin.orcheng.protocol.business.ValueType;
import com.anyilanxin.orcheng.protocol.business.record.command.processinstance.ProcessInstanceLifeCycle;
import com.anyilanxin.orcheng.protocol.common.LanguageType;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.Test;

/** 日志命令元数据语言字段契约：新协议版本（8）帧往返、旧版本（7）帧门控跳读回 UNSET、缺省 UNSET。 */
class RecordMetadataLanguageTest {

  @Test
  void shouldRoundTripLanguageOnCurrentProtocolFrames() {
    final RecordMetadata metadata = baseMetadata();
    metadata.language(LanguageType.ZH_TW);

    final UnsafeBuffer buffer = new UnsafeBuffer(new byte[metadata.getLength()]);
    metadata.write(buffer, 0);

    final RecordMetadata decoded = new RecordMetadata();
    decoded.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.ZH_TW, decoded.getLanguage());
    assertEquals("reason", decoded.getRejectionReason());
  }

  @Test
  void shouldReadUnsetWhenLanguageAbsent() {
    final RecordMetadata metadata = baseMetadata();

    final UnsafeBuffer buffer = new UnsafeBuffer(new byte[metadata.getLength()]);
    metadata.write(buffer, 0);

    final RecordMetadata decoded = new RecordMetadata();
    decoded.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.UNSET, decoded.getLanguage());
  }

  /**
   * 旧协议版本（7）帧：消息头版本改写为 7 模拟旧段（生成 codec 按 actingVersion 门控返回 uint8 nullValue），
   * 语言回 UNSET、其余字段不受影响。
   */
  @Test
  void shouldReadUnsetOnOldVersionFrames() {
    final RecordMetadata metadata = baseMetadata();
    metadata.language(LanguageType.EN);

    final UnsafeBuffer buffer = new UnsafeBuffer(new byte[metadata.getLength()]);
    metadata.write(buffer, 0);

    // 消息头：blockLength(2) + templateId(2) + schemaId(2) + version(2)（小端）——仅改版本槽
    buffer.putShort(6, (short) 7, java.nio.ByteOrder.LITTLE_ENDIAN);

    final RecordMetadata decoded = new RecordMetadata();
    decoded.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.UNSET, decoded.getLanguage());
    assertEquals("reason", decoded.getRejectionReason());
  }

  /** 有效 valueType/valueState 基底（wrap 解码会校验编号语义，UNKNOW 组合非法） */
  private static RecordMetadata baseMetadata() {
    final RecordMetadata metadata = new RecordMetadata();
    metadata.valueType(ValueType.PROCESS_INSTANCE).valueLifeCycle(ProcessInstanceLifeCycle.ACTIVATING);
    metadata.rejectionReason("reason");
    return metadata;
  }

  @Test
  void shouldCarryLanguageOnCopy() {
    final RecordMetadata metadata = baseMetadata();
    metadata.language(LanguageType.ZH_CN);
    assertEquals(LanguageType.ZH_CN, metadata.copy().getLanguage());

    metadata.language(LanguageType.UNSET);
    assertEquals(LanguageType.UNSET, metadata.copy().getLanguage());
  }
}
