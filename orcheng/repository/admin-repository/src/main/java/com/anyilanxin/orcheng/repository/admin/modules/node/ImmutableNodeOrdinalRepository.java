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
package com.anyilanxin.orcheng.repository.admin.modules.node;

import com.anyilanxin.orcheng.protocol.admin.impl.record.command.node.NodeOrdinalMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.node.NodeOrdinalRecord;
import java.util.List;

/**
 * 节点序号只读仓储接口：节点序号注册表与元数据查询。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ImmutableNodeOrdinalRepository {

  NodeOrdinalRecord getNodeOrdinal(String memberId);

  /** 全量节点序号注册表（权威节点清单；逐行新 Record，防共享 buffer 塌缩） */
  List<NodeOrdinalRecord> getNodeOrdinals();

  NodeOrdinalMetaRecord getNodeOrdinalMeta();
}
