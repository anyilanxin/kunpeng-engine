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
package com.anyilanxin.orcheng.cluster.dispatch.command.partition.processor;

import com.anyilanxin.orcheng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.orcheng.cluster.dispatch.api.ClusterDispatchClient;
import com.anyilanxin.orcheng.cluster.dispatch.command.partition.AbstractPartitionResourceProcessor;
import com.anyilanxin.orcheng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceMetaLifeCycle;
import com.anyilanxin.orcheng.repository.admin.AdminImmutableRepository;
import com.anyilanxin.orcheng.repository.admin.modules.partition.ImmutablePartitionResourceRepository;

/**
 * 分区资源应用命令处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class PartitionResourceApplyingProcessor extends AbstractPartitionResourceProcessor {
  protected final LogEventWriter writer;
  private final ImmutablePartitionResourceRepository partitionResourceRepository;
  private final ClusterDispatchClient dispatchClient;

  public PartitionResourceApplyingProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
    dispatchClient = writer.getDispatchClient();
    final AdminImmutableRepository repository = writer.getRepository();
    partitionResourceRepository = repository.partitionResourceRepository();
  }

  @Override
  public void processRecord(final AdminLogRecord<PartitionResourceRecord> record) {
    final PartitionResourceRecord value = record.getValue();
    final PartitionResourceRecord partitionResource =
        partitionResourceRepository.getPartitionResource(
            value.getPartitionGroup(), value.getPartitionId());
    if (partitionResource == null) {
      final PartitionResourceMetaRecord partitionResourceMeta =
          partitionResourceRepository.getPartitionResourceMeta();
      final int maxPartitionResourceId = partitionResourceMeta.getMaxPartitionResourceId();
      value.setResourceId(maxPartitionResourceId + 1);
      partitionResourceMeta.setMaxPartitionResourceId(maxPartitionResourceId + 1);
      writer.addEvent(
          -1, PartitionResourceMetaLifeCycle.UPDATED, record.getRequestId(), partitionResourceMeta);
      writer.addEvent(-1, PartitionResourceLifeCycle.APPLIED, record.getRequestId(), value);
    }
  }

  @Override
  public PartitionResourceLifeCycle valueLifeCycle() {
    return PartitionResourceLifeCycle.APPLYING;
  }
}
