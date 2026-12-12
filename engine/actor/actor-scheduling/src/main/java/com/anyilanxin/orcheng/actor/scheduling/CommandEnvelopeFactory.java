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
 * 域命令信封工厂：由消费域提供命令记录元数据的构造方式，使调度框架与具体协议解耦。
 *
 * <p>每个消费域（business/admin）提供一个实现，吸收原先散在收集器里的元数据样板： valueType、recordType、lifeCycle、rejection 占位、记录与
 * broker 版本号、operationReference。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.11.1
 */
public interface CommandEnvelopeFactory<L> {

  /**
   * 构造 {@code lifeCycle} 命令记录的元数据。
   *
   * @param operationReference 后续操作的关联引用，无关联传 {@link CommandCollector#NO_OPERATION_REFERENCE}
   * @return 可写入批帧的记录元数据
   */
  BufferWriter newCommandMetadata(L lifeCycle, long operationReference);
}
