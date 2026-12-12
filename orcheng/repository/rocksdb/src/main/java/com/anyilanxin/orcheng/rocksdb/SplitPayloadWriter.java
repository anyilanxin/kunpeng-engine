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
package com.anyilanxin.orcheng.rocksdb;

import com.anyilanxin.orcheng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.orcheng.kvstore.ColumnFamilies;
import java.nio.file.Path;
import org.rocksdb.RocksDBException;

/**
 * 拆分载荷写出器：在目标目录创建全新 RocksDB，把裸 kv（带虚拟列族前缀，与拆分访问器 {@code writeKey/writeValue} 产出同构） 按 key
 * 前缀路由写入对应物理列族（local/history 各归其位，与 {@code RocksdbUtil#createCopy} 产物同构）； 关闭后目录即为可被 {@code
 * KvStore#merge} 摄入的镜像形态。
 *
 * <p>构造参数 {@code anyFamily} 取任一列族常量即可——仅作为开库参数提供全量根列族句柄与虚拟列族映射来源。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class SplitPayloadWriter<ColumnFamilyType extends ColumnFamilies>
    implements AutoCloseable {
  private final RocksdbTransactionDb<ColumnFamilyType> db;

  public SplitPayloadWriter(final Path path, final ColumnFamilyType anyFamily) {
    db =
        new DefaultRocksdbFactory<ColumnFamilyType>()
            .createDb(path.toString(), null, 0, new RocksdbConfiguration(), anyFamily);
  }

  /** 写入一条裸 kv（物理列族按 key 前缀路由懒建；WAL 落盘，close 后读侧开库可见） */
  public void write(final byte[] key, final byte[] value) {
    try {
      db.getRocksdb().put(db.columnFamilyHandleOfKey(key), key, value);
    } catch (final RocksDBException e) {
      throw new RuntimeException("Failed to write split payload kv", e);
    }
  }

  @Override
  public void close() {
    try {
      db.close();
    } catch (final Exception e) {
      throw new RuntimeException("Failed to close split payload db", e);
    }
  }
}
