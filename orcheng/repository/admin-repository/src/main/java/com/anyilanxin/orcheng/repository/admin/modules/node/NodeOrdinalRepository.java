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

import com.anyilanxin.orcheng.kvstore.ColumnFamily;
import com.anyilanxin.orcheng.kvstore.KvStore;
import com.anyilanxin.orcheng.kvstore.TransactionContext;
import com.anyilanxin.orcheng.kvstore.types.IntType;
import com.anyilanxin.orcheng.kvstore.types.StringType;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.node.NodeOrdinalMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.node.NodeOrdinalRecord;
import com.anyilanxin.orcheng.repository.admin.AdminRepositoryColumnFamilies;
import com.anyilanxin.orcheng.repository.admin.modules.node.record.NodeOrdinalEntity;
import com.anyilanxin.orcheng.repository.admin.modules.node.record.NodeOrdinalMetaEntity;
import java.util.ArrayList;
import java.util.List;

/**
 * 节点序号注册表仓储实现。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class NodeOrdinalRepository implements MutableNodeOrdinalRepository {
  private static final int NODE_ORDINAL_META_KEY = 1;
  private final IntType nodeOrdinalMetaDbKey;
  private final NodeOrdinalMetaEntity nodeOrdinalMetaValueType;
  private final NodeOrdinalMetaRecord nodeOrdinalMetaBuffer;
  private final ColumnFamily<IntType, NodeOrdinalMetaEntity> nodeOrdinalMetaColumnFamily;

  private final StringType nodeOrdinalDbKey;
  private final NodeOrdinalEntity nodeOrdinalValueType;
  private final NodeOrdinalRecord nodeOrdinalBuffer;
  private final ColumnFamily<StringType, NodeOrdinalEntity> nodeOrdinalColumnFamily;

  public NodeOrdinalRepository(
      final KvStore<AdminRepositoryColumnFamilies> db, final TransactionContext transaction) {
    nodeOrdinalMetaDbKey = new IntType();
    nodeOrdinalMetaDbKey.wrapInt(NODE_ORDINAL_META_KEY);
    nodeOrdinalMetaValueType = new NodeOrdinalMetaEntity();
    nodeOrdinalMetaBuffer = new NodeOrdinalMetaRecord();
    nodeOrdinalMetaColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.NODE_ORDINAL_META,
            transaction,
            nodeOrdinalMetaDbKey,
            nodeOrdinalMetaValueType);

    nodeOrdinalDbKey = new StringType();
    nodeOrdinalValueType = new NodeOrdinalEntity();
    nodeOrdinalBuffer = new NodeOrdinalRecord();
    nodeOrdinalColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.NODE_ORDINAL,
            transaction,
            nodeOrdinalDbKey,
            nodeOrdinalValueType);
  }

  @Override
  public void save(final NodeOrdinalMetaRecord record) {
    nodeOrdinalMetaValueType.wrap(record);
    nodeOrdinalMetaColumnFamily.put(nodeOrdinalMetaDbKey, nodeOrdinalMetaValueType);
  }

  @Override
  public void update(final NodeOrdinalMetaRecord record) {
    nodeOrdinalMetaValueType.wrap(record);
    nodeOrdinalMetaColumnFamily.put(nodeOrdinalMetaDbKey, nodeOrdinalMetaValueType);
  }

  @Override
  public void applied(final NodeOrdinalRecord record) {
    nodeOrdinalDbKey.wrapString(record.getMemberId());
    nodeOrdinalValueType.wrap(record);
    nodeOrdinalColumnFamily.put(nodeOrdinalDbKey, nodeOrdinalValueType);
  }

  @Override
  public NodeOrdinalRecord getNodeOrdinal(final String memberId) {
    nodeOrdinalDbKey.wrapString(memberId);
    if (nodeOrdinalColumnFamily.get(nodeOrdinalDbKey) != null) {
      return nodeOrdinalValueType.unwrap(nodeOrdinalBuffer);
    }
    return null;
  }

  @Override
  public List<NodeOrdinalRecord> getNodeOrdinals() {
    final List<NodeOrdinalRecord> result = new ArrayList<>();
    nodeOrdinalColumnFamily.forEach(
        _ -> result.add(nodeOrdinalValueType.unwrap(new NodeOrdinalRecord())));
    return result;
  }

  @Override
  public NodeOrdinalMetaRecord getNodeOrdinalMeta() {
    if (nodeOrdinalMetaColumnFamily.get(nodeOrdinalMetaDbKey) != null) {
      return nodeOrdinalMetaValueType.unwrap(nodeOrdinalMetaBuffer);
    }
    return null;
  }
}
