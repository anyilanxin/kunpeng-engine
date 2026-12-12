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
package com.anyilanxin.orcheng.broker.bootstrap.step.idgenerator;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;

/**
 * 节点 ID 生成服务：为 broker 分配唯一节点 ID。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface NodeIdGeneratorService {
  long nextId();

  /** 停止服务：注销成员监听与消息处理器，与 start 对称 */
  ActorFuture<Void> stop();
}
