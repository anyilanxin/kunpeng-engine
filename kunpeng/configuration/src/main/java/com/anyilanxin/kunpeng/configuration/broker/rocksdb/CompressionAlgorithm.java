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
package com.anyilanxin.kunpeng.configuration.broker.rocksdb;

/**
 * 列族压缩算法（配置面取值）。配置模块不依赖 rocksdbjni，消费侧（rocksdb 模块）映射为 {@code org.rocksdb.CompressionType}。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public enum CompressionAlgorithm {
  /** 不压缩，读写零 CPU 代价，磁盘占用最大 */
  NO,
  /** Snappy：低 CPU 压缩/解压，压缩比中等 */
  SNAPPY,
  /** LZ4：低 CPU 压缩、极快解压，热数据默认（本地/兜底列族深层压缩） */
  LZ4,
  /** ZSTD：高压缩比、解压快，压缩 CPU 代价集中在 compaction 时一次支付，冷数据默认（全局/归档列族深层压缩、各列族底层压缩） */
  ZSTD
}
