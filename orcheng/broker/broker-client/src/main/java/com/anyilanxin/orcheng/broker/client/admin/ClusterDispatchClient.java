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
package com.anyilanxin.orcheng.broker.client.admin;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;

/**
 * 集群调度客户端：聚合管理面与业务面调度请求能力。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ClusterDispatchClient extends AdminDispatchClient, BusinessDispatchClient {
  ActorFuture<Void> start();

  ActorFuture<Void> stop();
}
