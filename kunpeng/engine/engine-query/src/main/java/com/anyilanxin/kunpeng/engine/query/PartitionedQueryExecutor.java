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
package com.anyilanxin.kunpeng.engine.query;

import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * 分区查询执行面 SPI（由持有分区的 broker 侧实现）：把读函数提交到目标分区 actor 线程串行执行—— 与引擎写、分区角色转换同 actor
 * 串行，仓储复用缓冲零并发竞争。查询模块不反向依赖 broker（分区归属、transition 链与仓储缓存都是 broker 的内部事实）。
 *
 * <p>契约：分区不归本节点、尚未完成启动、库未打开（非活跃）等前置不满足直接抛 {@link IllegalStateException}（回包 500）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface PartitionedQueryExecutor {

  /**
   * 在目标分区 actor 线程上执行只读查询。
   *
   * @param partitionId 目标分区（必须归本节点）
   * @param reader 读函数（在分区 actor 线程执行，接收该分区仓储）
   * @return 查询结果 future（读失败时异常完成）
   */
  <R> CompletableFuture<R> onPartition(int partitionId, Function<BusinessRepository, R> reader);
}
