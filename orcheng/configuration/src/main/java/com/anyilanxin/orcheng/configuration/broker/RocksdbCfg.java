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
package com.anyilanxin.orcheng.configuration.broker;

import com.anyilanxin.orcheng.configuration.broker.rocksdb.AccessMetricsConfiguration;
import com.anyilanxin.orcheng.configuration.broker.rocksdb.ColumnFamilyCfg;
import com.anyilanxin.orcheng.configuration.broker.rocksdb.ColumnFamilyConfiguration;
import com.anyilanxin.orcheng.configuration.broker.rocksdb.KeyCommonPrefixOptimization;
import com.anyilanxin.orcheng.configuration.broker.rocksdb.RocksdbConfiguration;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import org.springframework.util.unit.DataSize;

/**
 * Broker 的 RocksDB 存储配置项，聚合每列族配置、内存与后台线程等参数。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Getter
@Setter
@ToString
@EqualsAndHashCode
public final class RocksdbCfg implements ConfigurationEntry {

  /** 每物理列族独立配置段（键为 default/local/global/history）。未配置的列族走该列族按用途的代码内默认调优。 */
  private Map<String, ColumnFamilyCfg> columnFamilies;

  private boolean enableStatistics = RocksdbConfiguration.DEFAULT_STATISTICS_ENABLED;
  private AccessMetricsConfiguration.Kind accessMetrics = AccessMetricsConfiguration.Kind.NONE;
  private DataSize memoryLimit = DataSize.ofBytes(RocksdbConfiguration.DEFAULT_MEMORY_LIMIT);
  private int maxOpenFiles = RocksdbConfiguration.DEFAULT_UNLIMITED_MAX_OPEN_FILES;
  private int maxWriteBufferNumber = RocksdbConfiguration.DEFAULT_MAX_WRITE_BUFFER_NUMBER;
  private int minWriteBufferNumberToMerge =
      RocksdbConfiguration.DEFAULT_MIN_WRITE_BUFFER_NUMBER_TO_MERGE;
  private int ioRateBytesPerSecond = RocksdbConfiguration.DEFAULT_IO_RATE_BYTES_PER_SECOND;
  private boolean disableWal = RocksdbConfiguration.DEFAULT_WAL_DISABLED;
  private boolean enableSstPartitioning = RocksdbConfiguration.DEFAULT_SST_PARTITIONING_ENABLED;
  private ConsistencyCheckCfg consistencyChecks = new ConsistencyCheckCfg();

  /**
   * RocksDB 后台任务数上限（flush + compaction 线程）。默认 {@code 0}，表示通过 {@link
   * RocksdbConfiguration#adaptiveMaxBackgroundJobs()} 按 CPU 自适应，通常为 {@code max(4, 核数/2)}。
   *
   * <p>当 RocksDB 需要与其他 CPU 消耗方（JVM GC、gRPC Netty 事件循环、Actor 调度器、集群消息）共享主机时，应显式设置为正值。例如在 4
   * 核小虚拟机上，扣除其余组件后自适应默认的 2 个后台任务可能已经偏多，此时应显式设置以预留余量。
   */
  private int maxBackgroundJobs = RocksdbConfiguration.ADAPTIVE_MAX_BACKGROUND_JOBS;

  /**
   * LRU block cache 的分片位数。缓存会被拆分为 {@code 2^bits} 个分片以降低锁竞争。默认 {@code 8}（256 个分片）在 2GB
   * 以内的缓存下都适用；缓存非常大或并发读很高时调大，缓存很小时调小以避免分片本身的开销。
   */
  private int blockCacheShardBits = RocksdbConfiguration.DEFAULT_BLOCK_CACHE_SHARD_BITS;

  /**
   * {@link #memoryLimit} 中分配给 block cache 的比例（其余给 memtable）。默认 {@code 1.0/3.0}（约 0.333），与 RocksDB
   * 官方建议一致。读多写少的场景可向 {@code 0.5} 调高；写多读少、memtable 预算更重要的场景可向 {@code 0.2} 调低。
   */
  private double blockCacheMemoryRatio = RocksdbConfiguration.DEFAULT_BLOCK_CACHE_MEMORY_RATIO;

  /** 开启后 RocksDB 在迭代器/列族句柄销毁、开库清理过期文件等处不做前台同步删除，改为后台调度，抹平单线程分区 actor 的 偶发磁盘 IO 卡顿。默认开启（引擎最优值）。 */
  private boolean avoidUnnecessaryBlockingIo =
      RocksdbConfiguration.DEFAULT_AVOID_UNNECESSARY_BLOCKING_IO;

  /**
   * 开启后 SST 基础校验挪到开库后台执行，大库开库耗时可显著缩短；代价是校验错误以后台错误（kAsyncFileOpen）而非开库失败暴露。 与 {@link
   * #readIoExecutorThreads} 搭配。默认开启（引擎最优值）。
   */
  private boolean openFilesAsync = RocksdbConfiguration.DEFAULT_OPEN_FILES_ASYNC;

  /**
   * 共享文件系统读 I/O 执行器线程数上限（开库期间异步读并行度，进程级只增不减）。0（默认）= 自适应，取与后台任务数同量级的 CPU 自适应值；正值显式覆盖。RocksDB 11.8.1
   * 起可用，Linux io_uring 承载收益最大。
   */
  private int readIoExecutorThreads = RocksdbConfiguration.ADAPTIVE_READ_IO_EXECUTOR_THREADS;

  /**
   * memtable 连续 N 个点墓碑合并为范围墓碑的阈值，删除密集列族（job/deadline 索引）的前缀扫描可整段跳过墓碑串。 默认 8（启用条件已核对：前缀读经
   * prefixSameAsStart 界定落在官方启用区、事务模式不在排除清单）。
   */
  private int minTombstonesForRangeConversion =
      RocksdbConfiguration.DEFAULT_MIN_TOMBSTONES_FOR_RANGE_CONVERSION;

  /**
   * 读触发 compaction 阈值：热 SST 文件（读频次超过阈值）标记待合并，降读放大。默认 0.01（RocksDB 官方推荐起点，按本引擎 32KB block 的
   * break-even 推导处于保守侧）。
   */
  private double readTriggeredCompactionThreshold =
      RocksdbConfiguration.DEFAULT_READ_TRIGGERED_COMPACTION_THRESHOLD;

  /**
   * Block-based table 的 format version（全局键，作用于全部列族新 SST）。默认 8：公共 key 前缀只存一次，块更小、 block cache
   * 更省、Seek 更快——本引擎键高度前缀化正中收益区。<b>注意</b>：fv8 的 SST 仅 RocksDB 11.10+ 可读，回退 rocksdbjni 前需降回并全量压实。
   */
  private int formatVersion = RocksdbConfiguration.DEFAULT_FORMAT_VERSION;

  /** 公共 key 前缀存储档位：DISABLED | IF_FAST_SEEK | ENABLED。默认 IF_FAST_SEEK（kHashSearch 满足快速 seek 条件）。 */
  private KeyCommonPrefixOptimization keyCommonPrefixOptimization =
      RocksdbConfiguration.DEFAULT_KEY_COMMON_PREFIX_OPTIMIZATION;

  /** OPTIONS 文件号经 MANIFEST 提交，崩溃后忽略未提交的新 OPTIONS（消除崩溃后配置不一致故障）。默认开启（引擎最优值）。 */
  private boolean trackOptionsFileNumberInManifest =
      RocksdbConfiguration.DEFAULT_TRACK_OPTIONS_FILE_NUMBER_IN_MANIFEST;

  /** 周期 compaction 多库错峰窗口百分比（0~100）。默认 0（禁用）。单机多分区库的周期 compaction 同时触发形成 IO 惊群时设 10~30。 */
  private int periodicCompactionPhaseRecoveryPercent =
      RocksdbConfiguration.DEFAULT_PERIODIC_COMPACTION_PHASE_RECOVERY_PERCENT;

  @Override
  public void init(final BrokerCfg globalConfig, final String brokerBase) {
    if (columnFamilies == null) {
      // 惰性初始化，避免使用时还要判空
      columnFamilies = new HashMap<>();
    } else {
      for (final Entry<String, ColumnFamilyCfg> entry : columnFamilies.entrySet()) {
        if (entry.getValue() == null) {
          // 空段（`column-families.local:` 无内容）等价未配置该列族
          entry.setValue(new ColumnFamilyCfg());
        } else if (entry.getValue().getOptions() != null) {
          // 列族内原生选项可能（部分）来自环境变量，键名归一化与全局键同规则
          entry.getValue().setOptions(initColumnFamilyOptions(entry.getValue().getOptions()));
        }
      }
    }
  }

  /** 转换列族选项：将环境变量形式的关键键名归一化为合法属性名 */
  private static Properties initColumnFamilyOptions(final Properties original) {
    final var result = new Properties();
    original.entrySet().stream()
        .map(RocksDBColumnFamilyOption::new)
        .forEach(entry -> result.put(entry.key, entry.value));
    return result;
  }

  /** 基于当前配置构建 rocksdb 模块使用的 {@link RocksdbConfiguration} */
  public RocksdbConfiguration createRocksDbConfiguration() {
    return new RocksdbConfiguration()
        .setColumnFamilies(createColumnFamilies())
        .setMaxOpenFiles(maxOpenFiles)
        .setMaxWriteBufferNumber(maxWriteBufferNumber)
        .setMemoryLimit(memoryLimit.toBytes())
        .setMinWriteBufferNumberToMerge(minWriteBufferNumberToMerge)
        .setStatisticsEnabled(enableStatistics)
        .setIoRateBytesPerSecond(ioRateBytesPerSecond)
        .setWalDisabled(disableWal)
        .setSstPartitioningEnabled(enableSstPartitioning)
        .setMaxBackgroundJobs(maxBackgroundJobs)
        .setBlockCacheShardBits(blockCacheShardBits)
        .setBlockCacheMemoryRatio(blockCacheMemoryRatio)
        .setAvoidUnnecessaryBlockingIo(avoidUnnecessaryBlockingIo)
        .setOpenFilesAsync(openFilesAsync)
        .setReadIoExecutorThreads(readIoExecutorThreads)
        .setMinTombstonesForRangeConversion(minTombstonesForRangeConversion)
        .setReadTriggeredCompactionThreshold(readTriggeredCompactionThreshold)
        .setFormatVersion(formatVersion)
        .setKeyCommonPrefixOptimization(keyCommonPrefixOptimization)
        .setTrackOptionsFileNumberInManifest(trackOptionsFileNumberInManifest)
        .setPeriodicCompactionPhaseRecoveryPercent(periodicCompactionPhaseRecoveryPercent);
  }

  /** 逐列族把 Spring 绑定层映射为 rocksdb 模块的 {@link ColumnFamilyConfiguration} */
  private Map<String, ColumnFamilyConfiguration> createColumnFamilies() {
    final Map<String, ColumnFamilyConfiguration> result = new HashMap<>();
    columnFamilies.forEach((name, cfg) -> result.put(name, cfg.createColumnFamilyConfiguration()));
    return result;
  }

  private static final class RocksDBColumnFamilyOption {

    private static final Pattern DOT_CHAR_PATTERN = Pattern.compile("\\.");
    private static final String UNDERSCORE_CHAR = "_";
    private final String key;
    private final Object value;

    private RocksDBColumnFamilyOption(final Entry<Object, Object> entry) {
      Objects.requireNonNull(entry.getKey());
      // 以环境变量方式提供时，键名中可能带有 '.'，需要统一替换为 '_' 以匹配合法的属性名。
      // 例如：`ORCHENG_BROKER_ROCKSDB_COLUMNFAMILYOPTIONS_WRITE_BUFFER_SIZE=8388608`
      // 会解析出 `write.buffer.size`，而合法属性名应为 `write_buffer_size`。
      key = replaceAllDotCharsWithUnderscore(entry.getKey().toString());
      value = entry.getValue(); // 值无需转换
    }

    private static String replaceAllDotCharsWithUnderscore(final String key) {
      return DOT_CHAR_PATTERN.matcher(key).replaceAll(UNDERSCORE_CHAR);
    }
  }
}
