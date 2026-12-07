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

import com.anyilanxin.kunpeng.configuration.broker.RocksdbCfg;
import java.util.Properties;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.util.unit.DataSize;

/**
 * 单个物理列族（default/local/global/history 之一）的配置项（Spring 绑定层，父节点为 {@link
 * RocksdbCfg#getColumnFamilies()}，键为列族名）。
 *
 * <p>未配置的字段（null）在消费侧走该列族按用途的代码内默认；{@link #options} 非空时该列族整体走用户透传的 RocksDB 原生选项。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
public final class ColumnFamilyCfg {

  /** 深层（L3 及以上）压缩算法 */
  private CompressionAlgorithm compression;

  /** 底层（最后层，数据大头）压缩算法，独立于逐层压缩 */
  private CompressionAlgorithm bottommostCompression;

  /** 该列族 memtable（写缓冲）大小；未配置时按全局内存预算推导 */
  private DataSize writeBufferSize;

  /** L1 层容量基准（L2 起按 10 倍率增长） */
  private DataSize maxBytesForLevelBase;

  /** L1 及以上 compaction 目标 SST 文件大小基准（逐层倍率 2） */
  private DataSize targetFileSizeBase;

  /** 数据块大小，影响读 IOPS 与内存占用 */
  private DataSize blockSize;

  /** memtable 连续点墓碑合并为范围墓碑阈值；未配置时沿用全局键的值 */
  private Integer minTombstonesForRangeConversion;

  /** 热文件读触发 compaction 阈值；未配置时沿用全局键的值 */
  private Double readTriggeredCompactionThreshold;

  /** RocksDB 原生列族选项透传（键用下划线形式，非空即该列族整体走用户选项） */
  private Properties options;

  /** 基于当前配置构建 rocksdb 模块使用的 {@link ColumnFamilyConfiguration} */
  public ColumnFamilyConfiguration createColumnFamilyConfiguration() {
    return new ColumnFamilyConfiguration()
        .setCompression(compression)
        .setBottommostCompression(bottommostCompression)
        .setWriteBufferSize(writeBufferSize == null ? null : writeBufferSize.toBytes())
        .setMaxBytesForLevelBase(
            maxBytesForLevelBase == null ? null : maxBytesForLevelBase.toBytes())
        .setTargetFileSizeBase(targetFileSizeBase == null ? null : targetFileSizeBase.toBytes())
        .setBlockSize(blockSize == null ? null : blockSize.toBytes())
        .setMinTombstonesForRangeConversion(minTombstonesForRangeConversion)
        .setReadTriggeredCompactionThreshold(readTriggeredCompactionThreshold)
        .setOptions(options);
  }
}
