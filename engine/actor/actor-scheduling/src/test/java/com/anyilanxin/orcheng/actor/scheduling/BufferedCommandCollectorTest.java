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
package com.anyilanxin.orcheng.actor.scheduling;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anyilanxin.orcheng.actor.scheduling.cache.BoundedPendingCommandRegistry;
import com.anyilanxin.orcheng.eventlog.serialize.BatchFrame;
import com.anyilanxin.orcheng.eventlog.serialize.BatchFrameDecoder;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.Test;

/** 调度命令收集的序列化次数、快照所有权与 EL 批帧往返测试。 */
class BufferedCommandCollectorTest {

  @Test
  void shouldSnapshotOnceAndPreserveSnapshotThroughBatchFrame() {
    final var value = TestDomain.value(42L);
    final var registry =
        BoundedPendingCommandRegistry.<TestDomain.LifeCycle>forIntents(
            lifeCycle -> ignored -> {}, TestDomain.LifeCycle.TRIGGER);
    final var collector =
        new BufferedCommandCollector<>(
            TestDomain.ENVELOPE_FACTORY, (count, bytes) -> true, registry.stage());

    assertTrue(collector.appendCommand(42, TestDomain.LifeCycle.TRIGGER, value));
    assertEquals(1, value.writes(), "入批时只序列化一次");

    final var entries = collector.build().entries();
    // 收集完成后、EL 组帧前改写源内容，验证批内快照不依赖源缓冲
    value.rewrite(999L);
    final int frameLength = BatchFrame.calculateLength(1, -1, 1_000, entries);
    final var frame = new UnsafeBuffer(new byte[frameLength]);
    final int written = BatchFrame.serialize(frame, 0, 1, -1, 1_000, entries);
    assertEquals(frameLength, written);
    assertEquals(1, value.writes(), "EL 组帧直接拷贝快照字节，不再编码记录");

    final var decoder = new BatchFrameDecoder().wrap(frame);
    assertTrue(decoder.nextEntry());
    assertEquals(42, decoder.entryKey());
    assertEquals(42L, frame.getLong(decoder.entryValueOffset()), "解码出的值是入批时刻的快照");
    assertFalse(decoder.nextEntry());
  }
}
