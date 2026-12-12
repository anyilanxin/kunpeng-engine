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
import com.anyilanxin.orcheng.utils.Either;

/**
 * 将命令缓冲进 {@link HeapCommandBatch}、并针对 {@link PendingCommandRegistry.Staging} 会话去重的 {@link
 * CommandCollector}。
 *
 * <p>去重是短路语义：同一 {@code lifeCycle} 与 key 的命令若已在途，则静默接受、 不触碰批次，调用方可将其视为空操作追加。通过去重的命令经 {@link
 * CommandEnvelopeFactory} 构造元数据后随值一起入批，并登记到暂存会话； 暂存会话仅在其属主调用 {@link
 * PendingCommandRegistry.Staging#commit()} 时才合并进主 注册表。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class BufferedCommandCollector<L> implements CommandCollector<L> {

  private final CommandEnvelopeFactory<L> envelopeFactory;
  private final HeapCommandBatch batch;
  private final PendingCommandRegistry.Staging<L> staged;

  /**
   * 创建向新批次缓冲、并经 {@code staged} 去重的收集器。
   *
   * @param envelopeFactory 命令记录元数据的域工厂
   * @param capacityProbe 每次追加与大小估算都会征询的容量探针
   * @param staged 记录已接受命令 key 的暂存会话
   */
  public BufferedCommandCollector(
      final CommandEnvelopeFactory<L> envelopeFactory,
      final CommandBatch.CapacityProbe capacityProbe,
      final PendingCommandRegistry.Staging<L> staged) {
    this.envelopeFactory = envelopeFactory;
    batch = new HeapCommandBatch(capacityProbe);
    this.staged = staged;
  }

  @Override
  public boolean appendCommand(
      final long key, final L lifeCycle, final BufferWriter value, final long operationReference) {
    if (isPending(lifeCycle, key)) {
      return true;
    }

    final Either<RuntimeException, Void> appended =
        batch.append(
            key, -1, envelopeFactory.newCommandMetadata(lifeCycle, operationReference), value);
    appended.ifRight(ignored -> staged.add(lifeCycle, key));
    return appended.isRight();
  }

  @Override
  public boolean isPending(final L lifeCycle, final long key) {
    return staged.contains(lifeCycle, key);
  }

  @Override
  public CommandBatch build() {
    return batch;
  }
}
