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

import java.util.Properties;

/**
 * 单个物理列族（default/local/global/history 之一）的独立配置。
 *
 * <p>所有字段 {@code null} 表示未配置：字段级覆盖走该列族按用途的代码内默认；{@link #options} 非空时该列族整体走用户透传的原生选项（其余字段对 RocksDB
 * 不生效）。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
public final class ColumnFamilyConfiguration {

  /**
   * 深层（L3 及以上）压缩算法。按用途默认：global/history 为 ZSTD（冷数据压缩比优先），local/default 为 LZ4（热数据低 CPU 优先）。L0/L1/L2
   * 层不压缩（现行为）。
   */
  private CompressionAlgorithm compression;

  /** 底层（最后层，数据大头）压缩算法，独立于逐层压缩。默认 ZSTD：底层几乎只写不重写，压缩 CPU 代价在 compaction 时一次支付，压缩比收益最大。 */
  private CompressionAlgorithm bottommostCompression;

  /**
   * 该列族 memtable（写缓冲）大小，字节。未配置时按全局内存预算推导（预算扣除 block cache 后均分给 max-write-buffer-number 个
   * memtable，现状口径）。
   */
  private Long writeBufferSize;

  /** L1 层容量基准（字节），L2 起按 10 倍率增长。按用途默认见列族消费侧。 */
  private Long maxBytesForLevelBase;

  /** L1 及以上 compaction 目标 SST 文件大小基准（字节），逐层倍率 2。按用途默认见列族消费侧。 */
  private Long targetFileSizeBase;

  /** 数据块大小（字节），影响读 IOPS 与内存占用。默认 32KB。 */
  private Long blockSize;

  /**
   * memtable 连续 N 个点墓碑合并为范围墓碑的阈值。未配置时沿用全局键 {@code
   * broker.rocksdb.min-tombstones-for-range-conversion} 的值。
   */
  private Integer minTombstonesForRangeConversion;

  /**
   * 热文件读触发 compaction 阈值。未配置时沿用全局键 {@code broker.rocksdb.read-triggered-compaction-threshold} 的值。
   */
  private Double readTriggeredCompactionThreshold;

  /** RocksDB 原生列族选项透传（键用下划线形式）。非空时该列族整体走用户选项（与整库透传同语义，但作用域仅本列族）， 上述程序化调优对本列族全部让位；块缓存仍全库共享。 */
  private Properties options;

  public CompressionAlgorithm getCompression() {
    return compression;
  }

  public ColumnFamilyConfiguration setCompression(final CompressionAlgorithm compression) {
    this.compression = compression;
    return this;
  }

  public CompressionAlgorithm getBottommostCompression() {
    return bottommostCompression;
  }

  public ColumnFamilyConfiguration setBottommostCompression(
      final CompressionAlgorithm bottommostCompression) {
    this.bottommostCompression = bottommostCompression;
    return this;
  }

  public Long getWriteBufferSize() {
    return writeBufferSize;
  }

  public ColumnFamilyConfiguration setWriteBufferSize(final Long writeBufferSize) {
    this.writeBufferSize = writeBufferSize;
    return this;
  }

  public Long getMaxBytesForLevelBase() {
    return maxBytesForLevelBase;
  }

  public ColumnFamilyConfiguration setMaxBytesForLevelBase(final Long maxBytesForLevelBase) {
    this.maxBytesForLevelBase = maxBytesForLevelBase;
    return this;
  }

  public Long getTargetFileSizeBase() {
    return targetFileSizeBase;
  }

  public ColumnFamilyConfiguration setTargetFileSizeBase(final Long targetFileSizeBase) {
    this.targetFileSizeBase = targetFileSizeBase;
    return this;
  }

  public Long getBlockSize() {
    return blockSize;
  }

  public ColumnFamilyConfiguration setBlockSize(final Long blockSize) {
    this.blockSize = blockSize;
    return this;
  }

  public Integer getMinTombstonesForRangeConversion() {
    return minTombstonesForRangeConversion;
  }

  public ColumnFamilyConfiguration setMinTombstonesForRangeConversion(
      final Integer minTombstonesForRangeConversion) {
    this.minTombstonesForRangeConversion = minTombstonesForRangeConversion;
    return this;
  }

  public Double getReadTriggeredCompactionThreshold() {
    return readTriggeredCompactionThreshold;
  }

  public ColumnFamilyConfiguration setReadTriggeredCompactionThreshold(
      final Double readTriggeredCompactionThreshold) {
    this.readTriggeredCompactionThreshold = readTriggeredCompactionThreshold;
    return this;
  }

  public Properties getOptions() {
    return options;
  }

  public ColumnFamilyConfiguration setOptions(final Properties options) {
    this.options = options;
    return this;
  }
}
