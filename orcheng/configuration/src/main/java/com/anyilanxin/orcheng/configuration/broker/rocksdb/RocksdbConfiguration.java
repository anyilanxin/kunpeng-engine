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
package com.anyilanxin.orcheng.configuration.broker.rocksdb;

import java.util.HashMap;
import java.util.Map;

/**
 * RocksDB 运行时配置，供 rocksdb 模块构建 DB/列族 Options 使用。
 *
 * <p>两级配置：全局键（内存预算、block cache、后台任务等 DB 级与各列族共享基座）+ 每物理列族独立段 {@link #columnFamilies}（键为
 * default/local/global/history，值为该列族的压缩算法、compaction 形状等覆盖项）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class RocksdbConfiguration {

  public static final long DEFAULT_MEMORY_LIMIT = 512 * 1024 * 1024L;
  public static final int DEFAULT_UNLIMITED_MAX_OPEN_FILES = -1;
  public static final int DEFAULT_MAX_WRITE_BUFFER_NUMBER = 6;
  public static final int DEFAULT_MIN_WRITE_BUFFER_NUMBER_TO_MERGE = 3;
  public static final boolean DEFAULT_STATISTICS_ENABLED = false;

  /**
   * 注意：只有一个列族时禁用 WAL 是安全的；存在多个列族时，checkpoint 期间跨列族的一致性由 WAL 保证。
   *
   * <p>http://rocksdb.org/blog/2015/11/10/use-checkpoints-for-efficient-snapshots.html >>>
   * Checkpoint 特性让 RocksDB 能在指定目录创建数据库的一致性快照：快照与原库在同一文件系统时 SST 文件以硬链接方式创建，否则复制 SST 文件；manifest 与
   * CURRENT 文件始终复制。此外，存在多个列族时，还会复制覆盖 checkpoint 起止区间的日志文件，以保证跨列族快照的一致性。<<<
   */
  public static final boolean DEFAULT_WAL_DISABLED = true;

  /**
   * 开启后向 RocksDB compaction 提示按虚拟列族前缀进行 compaction，结果是 SST 文件更多但按相关数据集切分。
   *
   * <p>基准测试表明即使在很大的 RocksDB 状态下也能获得更好的性能。
   */
  public static final boolean DEFAULT_SST_PARTITIONING_ENABLED = true;

  public static final int DEFAULT_IO_RATE_BYTES_PER_SECOND = 0;

  /**
   * {@link #maxBackgroundJobs} 的哨兵值，表示"按 CPU 自适应"。取到该值时由 {@link #adaptiveMaxBackgroundJobs()}
   * 惰性计算实际任务数。
   *
   * <p>使用哨兵值而非静态计算默认值，是为了在类加载与构建 RocksDB options 之间 CPU 亲和性发生变化时（例如测试中自定义 {@code
   * availableProcessors}）仍能取到正确值。
   */
  public static final int ADAPTIVE_MAX_BACKGROUND_JOBS = 0;

  /**
   * 自适应后台任务数：至少 4 个（1 个 flush + 3 个 compaction），并随可用 CPU 扩容。写密集场景下 RocksDB 建议约为核数的一半用于 compaction
   * 吞吐。需要覆盖时，通过 {@code broker.rocksdb.max-background-jobs} 将 {@link #maxBackgroundJobs} 设为正值。
   */
  public static int adaptiveMaxBackgroundJobs() {
    return Math.max(4, Runtime.getRuntime().availableProcessors() / 2);
  }

  /**
   * {@link #memoryLimit} 中分配给 block cache 的比例。默认 1/3（约 0.333），与之前硬编码行为一致。读多场景可向 0.5 调高；写多、memtable
   * 预算更重要的场景可向 0.2 调低。
   */
  public static final double DEFAULT_BLOCK_CACHE_MEMORY_RATIO = 1.0 / 3.0;

  /** LRU block cache 的分片位数。缓存拆分为 2^bits 个分片以降低锁竞争。默认 8（256 个分片）在 2GB 以内缓存下适用；缓存非常大或并发读很高时调大。 */
  public static final int DEFAULT_BLOCK_CACHE_SHARD_BITS = 8;

  /**
   * 默认开启（引擎最优值，RocksDB 默认为 false）。开启后 RocksDB 在销毁迭代器/列族句柄、开库清理过期 OPTIONS 文件等处不做前台同步文件删除，
   * 改为后台调度——分区处理是单线程 actor，前台删除的磁盘 IO 卡顿会直接卡住整个分区。
   *
   * <p>与 checkpoint/backup 的历史冲突已在 RocksDB 6.13（2020）修复。RocksDB 11.8.1 起，开启后开库发现的过期 OPTIONS-*
   * 文件也改为后台清理。
   */
  public static final boolean DEFAULT_AVOID_UNNECESSARY_BLOCKING_IO = true;

  /**
   * 默认开启（引擎最优值，RocksDB 默认为 false）。SST 文件的基础校验从开库线程挪到后台执行，大库（本引擎 max-open-files=-1
   * 全量常开）的开库耗时可显著缩短；代价是校验错误不再使开库失败，而是以后台错误 （kAsyncFileOpen）形式暴露。
   *
   * <p>与 {@link #readIoExecutorThreads}（后台开库读并行度）搭配生效。
   */
  public static final boolean DEFAULT_OPEN_FILES_ASYNC = true;

  /**
   * {@link #readIoExecutorThreads} 的哨兵值，表示"自适应"：取 {@link #adaptiveMaxBackgroundJobs()} 同款 CPU
   * 自适应结果（后台开库读并行度与后台任务数同量级）。取到该值时由 getter 惰性计算，显式正值可覆盖。
   *
   * <p>该选项为共享文件系统读 I/O 执行器线程数上限（进程级只增不减，多次开库取历史最大值）；RocksDB 11.8.1 新增，无类型化 setter（经属性字符串通道传递），Linux
   * 上由 io_uring 事件循环承载收益最大。
   */
  public static final int ADAPTIVE_READ_IO_EXECUTOR_THREADS = 0;

  /**
   * memtable 中连续 N 个及以上点墓碑自动合并为范围墓碑的阈值（列族级）。默认 8（启用，典型区间 8~16 的保守端）。
   *
   * <p>本引擎删除密集的列族（job 行删除、deadline 索引清理、订阅删除）开启后，前缀扫描可整段跳过墓碑串， 对 job 派发游标扫描直接利好。启用条件已核对：本引擎前缀读经
   * {@code prefixSameAsStart=true} 界定（落在官方启用区内）、 不用 table_filter、事务为悲观/乐观两模式均非
   * WritePrepared/WriteUnprepared（不在官方排除清单）。
   */
  public static final int DEFAULT_MIN_TOMBSTONES_FOR_RANGE_CONVERSION = 8;

  /**
   * 读触发 compaction 阈值（列族级，double）：SST 文件读频次（采样读数/文件大小）超过该值时标记待合并，降低热文件读放大。 默认 0.01 = RocksDB
   * 官方推荐起点（break-even 推导 r = 2(1+F)/((1-h)·B)；本引擎 32KB block、F=10、缓存命中 90% 时 break-even≈0.0067，0.01
   * 处于保守侧——不触发亏本 compaction，又能响应浪费读明显的文件）。
   *
   * <p>适合热索引文件反复扫描的场景（job byType 索引、deadline 索引）；写活跃库即时生效，静默库依赖
   * max_compaction_trigger_wakeup_seconds 周期重评（默认 12h 非零已满足）。
   */
  public static final double DEFAULT_READ_TRIGGERED_COMPACTION_THRESHOLD = 0.01;

  /**
   * Block-based table 的 format version（全局键，作用于全部列族新写入的 SST）。默认 8（RocksDB 11.10 新格式）： 数据块与索引块把键的公共用户
   * key 前缀只存一次，缩小块体积、降低 block cache 占用、加速 Seek——本引擎 key 高度前缀化（虚拟列族号 + correlationId 复合前缀）正中收益区。存量
   * SST 不重写，只影响新文件。
   *
   * <p><b>前向不兼容</b>：format_version=8 的 SST 只能被 RocksDB 11.10+ 读取。回退 rocksdbjni
   * 版本前，需先把本配置降回并全量压实，否则旧版本读不了升级后写入的文件。
   */
  public static final int DEFAULT_FORMAT_VERSION = 8;

  /**
   * 公共 key 前缀存储档位（全局键，format_version=8 的核心能力）。默认 {@link KeyCommonPrefixOptimization#IF_FAST_SEEK}：
   * 索引形态支持快速 seek 时启用（本引擎 kHashSearch + kDataBlockBinaryAndHash 满足）。前向不兼容约束同 {@link
   * #DEFAULT_FORMAT_VERSION}。
   */
  public static final KeyCommonPrefixOptimization DEFAULT_KEY_COMMON_PREFIX_OPTIMIZATION =
      KeyCommonPrefixOptimization.IF_FAST_SEEK;

  /**
   * 默认开启（引擎最优值，RocksDB 默认 false）。OPTIONS 文件号经 MANIFEST 提交：列族创建/删除把配置快照与成员关系记入同一条 MANIFEST
   * 记录，崩溃后未提交的新 OPTIONS 文件被忽略，消除"崩溃后读到不一致配置"一类故障（RocksDB 11.13 新增）。 普通开库仍使用调用方传入的 options，不依赖该快照。
   */
  public static final boolean DEFAULT_TRACK_OPTIONS_FILE_NUMBER_IN_MANIFEST = true;

  /**
   * 周期 compaction 触发时间的错峰窗口百分比（0~100，全局键）。默认 0（禁用）。本引擎每 broker 持有 N 个分区 DB 实例，同机多库的周期 compaction
   * 同时触发会形成 IO 惊群——设置为 10~30 可把恢复期触发时间在库间摊开（RocksDB 11.10 实验选项，无类型化 setter，经属性字符串通道传递）。
   */
  public static final int DEFAULT_PERIODIC_COMPACTION_PHASE_RECOVERY_PERCENT = 0;

  /**
   * 每物理列族独立配置段，键为列族名（default/local/global/history，其他名字在 rocksdb 模块开库时校验失败）。 默认空：所有列族走按用途的代码内默认调优。
   */
  private Map<String, ColumnFamilyConfiguration> columnFamilies = new HashMap<>();

  private boolean statisticsEnabled = DEFAULT_STATISTICS_ENABLED;
  private long memoryLimit = DEFAULT_MEMORY_LIMIT;
  private int maxWriteBufferNumber = DEFAULT_MAX_WRITE_BUFFER_NUMBER;
  private int minWriteBufferNumberToMerge = DEFAULT_MIN_WRITE_BUFFER_NUMBER_TO_MERGE;
  private boolean walDisabled = DEFAULT_WAL_DISABLED;

  private boolean sstPartitioningEnabled = DEFAULT_SST_PARTITIONING_ENABLED;

  /**
   * RocksDB 保持打开的文件数上限，默认不限制（-1）。这是出于性能考虑：设为大于 0 的值时，RocksDB 需要在 TableCache 中跟踪已打开文件并在访问时查找。
   *
   * <p>https://github.com/facebook/rocksdb/wiki/RocksDB-Tuning-Guide#general-options
   */
  private int maxOpenFiles = DEFAULT_UNLIMITED_MAX_OPEN_FILES;

  /**
   * 限制 RocksDB 的写 I/O 速率，作用于其全部写入（flush、compaction、WAL 等）。配置后可避免写尖峰影响读，获得更可预测的性能。
   *
   * <p>设为 0（默认）或更小值表示不限制。
   *
   * <p>https://github.com/facebook/rocksdb/wiki/Rate-Limiter
   */
  private int ioRateBytesPerSecond = DEFAULT_IO_RATE_BYTES_PER_SECOND;

  private int maxBackgroundJobs = ADAPTIVE_MAX_BACKGROUND_JOBS;

  private double blockCacheMemoryRatio = DEFAULT_BLOCK_CACHE_MEMORY_RATIO;

  private int blockCacheShardBits = DEFAULT_BLOCK_CACHE_SHARD_BITS;

  private boolean avoidUnnecessaryBlockingIo = DEFAULT_AVOID_UNNECESSARY_BLOCKING_IO;

  private boolean openFilesAsync = DEFAULT_OPEN_FILES_ASYNC;

  private int readIoExecutorThreads = ADAPTIVE_READ_IO_EXECUTOR_THREADS;

  private int minTombstonesForRangeConversion = DEFAULT_MIN_TOMBSTONES_FOR_RANGE_CONVERSION;

  private double readTriggeredCompactionThreshold = DEFAULT_READ_TRIGGERED_COMPACTION_THRESHOLD;

  private int formatVersion = DEFAULT_FORMAT_VERSION;

  private KeyCommonPrefixOptimization keyCommonPrefixOptimization =
      DEFAULT_KEY_COMMON_PREFIX_OPTIMIZATION;

  private boolean trackOptionsFileNumberInManifest = DEFAULT_TRACK_OPTIONS_FILE_NUMBER_IN_MANIFEST;

  private int periodicCompactionPhaseRecoveryPercent =
      DEFAULT_PERIODIC_COMPACTION_PHASE_RECOVERY_PERCENT;

  public RocksdbConfiguration() {}

  public Map<String, ColumnFamilyConfiguration> getColumnFamilies() {
    return columnFamilies;
  }

  public RocksdbConfiguration setColumnFamilies(
      final Map<String, ColumnFamilyConfiguration> columnFamilies) {
    this.columnFamilies = columnFamilies;
    return this;
  }

  public boolean isStatisticsEnabled() {
    return statisticsEnabled;
  }

  public RocksdbConfiguration setStatisticsEnabled(final boolean statisticsEnabled) {
    this.statisticsEnabled = statisticsEnabled;
    return this;
  }

  public long getMemoryLimit() {
    return memoryLimit;
  }

  public RocksdbConfiguration setMemoryLimit(final long memoryLimit) {
    this.memoryLimit = memoryLimit;
    return this;
  }

  public int getMaxOpenFiles() {
    return maxOpenFiles;
  }

  public RocksdbConfiguration setMaxOpenFiles(final int maxOpenFiles) {
    this.maxOpenFiles = maxOpenFiles;
    return this;
  }

  public int getMaxWriteBufferNumber() {
    return maxWriteBufferNumber;
  }

  public RocksdbConfiguration setMaxWriteBufferNumber(final int maxWriteBufferNumber) {
    this.maxWriteBufferNumber = maxWriteBufferNumber;
    return this;
  }

  public int getMinWriteBufferNumberToMerge() {
    return minWriteBufferNumberToMerge;
  }

  public RocksdbConfiguration setMinWriteBufferNumberToMerge(
      final int minWriteBufferNumberToMerge) {
    this.minWriteBufferNumberToMerge = minWriteBufferNumberToMerge;
    return this;
  }

  public int getIoRateBytesPerSecond() {
    return ioRateBytesPerSecond;
  }

  public RocksdbConfiguration setIoRateBytesPerSecond(final int ioRateBytesPerSecond) {
    this.ioRateBytesPerSecond = ioRateBytesPerSecond;
    return this;
  }

  public boolean isWalDisabled() {
    return walDisabled;
  }

  public RocksdbConfiguration setWalDisabled(final boolean walDisabled) {
    this.walDisabled = walDisabled;
    return this;
  }

  public boolean isSstPartitioningEnabled() {
    return sstPartitioningEnabled;
  }

  public RocksdbConfiguration setSstPartitioningEnabled(final boolean sstPartitioningEnabled) {
    this.sstPartitioningEnabled = sstPartitioningEnabled;
    return this;
  }

  /**
   * 返回配置的后台任务数上限；若仍为 {@link #ADAPTIVE_MAX_BACKGROUND_JOBS} 哨兵值，则返回 {@link
   * #adaptiveMaxBackgroundJobs()} 的 CPU 自适应结果。
   */
  public int getMaxBackgroundJobs() {
    return maxBackgroundJobs > 0 ? maxBackgroundJobs : adaptiveMaxBackgroundJobs();
  }

  public RocksdbConfiguration setMaxBackgroundJobs(final int maxBackgroundJobs) {
    this.maxBackgroundJobs = maxBackgroundJobs;
    return this;
  }

  public double getBlockCacheMemoryRatio() {
    return blockCacheMemoryRatio;
  }

  public RocksdbConfiguration setBlockCacheMemoryRatio(final double blockCacheMemoryRatio) {
    this.blockCacheMemoryRatio = blockCacheMemoryRatio;
    return this;
  }

  public int getBlockCacheShardBits() {
    return blockCacheShardBits;
  }

  public RocksdbConfiguration setBlockCacheShardBits(final int blockCacheShardBits) {
    this.blockCacheShardBits = blockCacheShardBits;
    return this;
  }

  public boolean isAvoidUnnecessaryBlockingIo() {
    return avoidUnnecessaryBlockingIo;
  }

  public RocksdbConfiguration setAvoidUnnecessaryBlockingIo(
      final boolean avoidUnnecessaryBlockingIo) {
    this.avoidUnnecessaryBlockingIo = avoidUnnecessaryBlockingIo;
    return this;
  }

  public boolean isOpenFilesAsync() {
    return openFilesAsync;
  }

  public RocksdbConfiguration setOpenFilesAsync(final boolean openFilesAsync) {
    this.openFilesAsync = openFilesAsync;
    return this;
  }

  /**
   * 返回共享读 I/O 执行器线程数上限；若仍为 {@link #ADAPTIVE_READ_IO_EXECUTOR_THREADS} 哨兵值，则返回与 {@link
   * #getMaxBackgroundJobs()} 同量级的 CPU 自适应结果。
   */
  public int getReadIoExecutorThreads() {
    return readIoExecutorThreads > 0 ? readIoExecutorThreads : adaptiveMaxBackgroundJobs();
  }

  public RocksdbConfiguration setReadIoExecutorThreads(final int readIoExecutorThreads) {
    this.readIoExecutorThreads = readIoExecutorThreads;
    return this;
  }

  public int getMinTombstonesForRangeConversion() {
    return minTombstonesForRangeConversion;
  }

  public RocksdbConfiguration setMinTombstonesForRangeConversion(
      final int minTombstonesForRangeConversion) {
    this.minTombstonesForRangeConversion = minTombstonesForRangeConversion;
    return this;
  }

  public double getReadTriggeredCompactionThreshold() {
    return readTriggeredCompactionThreshold;
  }

  public RocksdbConfiguration setReadTriggeredCompactionThreshold(
      final double readTriggeredCompactionThreshold) {
    this.readTriggeredCompactionThreshold = readTriggeredCompactionThreshold;
    return this;
  }

  public int getFormatVersion() {
    return formatVersion;
  }

  public RocksdbConfiguration setFormatVersion(final int formatVersion) {
    this.formatVersion = formatVersion;
    return this;
  }

  public KeyCommonPrefixOptimization getKeyCommonPrefixOptimization() {
    return keyCommonPrefixOptimization;
  }

  public RocksdbConfiguration setKeyCommonPrefixOptimization(
      final KeyCommonPrefixOptimization keyCommonPrefixOptimization) {
    this.keyCommonPrefixOptimization = keyCommonPrefixOptimization;
    return this;
  }

  public boolean isTrackOptionsFileNumberInManifest() {
    return trackOptionsFileNumberInManifest;
  }

  public RocksdbConfiguration setTrackOptionsFileNumberInManifest(
      final boolean trackOptionsFileNumberInManifest) {
    this.trackOptionsFileNumberInManifest = trackOptionsFileNumberInManifest;
    return this;
  }

  public int getPeriodicCompactionPhaseRecoveryPercent() {
    return periodicCompactionPhaseRecoveryPercent;
  }

  public RocksdbConfiguration setPeriodicCompactionPhaseRecoveryPercent(
      final int periodicCompactionPhaseRecoveryPercent) {
    this.periodicCompactionPhaseRecoveryPercent = periodicCompactionPhaseRecoveryPercent;
    return this;
  }
}
