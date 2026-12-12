/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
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
package com.anyilanxin.orcheng.engine.bpmn;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anyilanxin.orcheng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.orcheng.actor.scheduling.TimerClock;
import com.anyilanxin.orcheng.eventlog.BatchEntryReader;
import com.anyilanxin.orcheng.eventlog.EventLog;
import com.anyilanxin.orcheng.eventlog.EventLogReader;
import com.anyilanxin.orcheng.eventlog.EventLogWriter;
import com.anyilanxin.orcheng.eventlog.LogFlowControl;
import com.anyilanxin.orcheng.kvstore.KvStore;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.BusinessRepositoryColumnFamilies;
import com.anyilanxin.orcheng.repository.business.BusinessRepositoryFactory;
import com.anyilanxin.orcheng.repository.business.RocksdbBusinessRepositoryFactory;
import com.anyilanxin.orcheng.rocksdb.DefaultRocksdbFactory;
import com.anyilanxin.orcheng.actor.runtime.ActorScheduler;
import com.anyilanxin.orcheng.broker.client.business.commandapi.CommandApiHandle;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.Path;
import java.time.InstantSource;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 引擎级冻结标记恢复测试：broker 手术中重启后内存冻结态丢失，凭 PARTITION_STATE 持久标记重入冻结窗口； 冻结写标记、恢复先清标记再开闸、冻结窗口内幂等。
 * 另覆盖 leader 转移冻结：不写标记、与数据手术冻结互斥、随引擎关闭解除。
 *
 * <p>事件日志与命令面为 mock（空日志空提交），仓储为真实 RocksDB 临时库——静止判定在空日志下立即成立，排干 future 即时完成。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class EngineProcessServiceFreezeRecoveryTest {
  @TempDir Path tempDir;

  private ActorScheduler scheduler;
  private KvStore<BusinessRepositoryColumnFamilies> db;
  private BusinessRepository repository;
  private EventLogWriter logStreamWriter;
  private EventLog logStream;
  private EngineProcessService engine;

  @AfterEach
  void tearDown() throws Exception {
    if (scheduler != null) {
      scheduler.close();
    }
    if (db != null) {
      db.close();
    }
  }

  private void openEngine() throws Exception {
    openEngine(() -> {});
  }

  /** 引擎 actor 启动前执行一次性动作（如预置持久状态）：恢复链在启动过程中读取，启动后再写入会与读标记赛跑 */
  private void openEngine(final Runnable beforeStart) throws Exception {
    db =
        new DefaultRocksdbFactory<BusinessRepositoryColumnFamilies>()
            .createDb(
                tempDir.resolve("live").toString(),
                new SimpleMeterRegistry(),
                0,
                new RocksdbConfiguration(),
                BusinessRepositoryColumnFamilies.DEFAULT);
    logStreamWriter = mock(EventLogWriter.class);
    logStream = mock(EventLog.class);
    final EventLogReader reader = mock(EventLogReader.class);
    final BatchEntryReader batchReader = mock(BatchEntryReader.class);
    when(logStream.newReader()).thenReturn(reader);
    when(logStream.newBatchReader()).thenReturn(batchReader);
    when(logStream.newWriter()).thenReturn(logStreamWriter);
    when(logStream.getLastCommittedPosition()).thenReturn(0L);
    when(logStream.getLastWrittenPosition()).thenReturn(0L);
    when(logStream.getFlowControl()).thenReturn(mock(LogFlowControl.class));
    final RaftPartitionResources partitionResources = mock(RaftPartitionResources.class);
    when(partitionResources.getPartitionId()).thenReturn(PartitionId.from("business-raft", 1));
    // BeanFactory 仅部署解析使用，本测试不处理真实部署记录（null 与 dmn-execution 测试先例一致）
    final BusinessRepositoryFactory repositoryFactory =
        new RocksdbBusinessRepositoryFactory(
            db, partitionResources, null, new SimpleMeterRegistry());
    repository = repositoryFactory.create();

    scheduler =
        ActorScheduler.newActorScheduler()
            .setCpuBoundActorThreadCount(2)
            .setSchedulerName("freeze-recovery-test")
            .build();
    scheduler.start();

    engine =
        new EngineProcessService(
            mock(JobDeliveryPort.class),
            null,
            logStream,
            repositoryFactory,
            mock(CommandApiHandle.class),
            partitionResources,
            mock(InterPartitionCommandSender.class),
            new SimpleMeterRegistry(),
            TimerClock.passthrough(InstantSource.system()),
            scheduler);
    beforeStart.run();
    // 启动引擎 actor：走完 starting→started 相位（日志读写器初始化、恢复链、冻结标记恢复）
    scheduler.submitActor(engine).get(10, TimeUnit.SECONDS);
  }

  private static boolean await(final BooleanSupplier condition, final long timeoutMillis)
      throws InterruptedException {
    final long deadline = System.currentTimeMillis() + timeoutMillis;
    while (System.currentTimeMillis() < deadline) {
      if (condition.getAsBoolean()) {
        return true;
      }
      Thread.sleep(20);
    }
    return condition.getAsBoolean();
  }

  @Test
  void frozenMarkerIsRecoveredAcrossEngineRestart() throws Exception {
    // 手术窗口内崩溃：标记已持久化（drain=true），内存冻结态随进程丢失——崩溃前写入的标记在引擎启动前就在库里
    openEngine(() -> repository.frozenStateRepository().markFrozen(true));

    // 引擎启动恢复链：凭标记重入冻结窗口（含排干），writer 重新冻结
    assertTrue(await(engine::isFrozen, 10_000), "重启后应凭持久标记重入冻结窗口");
    verify(logStreamWriter, timeout(10_000)).freeze();

    // 恢复：先清标记再开闸
    engine.resumeFromFreeze().get(10, TimeUnit.SECONDS);
    assertNull(repository.frozenStateRepository().frozenMarker());
    assertFalse(engine.isFrozen());
    verify(logStreamWriter, timeout(10_000)).unfreeze();
  }

  @Test
  void freezeWritesMarkerAndResumeClearsIt() throws Exception {
    openEngine();
    // 等启动链真正完成（恢复链跑完、监听注册）：生产上冻结命令只能到达已启动的引擎，
    // 提前冻结会与恢复链交错出生产不可能出现的顺序
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);

    final var frozen = engine.freezeAndDrain(false);
    frozen.get(10, TimeUnit.SECONDS);
    assertFalse(repository.frozenStateRepository().frozenMarker(), "冻结应落 drain=false 标记");
    // 幂等：冻结窗口内重复调用（看门狗重发）返回同一在途 future
    assertSame(frozen, engine.freezeAndDrain(true));

    engine.resumeFromFreeze().get(10, TimeUnit.SECONDS);
    assertNull(repository.frozenStateRepository().frozenMarker());
    assertFalse(engine.isFrozen());
  }

  @Test
  void leadershipTransferFreezeLeavesNoMarkerAndCompletesOnceQuiesced() throws Exception {
    openEngine();
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);

    engine.freezeForLeadershipTransfer().get(10, TimeUnit.SECONDS);

    verify(logStreamWriter, timeout(10_000)).freeze();
    assertNull(
        repository.frozenStateRepository().frozenMarker(),
        "转移是秒级的内存状态，不写重启后仍生效的标记");
    assertTrue(engine.isFrozen());
    assertFalse(engine.isFrozenForDataSurgery());

    engine.unfreezeFromLeadershipTransfer().get(10, TimeUnit.SECONDS);

    assertFalse(engine.isFrozen());
    verify(logStreamWriter, timeout(10_000)).unfreeze();
  }

  @Test
  void leadershipTransferFreezeExcludesDataSurgery() throws Exception {
    openEngine();
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);
    engine.freezeForLeadershipTransfer().get(10, TimeUnit.SECONDS);

    // 手术的冻结与收尾都插不进来
    final var surgeryFreeze =
        assertThrows(
            ExecutionException.class, () -> engine.freezeAndDrain(false).get(10, TimeUnit.SECONDS));
    assertThat(surgeryFreeze.getCause()).hasMessageContaining("frozen for a leadership transfer");
    assertThrows(ExecutionException.class, () -> engine.resumeFromFreeze().get(10, TimeUnit.SECONDS));
    assertTrue(engine.isFrozen(), "手术收尾不能解开转移冻结");
    verify(logStreamWriter, never()).unfreeze();

    engine.unfreezeFromLeadershipTransfer().get(10, TimeUnit.SECONDS);

    assertFalse(engine.isFrozen());
  }

  @Test
  void dataSurgeryFreezeExcludesLeadershipTransfer() throws Exception {
    openEngine();
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);
    engine.freezeAndDrain(false).get(10, TimeUnit.SECONDS);

    final var transferFreeze =
        assertThrows(
            ExecutionException.class,
            () -> engine.freezeForLeadershipTransfer().get(10, TimeUnit.SECONDS));
    assertThat(transferFreeze.getCause()).hasMessageContaining("already frozen for DATA_SURGERY");
    assertTrue(engine.isFrozenForDataSurgery());

    // 解除转移冻结对手术冻结是空操作
    engine.unfreezeFromLeadershipTransfer().get(10, TimeUnit.SECONDS);

    assertTrue(engine.isFrozen());
    verify(logStreamWriter, never()).unfreeze();
  }

  @Test
  void unfreezeFromLeadershipTransferIsANoOpWithoutATransferFreeze() throws Exception {
    openEngine();
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);

    engine.unfreezeFromLeadershipTransfer().get(10, TimeUnit.SECONDS);

    assertFalse(engine.isFrozen());
    verify(logStreamWriter, never()).unfreeze();
  }

  @Test
  void closingTheEngineLiftsTheLeadershipTransferFreeze() throws Exception {
    openEngine();
    verify(logStream, timeout(10_000)).registerRecordAvailableListener(engine);
    engine.freezeForLeadershipTransfer().get(10, TimeUnit.SECONDS);

    // 转移成功时老 leader 直接退位、没有人来解冻：随引擎关闭解除
    engine.closeAsync().get(10, TimeUnit.SECONDS);

    assertFalse(engine.isFrozen());
    verify(logStreamWriter, timeout(10_000)).unfreeze();
  }
}
