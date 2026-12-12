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

import com.anyilanxin.orcheng.structpack.buffer.BufferWriter;

/**
 * 缓冲 {@link TimerJob} 运行期间产出的命令，并将其组装为 {@link CommandBatch}。
 *
 * <p>各重载仅为便利而设：不关心 key 的调用方可省略 key，不关心后续操作关联引用的调用方 也可将其省略。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface CommandCollector<L> {

  /** 命令未关联 key 时使用的哨兵值。 */
  long NO_KEY = -1L;

  /** 命令未关联后续操作引用时的哨兵值（两域 SBE 空值一致，均为 -1）。 */
  long NO_OPERATION_REFERENCE = -1L;

  /**
   * 追加命令，类型取自生命周期，key 使用 {@link #NO_KEY}。
   *
   * @return 命令被接受时返回 true
   */
  default boolean appendCommand(final L lifeCycle, final BufferWriter value) {
    return appendCommand(NO_KEY, lifeCycle, value);
  }

  /**
   * 以给定类型与 key 追加命令，不带后续操作关联引用。
   *
   * @return 命令被接受时返回 true
   */
  default boolean appendCommand(final long key, final L lifeCycle, final BufferWriter value) {
    return appendCommand(key, lifeCycle, value, NO_OPERATION_REFERENCE);
  }

  /**
   * 以完整指定的类型、key、生命周期、值与后续操作关联引用追加命令。
   *
   * @return 命令被接受时返回 true
   */
  boolean appendCommand(long key, L lifeCycle, BufferWriter value, long operationReference);

  /**
   * 返回给定生命周期的 key 是否已有命令在途。
   *
   * <p>调用方可据此停止重复扫描；在途记录不等于已消费，仍需保留后续重排。
   */
  boolean isPending(L lifeCycle, long key);

  /** 将已收集的命令定稿为单个批次。 */
  CommandBatch build();
}
