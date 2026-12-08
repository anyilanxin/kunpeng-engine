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
package com.anyilanxin.kunpeng.rocksdb.util;

import com.anyilanxin.kunpeng.configuration.broker.rocksdb.ColumnFamilyConfiguration;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.CompressionAlgorithm;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.KeyCommonPrefixOptimization;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.kunpeng.kvstore.PredefinedColumnFamily;
import com.anyilanxin.kunpeng.rocksdb.RocksDBMetricsBinder;
import com.anyilanxin.kunpeng.rocksdb.RocksdbOptions;
import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.rocksdb.*;

/**
 * RocksDB 配置选项工具类，根据 {@link RocksdbConfiguration} 构建 DBOptions、 ColumnFamilyOptions 以及读写选项
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class RocksdbOptionsUtil {

  private RocksdbOptionsUtil() {}

  /** 列族未配置时的空段（全部字段 null）：私有只读常量，字段语义见 {@link ColumnFamilyConfiguration} */
  private static final ColumnFamilyConfiguration UNCONFIGURED_FAMILY =
      new ColumnFamilyConfiguration();

  /** 配置面压缩算法映射为 RocksDB 压缩类型 */
  private static CompressionType mapCompression(final CompressionAlgorithm algorithm) {
    return switch (algorithm) {
      case NO -> CompressionType.NO_COMPRESSION;
      case SNAPPY -> CompressionType.SNAPPY_COMPRESSION;
      case LZ4 -> CompressionType.LZ4_COMPRESSION;
      case ZSTD -> CompressionType.ZSTD_COMPRESSION;
    };
  }

  /** 配置面公共 key 前缀存储档位映射为 RocksDB 枚举 */
  private static org.rocksdb.OptimizeKeyCommonPrefix mapKeyCommonPrefix(
      final KeyCommonPrefixOptimization optimization) {
    return switch (optimization) {
      case DISABLED -> org.rocksdb.OptimizeKeyCommonPrefix.kDisabled;
      case IF_FAST_SEEK -> org.rocksdb.OptimizeKeyCommonPrefix.kIfFastSeek;
      case ENABLED -> org.rocksdb.OptimizeKeyCommonPrefix.kEnabled;
    };
  }

  /** 按列族名解析预定义列族，未知名字抛 {@link IllegalArgumentException}（开库即失败，不静默忽略） */
  private static PredefinedColumnFamily resolveConfiguredFamily(final String familyName) {
    try {
      return PredefinedColumnFamily.fromColumnFamilyName(
          familyName.getBytes(StandardCharsets.UTF_8));
    } catch (final IllegalArgumentException error) {
      throw new IllegalArgumentException(
          String.format(
              "Unknown column family name '%s' in broker.rocksdb.column-families "
                  + "(allowed: default/local/global/history).",
              familyName),
          error);
    }
  }

  /**
   * 准备打开数据库所需的全部 RocksDB 配置项，并把各配置对象登记到 closeables 以便关闭时释放
   *
   * @param closeables 待登记可关闭资源的列表
   * @param registry 指标注册表，可为 null
   * @param partitionId 分区 id，用于指标命名
   * @param rocksDbConfiguration RocksDB 配置
   * @param allFamilies 上层声明使用的实体列族，只为这些列族创建选项
   * @return 组装好的 RocksDB 配置选项
   */
  public static RocksdbOptions prepareOptions(
      final List<AutoCloseable> closeables,
      final MeterRegistry registry,
      final int partitionId,
      final RocksdbConfiguration rocksDbConfiguration,
      final PredefinedColumnFamily[] allFamilies) {
    // 校验配置的列族名（仅允许 default/local/global/history），未知键直接失败，不静默忽略
    for (final String familyName : rocksDbConfiguration.getColumnFamilies().keySet()) {
      resolveConfiguredFamily(familyName);
    }
    // 所有列族共享同一个 block cache，避免缓存内存随列族数量成倍放大
    final var blockCache = createBlockCache(closeables, rocksDbConfiguration);
    // default 列族是 RocksDB 打开数据库的必需列族，即使上层未声明也始终创建选项
    final var neededFamilies = EnumSet.of(PredefinedColumnFamily.DEFAULT_COLUMN_FAMILY);
    Collections.addAll(neededFamilies, allFamilies);
    // column family 选项必须最后关闭
    final Map<Integer, ColumnFamilyOptions> cfOptions = new HashMap<>();
    for (final PredefinedColumnFamily family : neededFamilies) {
      final var options =
          createColumnFamilyOptions(family, closeables, rocksDbConfiguration, blockCache);
      closeables.add(options);
      cfOptions.put(family.getFamily(), options);
    }
    final var dbOptions =
        createDefaultDbOptions(closeables, registry, partitionId, rocksDbConfiguration);
    closeables.add(dbOptions);

    final var writeOptions = createWriteOptions(rocksDbConfiguration);
    final var prefixReadOptions = createPrefixReadOptions();
    final var defaultReadOptions = createDefaultReadOptions();
    final var reverseReadOptions = createReverseReadOptions();
    closeables.add(writeOptions);
    closeables.add(defaultReadOptions);
    closeables.add(prefixReadOptions);
    closeables.add(reverseReadOptions);
    return new RocksdbOptions(
        dbOptions,
        cfOptions,
        writeOptions,
        prefixReadOptions,
        defaultReadOptions,
        reverseReadOptions);
  }

  /** 创建所有列族共享的 LRU block cache */
  private static LRUCache createBlockCache(
      final List<AutoCloseable> closeables, final RocksdbConfiguration rocksDbConfiguration) {
    final var totalMemoryBudget = rocksDbConfiguration.getMemoryLimit();
    // RocksDB 推荐的比例，可再调整；注意索引和过滤器也会缓存在 block cache 中，无需额外为其
    // 预留内存
    final var blockCacheMemory =
        (long) (totalMemoryBudget * rocksDbConfiguration.getBlockCacheMemoryRatio());
    // 可通过 perf context 检查是否频繁阻塞在 block cache 互斥锁上，若是则需要增加分片数
    // （分片数 == 2^shardBits）
    final var cache =
        new LRUCache(blockCacheMemory, rocksDbConfiguration.getBlockCacheShardBits(), false, 0.15);
    closeables.add(cache);
    return cache;
  }

  private static WriteOptions createWriteOptions(final RocksdbConfiguration rocksDbConfiguration) {
    final var writeOptions = new WriteOptions().setDisableWAL(rocksDbConfiguration.isWalDisabled());
    // WAL 启用时（如多列族一致性场景）优先异步刷盘——持久性由 log-streams 层的 Raft 复制保证；
    // 每次写入都 fsync 没有必要。
    if (!rocksDbConfiguration.isWalDisabled()) {
      writeOptions.setSync(false);
    }
    return writeOptions;
  }

  private static ReadOptions createPrefixReadOptions() {
    return new ReadOptions()
        .setPrefixSameAsStart(true)
        .setTotalOrderSeek(false)
        // 设置正的预读大小仅在使用高延迟网络存储时才有意义，代价是迭代器更耗内存和 CPU
        .setReadaheadSize(0);
  }

  private static ReadOptions createDefaultReadOptions() {
    return new ReadOptions();
  }

  /**
   * 逆序迭代读选项：total order seek 关掉前缀布隆短路与 PrefixSameAsStart——反向扫描的定位键 （虚拟列族号+1
   * 上界、游标严格前驱）与命中数据的前缀天然不同，prefix 模式会把定位结果误判为空。
   */
  private static ReadOptions createReverseReadOptions() {
    return new ReadOptions().setTotalOrderSeek(true);
  }

  /**
   * 创建列族选项；该列族配置了原生选项透传时整体走用户选项（作用域仅本列族）；否则程序化构建，列族配置段内 显式配置的字段逐项覆盖按用途默认值。
   *
   * <p>family: global-全局，local-本地，default-本地不可迁移（仅存本分区），history-历史归档（写一次读极少）
   *
   * @return 应用于列族的选项
   */
  private static ColumnFamilyOptions createColumnFamilyOptions(
      final PredefinedColumnFamily family,
      final List<AutoCloseable> closeables,
      final RocksdbConfiguration rocksDbConfiguration,
      final LRUCache blockCache) {
    final var familyName = new String(family.getColumnFamilyName(), StandardCharsets.UTF_8);
    // 未配置的列族取全 null 空段，后续统一按"字段 null=用默认"处理
    final var familyConfiguration =
        rocksDbConfiguration.getColumnFamilies().getOrDefault(familyName, UNCONFIGURED_FAMILY);
    final var userProvidedColumnFamilyOptions = familyConfiguration.getOptions();
    if (userProvidedColumnFamilyOptions != null && !userProvidedColumnFamilyOptions.isEmpty()) {
      return createFromUserOptions(userProvidedColumnFamilyOptions);
    }

    final var columnFamilyOptions = new ColumnFamilyOptions();

    final var totalMemoryBudget = rocksDbConfiguration.getMemoryLimit();
    // 与 createBlockCache 相同的缓存容量口径，用于从总预算扣除缓存后推导 memtable 预算
    final var blockCacheMemory =
        (long) (totalMemoryBudget * rocksDbConfiguration.getBlockCacheMemoryRatio());
    // memtable 的刷盘是异步的，因此内存中可能同时存在多个 memtable，但只有一个可写。memtable
    // 过多时写入会被暂停。由于前缀迭代是最常用路径，每个 memtable 会额外构建一个过滤器，这部分
    // 内存需要计入 memtable 的内存预算
    final var maxConcurrentMemtableCount = rocksDbConfiguration.getMaxWriteBufferNumber();
    // 目前是经验值，可进一步调优
    // 取值范围为 0 到 0.25（超过 0.25 会被截断为 0.25），这里取 0.15
    // prefix seek 必须足够快，因此从单个 memtable 预算中分配一部分额外内存，为每个 memtable
    // 构建过滤器，以便尽可能跳过无关前缀
    final var memtablePrefixFilterMemory = 0.15;
    final var memtableMemory =
        Math.round(
            ((totalMemoryBudget - blockCacheMemory) / (double) maxConcurrentMemtableCount)
                * (1 - memtablePrefixFilterMemory));

    final var tableConfig =
        createTableFormatConfig(
            blockCache, closeables, familyConfiguration.getBlockSize(), rocksDbConfiguration);

    if (rocksDbConfiguration.isSstPartitioningEnabled()) {
      columnFamilyOptions.setSstPartitionerFactory(
          new SstPartitionerFixedPrefixFactory(Integer.BYTES));
    }

    // 按列族用途选择深层（L3 及以上）压缩算法与层级容量：
    // 全局/归档列族数据量大、读取频率相对低，用 ZSTD 换取更高压缩比；本地/default 列族读多，用低
    // CPU 开销的 LZ4
    final CompressionType deepLevelCompression;
    final long maxBytesForLevelBase;
    final long targetFileSizeBase;
    switch (family) {
      // 全局：L1 = 64mb，L2 = 640mb，L3 = 6.4Gb，L4 >= 6.4Gb；L1 => 64Mb
      case GLOBAL_COLUMN_FAMILY -> {
        deepLevelCompression = CompressionType.ZSTD_COMPRESSION;
        maxBytesForLevelBase = 64 * 1024 * 1024L;
        targetFileSizeBase = 64 * 1024 * 1024L;
      }
      // 本地：L1 = 32mb，L2 = 320mb，L3 = 3.2Gb，L4 >= 3.2Gb；L1 => 8Mb
      case LOCAL_COLUMN_FAMILY -> {
        deepLevelCompression = CompressionType.LZ4_COMPRESSION;
        maxBytesForLevelBase = 32 * 1024 * 1024L;
        targetFileSizeBase = 8 * 1024 * 1024L;
      }
      // 归档：写一次读极少的冷数据，压缩比优先，层级容量与全局一致
      case HISTORY_COLUMN_FAMILY -> {
        deepLevelCompression = CompressionType.ZSTD_COMPRESSION;
        maxBytesForLevelBase = 64 * 1024 * 1024L;
        targetFileSizeBase = 64 * 1024 * 1024L;
      }
      // default（本地不可迁移）：层级容量与全局一致，压缩用 LZ4
      default -> {
        deepLevelCompression = CompressionType.LZ4_COMPRESSION;
        maxBytesForLevelBase = 64 * 1024 * 1024L;
        targetFileSizeBase = 64 * 1024 * 1024L;
      }
    }

    // 列族段显式配置优先于按用途默认
    final var effectiveDeepCompression =
        familyConfiguration.getCompression() == null
            ? deepLevelCompression
            : mapCompression(familyConfiguration.getCompression());
    final var effectiveMaxBytesForLevelBase =
        familyConfiguration.getMaxBytesForLevelBase() == null
            ? maxBytesForLevelBase
            : familyConfiguration.getMaxBytesForLevelBase();
    final var effectiveTargetFileSizeBase =
        familyConfiguration.getTargetFileSizeBase() == null
            ? targetFileSizeBase
            : familyConfiguration.getTargetFileSizeBase();
    // 底层（最后层，数据大头）默认强压缩：几乎只写不重写，压缩 CPU 代价在 compaction 时一次支付
    final var bottommostCompression =
        familyConfiguration.getBottommostCompression() == null
            ? CompressionType.ZSTD_COMPRESSION
            : mapCompression(familyConfiguration.getBottommostCompression());

    return columnFamilyOptions
        // 提取列族类型（用作前缀）以加快 seek
        .useFixedLengthPrefixExtractor(Integer.BYTES)
        .setMemtablePrefixBloomSizeRatio(memtablePrefixFilterMemory)
        // memtable 相关
        // 每个 L0 文件至少合并 3 个 memtable，否则所有 memtable 会刷成独立文件
        // 这也是调优候选项，当前只是粗略估计
        .setMinWriteBufferNumberToMerge(rocksDbConfiguration.getMinWriteBufferNumberToMerge())
        .setMaxWriteBufferNumber(maxConcurrentMemtableCount)
        // 列族段未配置 write-buffer-size 时按全局内存预算推导
        .setWriteBufferSize(
            familyConfiguration.getWriteBufferSize() == null
                ? memtableMemory
                : familyConfiguration.getWriteBufferSize())
        // compaction
        .setLevelCompactionDynamicLevelBytes(true)
        .setCompactionPriority(CompactionPriority.OldestSmallestSeqFirst)
        .setCompactionStyle(CompactionStyle.LEVEL)
        // L0 存放刚刷盘的 memtable
        .setLevel0FileNumCompactionTrigger(maxConcurrentMemtableCount)
        .setLevel0SlowdownWritesTrigger(
            maxConcurrentMemtableCount + (maxConcurrentMemtableCount / 2))
        .setLevel0StopWritesTrigger(maxConcurrentMemtableCount * 2)
        // 配置 4 层。L1、L2 不压缩，L3 及以上使用压缩算法（按列族用途默认，段内可覆盖）。压缩块存于
        // OS 页缓存，未压缩块存于共享的 LRUCache。注意 L0 始终不压缩
        .setNumLevels(4)
        .setMaxBytesForLevelBase(effectiveMaxBytesForLevelBase)
        .setMaxBytesForLevelMultiplier(10)
        .setCompressionPerLevel(
            List.of(
                CompressionType.NO_COMPRESSION,
                CompressionType.NO_COMPRESSION,
                effectiveDeepCompression,
                effectiveDeepCompression))
        // 底层压缩独立于逐层压缩：最后层按 bottommost 配置生效，不受 compressionPerLevel 约束
        .setBottommostCompressionType(bottommostCompression)
        // compaction 的目标文件大小。
        // 定义各层的期望 SST 文件大小（不保证，通常会偏小）
        // L0 是被合并与刷盘的部分，例如 3 个 memtable 合并为 X；目标文件大小与倍率针对 L1 及
        // 以上层级，基准值见上方按列族类别的取值。
        // 层级越大，需要在文件数量与单文件大小之间取得良好平衡
        // https://github.com/facebook/rocksdb/blob/fd0d35d390e212b617e90d7567102d3e5fd1c706/include/rocksdb/advanced_options.h#L417-L429
        .setTargetFileSizeBase(effectiveTargetFileSizeBase)
        .setTargetFileSizeMultiplier(2)
        // 删除密集列族的读放大治理（默认 8/0.01 已启用）：列族段显式配置优先，否则用全局键基座——
        // 连续点墓碑合并为范围墓碑（job/deadline 索引前缀扫描可整段跳过）、热文件读触发 compaction
        .setMinTombstonesForRangeConversion(
            familyConfiguration.getMinTombstonesForRangeConversion() == null
                ? rocksDbConfiguration.getMinTombstonesForRangeConversion()
                : familyConfiguration.getMinTombstonesForRangeConversion())
        .setReadTriggeredCompactionThreshold(
            familyConfiguration.getReadTriggeredCompactionThreshold() == null
                ? rocksDbConfiguration.getReadTriggeredCompactionThreshold()
                : familyConfiguration.getReadTriggeredCompactionThreshold())
        // 其他
        .setTableFormatConfig(tableConfig);
  }

  private static TableFormatConfig createTableFormatConfig(
      final LRUCache blockCache,
      final List<AutoCloseable> closeables,
      final Long blockSize,
      final RocksdbConfiguration rocksDbConfiguration) {
    final var filter = new BloomFilter(10, false);
    closeables.add(filter);

    return new BlockBasedTableConfig()
        .setBlockCache(blockCache)
        // 增大 block 大小可降低内存占用，但会增加读 IOPS；列族段可覆盖（默认 32KB）
        .setBlockSize(blockSize == null ? 32 * 1024L : blockSize)
        // fv8：数据/索引块公共用户 key 前缀只存一次（块更小、block cache 更省、Seek 更快；本引擎键高度
        // 前缀化正中收益区）。注意前向不兼容：fv8 的 SST 仅 RocksDB 11.10+ 可读，回退 rocksdbjni 前需
        // 降回该值并全量压实
        .setFormatVersion(rocksDbConfiguration.getFormatVersion())
        .setOptimizeKeyCommonPrefix(
            mapKeyCommonPrefix(rocksDbConfiguration.getKeyCommonPrefixOptimization()))
        .setFilterPolicy(filter)
        // 缓存并 pin 索引和过滤器对 memtable 较多时保持读/seek 速度很重要，pin 住可确保它们
        // 不会被从 block cache 中淘汰
        .setCacheIndexAndFilterBlocks(true)
        .setPinL0FilterAndIndexBlocksInCache(true)
        .setCacheIndexAndFilterBlocksWithHighPriority(true)
        // 默认是二分查找，但本模块的扫描都基于前缀，更适合高效哈希
        .setIndexType(IndexType.kHashSearch)
        .setDataBlockIndexType(DataBlockIndexType.kDataBlockBinaryAndHash)
        // RocksDB 开发基准显示该值在 0.5 到 1 之间有收益，先取中间值，后续再优化
        .setDataBlockHashTableUtilRatio(0.75)
        // 虽然主要关注前缀，但前缀已由 setMemtablePrefixBloomSizeRatio 单独建索引覆盖；
        // 将完整 key 保留在过滤器中对高效 get 仍有意义，可视为两级索引
        .setWholeKeyFiltering(true);
  }

  private static ColumnFamilyOptions createFromUserOptions(
      final Properties userProvidedColumnFamilyOptions) {
    final var columnFamilyOptions =
        ColumnFamilyOptions.getColumnFamilyOptionsFromProps(userProvidedColumnFamilyOptions);
    if (columnFamilyOptions == null) {
      throw new IllegalStateException(
          String.format(
              "Expected to create column family options for RocksDB, "
                  + "but one or many values are undefined in the context of RocksDB "
                  + "[User-provided ColumnFamilyOptions: %s]. "
                  + "See RocksDB's cf_options.h and options_helper.cc for available keys and values.",
              userProvidedColumnFamilyOptions));
    }
    return columnFamilyOptions;
  }

  private static DBOptions createDefaultDbOptions(
      final List<AutoCloseable> closeables,
      final MeterRegistry registry,
      final int partitionId,
      final RocksdbConfiguration rocksDbConfiguration) {
    final var props = new Properties();
    props.put("file_checksum_gen_factory", "FileChecksumGenCrc32cFactory");
    //    启用全量文件校验和
    // 开库提速（依赖 rocksdbjni >= 11.3）：开库复用现有 MANIFEST 追加，避免首个写前全量序列化数据库状态
    props.put("reuse_manifest_on_open", "true");
    // 开库提速（依赖 rocksdbjni >= 11.3）：干净关机后重开时减少恢复工作，缩短分区库重开耗时
    props.put("optimize_manifest_for_recovery", "true");
    if (rocksDbConfiguration.getReadIoExecutorThreads() > 0) {
      // 开库后台异步读的并行度上限（rocksdbjni >= 11.8.1，无类型化 setter，经属性字符串通道传递）
      props.put(
          "read_io_executor_threads",
          String.valueOf(rocksDbConfiguration.getReadIoExecutorThreads()));
    }
    if (rocksDbConfiguration.getPeriodicCompactionPhaseRecoveryPercent() > 0) {
      // 周期 compaction 多库错峰窗口（rocksdbjni >= 11.10 实验选项，无类型化 setter，经属性字符串通道传递）：
      // 本引擎每 broker 持 N 个分区 DB，错峰摊开恢复期触发时间避免同机 IO 惊群
      props.put(
          "periodic_compaction_phase_recovery_percent",
          String.valueOf(rocksDbConfiguration.getPeriodicCompactionPhaseRecoveryPercent()));
    }

    final var dbOptions =
        DBOptions.getDBOptionsFromProps(props)
            .setErrorIfExists(false)
            .setCreateIfMissing(true)
            .setParanoidChecks(true)
            .setMaxOpenFiles(rocksDbConfiguration.getMaxOpenFiles())
            // 默认按 CPU 自适应，除非用户通过 broker.rocksdb.max-background-jobs 覆盖
            // （0 为哨兵值 → max(4, cores/2)）
            .setMaxBackgroundJobs(rocksDbConfiguration.getMaxBackgroundJobs())
            // 以下两项默认开启（引擎最优值），可经 broker.rocksdb.* 配置关闭：
            // 文件删除后台化（抹平单线程分区 actor 的前台删除卡顿）与 SST 校验挪开库后台
            .setAvoidUnnecessaryBlockingIO(rocksDbConfiguration.isAvoidUnnecessaryBlockingIo())
            .setOpenFilesAsync(rocksDbConfiguration.isOpenFilesAsync())
            // OPTIONS 提交号入 MANIFEST（rocksdbjni >= 11.13）：列族增删与配置快照单条 MANIFEST 记录提交，
            // 崩溃后未提交的新 OPTIONS 被忽略，防"崩溃后读到不一致配置"
            .setTrackOptionsFileNumberInManifest(
                rocksDbConfiguration.isTrackOptionsFileNumberInManifest())
            // 开库提速：跳过开库时的统计更新。open_files_async 的硬性前置（RocksDB 开库约束
            // "open_files_async requires skip_stats_update_on_db_open = true"），统计开启时也不受影响（随后台收敛）
            .setSkipStatsUpdateOnDbOpen(true)
            // 只使用默认列族
            .setCreateMissingColumnFamilies(true)
            // WAL 禁用时可能不必要，但仍建议开启，以避免产生大量小 SST 文件
            .setAvoidFlushDuringRecovery(true)
            // 限制 manifest（记录所有操作）的大小，否则会无限增长
            .setMaxManifestFileSize(256 * 1024 * 1024L)
            // 保留 1 小时的日志——完全任意的选择。应在性能收益与复制数据量之间取得平衡
            .setLogFileTimeToRoll(Duration.ofMinutes(30).toSeconds())
            .setKeepLogFileNum(2)
            // 默认禁用 WAL（见 RocksdbConfiguration#walDisabled）；不配置 WAL 归档，避免产生空的
            // 'archive' 目录和不必要的开销。
            .setWalTtlSeconds(0);

    // 限制 I/O 写入
    if (rocksDbConfiguration.getIoRateBytesPerSecond() > 0) {
      final RateLimiter rateLimiter =
          new RateLimiter(rocksDbConfiguration.getIoRateBytesPerSecond());
      dbOptions.setRateLimiter(rateLimiter);
    }

    if (rocksDbConfiguration.isStatisticsEnabled()) {
      final var statistics = new Statistics();
      if (registry != null) {
        final var metricsBinder = new RocksDBMetricsBinder(statistics, registry, partitionId);
        closeables.add(metricsBinder);
      }
      closeables.add(statistics);
      statistics.setStatsLevel(StatsLevel.ALL);
      dbOptions
          .setStatistics(statistics)
          // 不做性能分析时可关闭
          .setStatsDumpPeriodSec(20);
    }
    return dbOptions;
  }
}
