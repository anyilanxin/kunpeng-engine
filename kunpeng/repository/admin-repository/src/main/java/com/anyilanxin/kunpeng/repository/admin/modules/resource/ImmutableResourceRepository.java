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
import java.util.List;

/**
 * resource 域只读仓储接口：节点序号/分区资源标识符与元数据查询。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ImmutableResourceRepository {

  NodeOrdinalRecord getNodeOrdinal(String memberId);

  /** 全量节点序号注册表（权威节点清单；逐行新 Record，防共享 buffer 塌缩） */
  List<NodeOrdinalRecord> getNodeOrdinals();

  NodeOrdinalMetaRecord getNodeOrdinalMeta();

  PartitionResourceRecord getPartitionResource(String partitionGroup, int partitionId);

  List<PartitionResourceRecord> getPartitionResources();

  List<PartitionResourceRecord> getPartitionProxiedResources();

  PartitionResourceMetaRecord getPartitionResourceMeta();
}
