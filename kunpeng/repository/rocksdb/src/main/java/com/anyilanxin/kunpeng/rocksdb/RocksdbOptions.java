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
package com.anyilanxin.kunpeng.rocksdb;

import com.anyilanxin.kunpeng.kvstore.PredefinedColumnFamily;
import java.util.Map;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.DBOptions;
import org.rocksdb.ReadOptions;
import org.rocksdb.WriteOptions;

/**
 * RocksDB 的数据库选项与 column family 选项是相互独立的，可根据自身配置进行调整。由于各选项 对象都需要单独关闭，该 record 便于在本模块内统一传递这些配置。
 *
 * <p>每个物理列族（default/local/global/history）的选项独立构建：代码内按列族用途给默认调优（压缩算法、 compaction 形状等），用户可经 {@code
 * broker.rocksdb.column-families.<name>} 逐列族覆盖。
 *
 * @param dbOptions 打开 RocksDB 数据库所用的数据库选项
 * @param cfOptions 打开 RocksDB 数据库所用的 column family 选项，按 {@link PredefinedColumnFamily#getFamily()}
 *     为键，仅包含上层声明使用的实体列族（default 恒有）
 * @param reverseReadOptions 逆序迭代专用读选项（total order seek）：反向扫描的定位键（虚拟列族号+1 上界、 游标严格前驱）与目标前缀不同，prefix
 *     模式（前缀布隆短路 + PrefixSameAsStart）会误判为空
 * @author zxuanhong
 * @since 2026.9.0
 */
public record RocksdbOptions(
    DBOptions dbOptions,
    Map<Integer, ColumnFamilyOptions> cfOptions,
    WriteOptions writeOptions,
    ReadOptions prefixReadOptions,
    ReadOptions defaultReadOptions,
    ReadOptions reverseReadOptions) {}
