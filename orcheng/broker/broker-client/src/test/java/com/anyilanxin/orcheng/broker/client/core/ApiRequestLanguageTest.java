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
package com.anyilanxin.orcheng.broker.client.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.anyilanxin.orcheng.protocol.common.LanguageType;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.Test;

/** 统一传输帧 ApiRequest 语言字段契约：编码往返、缺省 UNSET、复用重置。 */
class ApiRequestLanguageTest {

  @Test
  void shouldRoundTripLanguage() {
    final ApiRequestWriterImpl writer = new ApiRequestWriterImpl();
    writer.key(1).requestType(2).valueType(9).lifeCycle(1).language(LanguageType.ZH_CN);

    final UnsafeBuffer buffer = new UnsafeBuffer(new byte[writer.getLength()]);
    writer.write(buffer, 0);

    final ApiRequestReaderImpl reader = new ApiRequestReaderImpl();
    reader.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.ZH_CN, reader.language());
  }

  @Test
  void shouldDefaultToUnsetWhenLanguageAbsent() {
    final ApiRequestWriterImpl writer = new ApiRequestWriterImpl();
    writer.key(1).requestType(2).valueType(9).lifeCycle(1);

    final UnsafeBuffer buffer = new UnsafeBuffer(new byte[writer.getLength()]);
    writer.write(buffer, 0);

    final ApiRequestReaderImpl reader = new ApiRequestReaderImpl();
    reader.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.UNSET, reader.language());
  }

  @Test
  void shouldResetLanguageBetweenWrites() {
    final ApiRequestWriterImpl writer = new ApiRequestWriterImpl();
    writer.key(1).requestType(2).valueType(9).lifeCycle(1).language(LanguageType.EN);

    UnsafeBuffer buffer = new UnsafeBuffer(new byte[writer.getLength()]);
    writer.write(buffer, 0);
    ApiRequestReaderImpl reader = new ApiRequestReaderImpl();
    reader.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.EN, reader.language());

    writer.reset().key(1).requestType(2).valueType(9).lifeCycle(1);
    buffer = new UnsafeBuffer(new byte[writer.getLength()]);
    writer.write(buffer, 0);
    reader = new ApiRequestReaderImpl();
    reader.wrap(buffer, 0, buffer.capacity());
    assertEquals(LanguageType.UNSET, reader.language());
  }
}
