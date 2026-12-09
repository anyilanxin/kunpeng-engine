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
package com.anyilanxin.kunpeng.actor.scheduling;

import com.anyilanxin.kunpeng.structpack.buffer.BufferWriter;
import java.util.concurrent.atomic.AtomicInteger;
import org.agrona.MutableDirectBuffer;
import org.agrona.concurrent.UnsafeBuffer;

/**
 * 测试域：最小 lifeCycle 枚举、固定字节信封工厂与可计数写入的假命令值，替代真实 business/admin 协议绑定。
 *
 * @author zxuanhong
 * @since 2026.11.1
 */
final class TestDomain {

  private TestDomain() {}

  enum LifeCycle {
    TRIGGER,
    CREATING
  }

  static final CommandEnvelopeFactory<LifeCycle> ENVELOPE_FACTORY =
      (lifeCycle, operationReference) -> metadata();

  /** 固定 8 字节元数据（内容对框架不透明）。 */
  static FixedBytes metadata() {
    return new FixedBytes(0x4D45544144415441L);
  }

  /** 以 {@code payload} 为 8 字节内容的可计数命令值。 */
  static CountingValue value(final long payload) {
    return new CountingValue(payload);
  }

  /** 固定字节快照。 */
  static final class FixedBytes implements BufferWriter {
    private final UnsafeBuffer bytes;

    FixedBytes(final long payload) {
      bytes = new UnsafeBuffer(new byte[8]);
      bytes.putLong(0, payload);
    }

    @Override
    public int getLength() {
      return bytes.capacity();
    }

    @Override
    public void write(final MutableDirectBuffer buffer, final int offset) {
      buffer.putBytes(offset, bytes, 0, bytes.capacity());
    }
  }

  /** 记录 write 次数的命令值：入批只序列化一次的回归锚点；内容可改写以验证快照独立性。 */
  static final class CountingValue implements BufferWriter {
    private final UnsafeBuffer bytes = new UnsafeBuffer(new byte[8]);
    private final AtomicInteger writes = new AtomicInteger();

    CountingValue(final long payload) {
      bytes.putLong(0, payload);
    }

    int writes() {
      return writes.get();
    }

    void rewrite(final long payload) {
      bytes.putLong(0, payload);
    }

    @Override
    public int getLength() {
      return bytes.capacity();
    }

    @Override
    public void write(final MutableDirectBuffer buffer, final int offset) {
      writes.incrementAndGet();
      buffer.putBytes(offset, bytes, 0, bytes.capacity());
    }
  }
}
