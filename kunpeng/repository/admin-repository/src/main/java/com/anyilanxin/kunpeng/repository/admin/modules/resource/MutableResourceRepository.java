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
package com.anyilanxin.kunpeng.repository.admin.modules.resource;

import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.PartitionResourceMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.PartitionResourceRecord;

/**
 * resource 域可写仓储接口：节点序号/分区资源标识符与元数据的写入。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface MutableResourceRepository extends ImmutableResourceRepository {
  void save(NodeOrdinalMetaRecord record);

  void update(NodeOrdinalMetaRecord record);

  void applied(NodeOrdinalRecord record);

  void save(PartitionResourceMetaRecord record);

  void update(PartitionResourceMetaRecord record);

  void applied(PartitionResourceRecord record);

  void transferred(PartitionResourceRecord record);

  /** 移除分区已被转移出去的代理资源标识，分区记录保留（区别于整分区转移的 {@link #transferred}） */
  void transferredRemove(PartitionResourceRecord record);
}
