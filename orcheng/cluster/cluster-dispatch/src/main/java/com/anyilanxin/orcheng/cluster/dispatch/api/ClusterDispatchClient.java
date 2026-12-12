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
package com.anyilanxin.orcheng.cluster.dispatch.api;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.PartitionExecutionAckRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionRecordValue;

/**
 * 集群调度客户端：对外发起调度计划创建、取消与查询的入口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ClusterDispatchClient {
  ActorFuture<Void> send(final PartitionExecutionRecordValue recordValue, final byte[] encode);

  ActorFuture<Void> send(final MemberId memberId, final int nodeUniqueId);

  ActorFuture<Void> ack(final PartitionExecutionAckRecord data);
}
