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
package com.anyilanxin.kunpeng.cluster.dispatch.command.resource.node.processor;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.kunpeng.cluster.dispatch.api.ClusterDispatchClient;
import com.anyilanxin.kunpeng.cluster.dispatch.command.resource.node.AbstractNodeOrdinalProcessor;
import com.anyilanxin.kunpeng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalMetaLifeCycle;
import com.anyilanxin.kunpeng.repository.admin.AdminImmutableRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.ImmutableResourceRepository;

/**
 * 节点序号应用命令处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class NodeOrdinalApplyingProcessor extends AbstractNodeOrdinalProcessor {
  protected final LogEventWriter writer;
  private final ImmutableResourceRepository repositoryResource;
  private final ClusterDispatchClient dispatchClient;

  public NodeOrdinalApplyingProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
    dispatchClient = writer.getDispatchClient();
    final AdminImmutableRepository repository = writer.getRepository();
    repositoryResource = repository.resourceRepository();
  }

  @Override
  public void processRecord(final AdminLogRecord<NodeOrdinalRecord> record) {
    final NodeOrdinalRecord value = record.getValue();
    final NodeOrdinalRecord nodeOrdinal = repositoryResource.getNodeOrdinal(value.getMemberId());
    if (nodeOrdinal == null) {
      final NodeOrdinalMetaRecord nodeOrdinalMeta = repositoryResource.getNodeOrdinalMeta();
      final int maxNodeOrdinal = nodeOrdinalMeta.getMaxNodeOrdinal();
      value.setNodeOrdinal(maxNodeOrdinal + 1);
      nodeOrdinalMeta.setMaxNodeOrdinal(maxNodeOrdinal + 1);
      writer.addEvent(-1, NodeOrdinalMetaLifeCycle.UPDATED, record.getRequestId(), nodeOrdinalMeta);
      writer.addEvent(-1, NodeOrdinalLifeCycle.APPLIED, record.getRequestId(), value);
      dispatchClient.send(MemberId.from(value.getMemberId()), value.getNodeOrdinal());
    }
  }

  @Override
  public NodeOrdinalLifeCycle valueLifeCycle() {
    return NodeOrdinalLifeCycle.APPLYING;
  }
}
