/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU Affero General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU Affero General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.rocksdb;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anyilanxin.kunpeng.configuration.broker.rocksdb.ColumnFamilyConfiguration;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.CompressionAlgorithm;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.kunpeng.kvstore.PredefinedColumnFamily;
import com.anyilanxin.kunpeng.rocksdb.util.RocksdbOptionsUtil;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.rocksdb.ColumnFamilyOptions;
import org.rocksdb.CompressionType;
import org.rocksdb.DBOptions;
import org.rocksdb.Options;
import org.rocksdb.RocksDB;
import org.rocksdb.RocksDBException;

/**
 * 每物理列族独立配置的 options 构建测试：零配置按用途默认、列族段逐字段覆盖、原生选项透传作用域、未知列族名
 * 快速失败。
 *
 * @author zxuanhong
 * @since 2026.11.0
 */
class RocksdbOptionsUtilTest {

  static {
    // ColumnFamilyOptions 等原生对象依赖 rocksdbjni 动态库（主代码经 DefaultRocksdbFactory 加载，
    // 本测试直构 options 需自行触发）
    RocksDB.loadLibrary();
  }

  private static final long MB = 1024 * 1024L;

  private final List<AutoCloseable> closeables = new ArrayList<>();

  @AfterEach
  void tearDown() throws Exception {
    // column family 选项必须最后关闭，与 prepareOptions 的登记顺序一致
    for (final AutoCloseable closeable : closeables) {
      closeable.close();
    }
  }

  private RocksdbOptions prepare(final RocksdbConfiguration configuration) {
    return RocksdbOptionsUtil.prepareOptions(
        closeables, null, 0, configuration, PredefinedColumnFamily.values());
  }

  private ColumnFamilyOptions cf(
      final RocksdbOptions options, final PredefinedColumnFamily family) {
    final ColumnFamilyOptions options_ = options.cfOptions().get(family.getFamily());
    assertThat(options_).as("列族 %s 的选项应存在", family).isNotNull();
    return options_;
  }

  private static ColumnFamilyConfiguration family(
      final RocksdbConfiguration configuration, final String name) {
    final var familyConfiguration = new ColumnFamilyConfiguration();
    final var families = new HashMap<String, ColumnFamilyConfiguration>();
    families.put(name, familyConfiguration);
    configuration.setColumnFamilies(families);
    return familyConfiguration;
  }

  @Test
  void zeroConfigAppliesPurposeTunedDefaults() {
    final var options = prepare(new RocksdbConfiguration());

    // 深层压缩按用途：local/default=LZ4，global/history=ZSTD；L1/L2 不压缩
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.LZ4_COMPRESSION,
            CompressionType.LZ4_COMPRESSION);
    assertThat(cf(options, PredefinedColumnFamily.DEFAULT_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.LZ4_COMPRESSION,
            CompressionType.LZ4_COMPRESSION);
    assertThat(cf(options, PredefinedColumnFamily.GLOBAL_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION);
    // history 有专属分支：归档冷数据压缩比优先
    assertThat(cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION);

    // 底层压缩默认 ZSTD（四列族）
    for (final PredefinedColumnFamily family : PredefinedColumnFamily.values()) {
      assertThat(cf(options, family).bottommostCompressionType())
          .as("列族 %s 底层压缩默认 ZSTD", family)
          .isEqualTo(CompressionType.ZSTD_COMPRESSION);
    }

    // compaction 形状按用途
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).maxBytesForLevelBase())
        .isEqualTo(32 * MB);
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).targetFileSizeBase())
        .isEqualTo(8 * MB);
    assertThat(cf(options, PredefinedColumnFamily.GLOBAL_COLUMN_FAMILY).maxBytesForLevelBase())
        .isEqualTo(64 * MB);
    assertThat(cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY).targetFileSizeBase())
        .isEqualTo(64 * MB);
  }

  @Test
  void perFamilyTypedOverrideAffectsOnlyThatFamily() {
    final var configuration = new RocksdbConfiguration();
    family(configuration, "local")
        .setCompression(CompressionAlgorithm.ZSTD)
        .setMaxBytesForLevelBase(16 * MB)
        .setTargetFileSizeBase(4 * MB);
    final var options = prepare(configuration);

    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION,
            CompressionType.ZSTD_COMPRESSION);
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).maxBytesForLevelBase())
        .isEqualTo(16 * MB);
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).targetFileSizeBase())
        .isEqualTo(4 * MB);

    // 未配置的列族不受影响
    assertThat(cf(options, PredefinedColumnFamily.GLOBAL_COLUMN_FAMILY).maxBytesForLevelBase())
        .isEqualTo(64 * MB);
    assertThat(cf(options, PredefinedColumnFamily.DEFAULT_COLUMN_FAMILY).compressionPerLevel())
        .containsExactly(
            CompressionType.NO_COMPRESSION,
            CompressionType.NO_COMPRESSION,
            CompressionType.LZ4_COMPRESSION,
            CompressionType.LZ4_COMPRESSION);
  }

  @Test
  void bottommostCompressionIsOverridablePerFamily() {
    final var configuration = new RocksdbConfiguration();
    family(configuration, "local").setBottommostCompression(CompressionAlgorithm.NO);
    final var options = prepare(configuration);

    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).bottommostCompressionType())
        .isEqualTo(CompressionType.NO_COMPRESSION);
    assertThat(cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY)
            .bottommostCompressionType())
        .isEqualTo(CompressionType.ZSTD_COMPRESSION);
  }

  @Test
  void unknownFamilyNameFailsFast() {
    final var configuration = new RocksdbConfiguration();
    family(configuration, "foo").setCompression(CompressionAlgorithm.ZSTD);

    assertThatThrownBy(() -> prepare(configuration))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("foo")
        .hasMessageContaining("default/local/global/history");
  }

  @Test
  void perFamilyNativeOptionsPassthroughReplacesOnlyThatFamily() {
    final var configuration = new RocksdbConfiguration();
    final var nativeOptions = new Properties();
    nativeOptions.put("write_buffer_size", String.valueOf(4 * MB));
    family(configuration, "local").setOptions(nativeOptions);
    final var options = prepare(configuration);

    // 透传列族整体走用户选项：write_buffer_size 生效
    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY).writeBufferSize())
        .isEqualTo(4 * MB);
    // 其余列族保留程序化调优（按全局预算推导的 memtable 大小，不等于透传值）
    final var derived =
        cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY).writeBufferSize();
    assertThat(derived).isNotEqualTo(4 * MB);
    assertThat(cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY).maxBytesForLevelBase())
        .isEqualTo(64 * MB);
  }

  @Test
  void tombstoneKeysFallBackToGlobalBase() {
    final var configuration = new RocksdbConfiguration();
    configuration.setMinTombstonesForRangeConversion(12);
    family(configuration, "local").setMinTombstonesForRangeConversion(4);
    final var options = prepare(configuration);

    assertThat(cf(options, PredefinedColumnFamily.LOCAL_COLUMN_FAMILY)
            .minTombstonesForRangeConversion())
        .isEqualTo(4);
    assertThat(cf(options, PredefinedColumnFamily.HISTORY_COLUMN_FAMILY)
            .minTombstonesForRangeConversion())
        .isEqualTo(12);
  }

  @Test
  void manifestOptionsTrackingIsAppliedByDefault() {
    final var options = prepare(new RocksdbConfiguration());

    // OPTIONS 提交号入 MANIFEST 默认开启（引擎最优值）
    assertThat(options.dbOptions().trackOptionsFileNumberInManifest()).isTrue();
  }

  @Test
  void periodicCompactionPhaseRecoveryKeyIsAcceptedByNativeParser() {
    // props 字符串通道的键兼容性守护：升级 rocksdbjni 后若该键被移除/改名，这里先炸（11.15.1 曾发生
    // read_io_executor_threads 的同类 OPTIONS 兼容回归），而不是分区开库时炸
    final var props = new Properties();
    props.put("periodic_compaction_phase_recovery_percent", "30");
    assertThat(DBOptions.getDBOptionsFromProps(props)).isNotNull();
  }

  @Test
  void formatVersion8PrefixOptimizationOpenReadWriteSmoke(@TempDir final Path dbDir)
      throws RocksDBException {
    // 默认配置（format_version=8 + IF_FAST_SEEK 前缀存储 + kHashSearch）真实开库读写迭代，
    // 守护 SST 格式与索引形态组合的前向变更
    final var options = prepare(new RocksdbConfiguration());
    final byte[] key = "prefix-key-1".getBytes(StandardCharsets.UTF_8);
    final byte[] value = "value-1".getBytes(StandardCharsets.UTF_8);
    try (var db =
        RocksDB.open(
            new Options(
                options.dbOptions(),
                cf(options, PredefinedColumnFamily.DEFAULT_COLUMN_FAMILY)),
            dbDir.toString())) {
      db.put(key, value);
      assertThat(db.get(key)).isEqualTo(value);
      try (var iterator = db.newIterator()) {
        iterator.seekToFirst();
        assertThat(iterator.isValid()).isTrue();
        assertThat(iterator.key()).isEqualTo(key);
      }
    }
  }
}
