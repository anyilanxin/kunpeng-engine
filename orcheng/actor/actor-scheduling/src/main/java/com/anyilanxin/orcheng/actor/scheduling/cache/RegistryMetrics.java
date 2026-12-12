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
package com.anyilanxin.orcheng.actor.scheduling.cache;

import java.util.function.IntConsumer;

/**
 * 为有界待发命令注册表提供按 lifeCycle 划分的大小上报器。
 *
 * <p>每个上报器是一个 {@link IntConsumer}，注册表在每次变更后以当前大小调用它，指标实现 借此将这些回调转化为实时
 * gauge。带指标名与标签的实现由各消费域提供，指标名以字面量声明，便于面板覆盖检查发现。
 *
 * @param <L> 命令生命周期类型（在途去重的命名空间）
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface RegistryMetrics<L> {

  /** 返回 {@code lifeCycle} 的注册表应以自身大小调用的消费者。 */
  IntConsumer forLifeCycle(L lifeCycle);
}
