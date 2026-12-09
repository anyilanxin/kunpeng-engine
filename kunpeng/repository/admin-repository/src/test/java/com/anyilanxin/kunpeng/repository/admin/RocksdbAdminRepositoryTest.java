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
package com.anyilanxin.kunpeng.repository.admin;

import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.kunpeng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.protocol.admin.AdminValueLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.AdminValueType;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.delayed.DelayedRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.node.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.node.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.DispatchExecutionState;
import com.anyilanxin.kunpeng.protocol.admin.record.command.DispatchPlanState;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchPlanExecutionLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.delayed.DelayedType;
import com.anyilanxin.kunpeng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.structpack.util.BufferUtil;
import org.agrona.collections.IntHashSet;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 基于 RocksdbTransactionDb 的 AdminRepository 功能测试：position/key/delayed/node/partition 子模块。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class RocksdbAdminRepositoryTest {

  /** 测试用单分区资源视图：resourceId=1、代理资源集合 {1} */
  private static RaftPartitionResources raftResources() {
    return new RaftPartitionResources() {
      @Override
      public int getResourceId() {
        return 1;
      }

      @Override
      public IntHashSet getProxiedResourceIds() {
        final var resourceIds = new IntHashSet();
        resourceIds.add(1);
        return resourceIds;
      }

      @Override
      public PartitionId getPartitionId() {
        return PartitionId.from("admin", 1);
      }
    };
  }

  @TempDir Path tempDir;

  private KvStore<AdminRepositoryColumnFamilies> db;
  private AdminRepository repository;

  @BeforeEach
  void setUp() {
    db =
        new com.anyilanxin.kunpeng.rocksdb.DefaultRocksdbFactory<AdminRepositoryColumnFamilies>()
            .createDb(
                tempDir.toString(),
                new SimpleMeterRegistry(),
                1,
                new RocksdbConfiguration(),
                AdminRepositoryColumnFamilies.DEFAULT);
    repository =
        new RocksdbAdminRepositoryFactory(
                db,
                raftResources(),
                new SimpleMeterRegistry())
            .create();
  }

  @AfterEach
  void tearDown() throws Exception {
    db.close();
  }

  @Test
  void shouldTrackProcessedPosition() {
    // 未处理过任何事件时返回 -1
    assertThat(repository.positionRepository().getLastSuccessfulProcessedRecordPosition())
        .isEqualTo(-1L);

    repository.positionRepository().markAsProcessed(42L);
    assertThat(repository.positionRepository().getLastSuccessfulProcessedRecordPosition())
        .isEqualTo(42L);

    repository.positionRepository().markAsProcessed(100L);
    assertThat(repository.positionRepository().getLastSuccessfulProcessedRecordPosition())
        .isEqualTo(100L);
  }

  @Test
  void shouldGenerateMonotonicallyIncreasingKeys() {
    final var first = repository.keyRepository().nextKey();
    final var second = repository.keyRepository().nextKey();

    assertThat(second).isGreaterThan(first);

    // setKeyIfHigher 只抬升水位，不回退
    repository.keyRepository().setKeyIfHigher(first);
    final var third = repository.keyRepository().nextKey();
    assertThat(third).isGreaterThan(second);
  }

  @Test
  void shouldPersistPositionAndKeysAcrossRepositoryRecreate() {
    repository.positionRepository().markAsProcessed(77L);
    final var lastKey = repository.keyRepository().nextKey();

    // 同一数据库上重建仓库实例，水位应恢复
    final var recreated =
        new RocksdbAdminRepositoryFactory(
                db,
                raftResources(),
                new SimpleMeterRegistry())
            .create();
    assertThat(recreated.positionRepository().getLastSuccessfulProcessedRecordPosition())
        .isEqualTo(77L);
    assertThat(recreated.keyRepository().nextKey()).isGreaterThan(lastKey);
  }

  private static DelayedRecord delayedRecord(
      final long delayedId, final long dueDate) {
    // structpack 序列化要求枚举属性必须显式设置
    return new DelayedRecord()
        .setDelayedId(delayedId)
        .setDueDate(dueDate)
        .setPartitionType(PartitionType.BUSINESS)
        .setDelayedType(DelayedType.BUSINESS_EXECUTION);
  }

  @Test
  void shouldSaveReadAndDeleteDelayedRecords() {
    final var delayed = repository.delayedRepository();

    final var record =
        new DelayedRecord()
            .setDelayedId(10L)
            .setDueDate(1_000L)
            .setDispatchPlanId(1L)
            .setDispatchPlanExecutionId(2L)
            .setPartitionType(PartitionType.BUSINESS)
            .setDelayedType(DelayedType.BUSINESS_EXECUTION);
    delayed.save(10L, record);

    final var read = delayed.getDispatchDelayed(10L);
    assertThat(read).isNotNull();
    assertThat(read.getDueDate()).isEqualTo(1_000L);
    assertThat(read.getDispatchPlanId()).isEqualTo(1L);
    assertThat(read.getDispatchPlanExecutionId()).isEqualTo(2L);

    // 不存在的延时任务
    assertThat(delayed.getDispatchDelayed(999L)).isNull();

    // 删除后主记录与索引一并清理
    delayed.delete(10L, record);
    assertThat(delayed.getDispatchDelayed(10L)).isNull();
  }

  @Test
  void shouldProcessDueDelayedRecordsInDueDateOrder() {
    final var delayed = repository.delayedRepository();

    delayed.save(1L, delayedRecord(1L, 100L));
    delayed.save(2L, delayedRecord(2L, 200L));
    delayed.save(3L, delayedRecord(3L, 300L));

    // 时间戳 250：到期的 100/200 被消费，返回下一个未到期的 dueDate=300。
    // visitor 收到的 record 是复用的 flyweight 实例，必须立即提取标量值
    final var visitedIds = new java.util.ArrayList<Long>();
    final var nextDueDate = delayed.processDelayBefore(250L, record -> {
      visitedIds.add(record.getDelayedId());
      return true;
    });

    assertThat(visitedIds).containsExactlyInAnyOrder(1L, 2L);
    assertThat(nextDueDate).isEqualTo(300L);

    // processDelayBefore 只扫描不删除：删除 1L 后，再次扫描到期任务时它被跳过
    delayed.delete(1L, delayedRecord(1L, 100L));
    final var secondRoundIds = new java.util.ArrayList<Long>();
    final var afterAll = delayed.processDelayBefore(350L, record -> {
      secondRoundIds.add(record.getDelayedId());
      return true;
    });
    assertThat(secondRoundIds).containsExactly(2L, 3L);
    // 全部到期且消费后没有下一个到期时间
    assertThat(afterAll).isEqualTo(-1L);
  }

  @Test
  void processDelayVisitorCanStopConsumption() {
    final var delayed = repository.delayedRepository();
    delayed.save(1L, delayedRecord(1L, 100L));
    delayed.save(2L, delayedRecord(2L, 100L));

    // visitor 返回 false 表示停止，本轮不继续消费
    final var visits = new AtomicInteger();
    final var nextDueDate =
        delayed.processDelayBefore(
            500L,
            record -> {
              visits.incrementAndGet();
              return false;
            });

    assertThat(visits.get()).isEqualTo(1);
    assertThat(nextDueDate).isEqualTo(100L);
    // 数据未被消费，仍然可读
    assertThat(delayed.getDispatchDelayed(2L)).isNotNull();
  }

  @Test
  void shouldManageNodeOrdinals() {
    final var nodeOrdinal = repository.nodeOrdinalRepository();

    final var meta = new NodeOrdinalMetaRecord().setVersion(1).setCreateTime(1_000L);
    nodeOrdinal.save(meta);
    assertThat(nodeOrdinal.getNodeOrdinalMeta()).isNotNull();
    assertThat(nodeOrdinal.getNodeOrdinalMeta().getVersion()).isEqualTo(1);

    nodeOrdinal.update(new NodeOrdinalMetaRecord().setVersion(2).setUpdateTime(2_000L));
    assertThat(nodeOrdinal.getNodeOrdinalMeta().getVersion()).isEqualTo(2);

    final var node = new NodeOrdinalRecord().setMemberId("node-1").setNodeOrdinal(7);
    nodeOrdinal.applied(node);
    final var readNode = nodeOrdinal.getNodeOrdinal("node-1");
    assertThat(readNode).isNotNull();
    assertThat(readNode.getNodeOrdinal()).isEqualTo(7);

    assertThat(nodeOrdinal.getNodeOrdinal("no-such-node")).isNull();
  }

  @Test
  void shouldExposeAppliersAndTransactionContext() {
    assertThat(repository.getAppliers()).isNotNull();
    assertThat(repository.getContext()).isNotNull();
    // 7 个子模块的读写访问器都可用
    assertThat(repository.adminRepository()).isNotNull();
    assertThat(repository.businessRepository()).isNotNull();
    assertThat(repository.delayedRepository()).isNotNull();
    assertThat(repository.keyRepository()).isNotNull();
    assertThat(repository.positionRepository()).isNotNull();
    assertThat(repository.nodeOrdinalRepository()).isNotNull();
    assertThat(repository.partitionResourceRepository()).isNotNull();
  }

  @Test
  void shouldRunOperationsInRepositoryTransactionAtomically() throws Exception {
    final var positionBefore =
        repository.positionRepository().getLastSuccessfulProcessedRecordPosition();

    try {
      repository
          .getContext()
          .runInTransaction(
              () -> {
                repository.positionRepository().markAsProcessed(555L);
                throw new IllegalStateException("abort batch");
              });
    } catch (final RuntimeException ignored) {
      // 事务操作失败，整个批次回滚
    }

    // 回滚后 position 不应推进
    assertThat(repository.positionRepository().getLastSuccessfulProcessedRecordPosition())
        .isEqualTo(positionBefore);
  }

  @Test
  void shouldListPartitionResources() {
    final var partitionResource = repository.partitionResourceRepository();
    assertThat(partitionResource.getPartitionResources()).isEmpty();

    // 通过 applier 通道写入一条分区资源记录（APPLIED 生命周期，value=2）
    final var record =
        new PartitionResourceRecord()
            .setPartitionGroup("test-group")
            .setPartitionId(1)
            .setResourceId(7);
    repository
        .getAppliers()
        .applyState(
            1L,
            com.anyilanxin.kunpeng.protocol.admin.AdminValueType.PARTITION_RESOURCE,
            com.anyilanxin.kunpeng.protocol.admin.AdminValueLifeCycle.fromProtocolValue(
                com.anyilanxin.kunpeng.protocol.admin.AdminValueType.PARTITION_RESOURCE, (short) 2),
            record);

    final List<PartitionResourceRecord> resources = partitionResource.getPartitionResources();
    assertThat(resources).hasSize(1);
    assertThat(resources.get(0).getPartitionGroup()).isEqualTo("test-group");
    assertThat(resources.get(0).getPartitionId()).isEqualTo(1);
    assertThat(partitionResource.getPartitionResource("test-group", 1)).isNotNull();
  }

  /** 业务计划全生命周期（PLAN_CREATED → EXECUTED → 终态）经 applier 通道落库，终态选 COMPLETED/FAILED */
  private void applyBusinessPlanLifecycle(
      final long planId, final DispatchPlanState terminalState) {
    applyBusinessPlanState(
        planId, DispatchPlanState.UNKNOW, BusinessDispatchPlanLifeCycle.PLAN_CREATED.getValueState());
    applyBusinessPlanState(
        planId, DispatchPlanState.EXECUTED, BusinessDispatchPlanLifeCycle.EXECUTED.getValueState());
    final short terminalLifeCycle =
        terminalState == DispatchPlanState.FAILED
            ? BusinessDispatchPlanLifeCycle.FAILED.getValueState()
            : BusinessDispatchPlanLifeCycle.COMPLETED.getValueState();
    applyBusinessPlanState(planId, terminalState, terminalLifeCycle);
  }

  private void applyBusinessPlanState(
      final long planId, final DispatchPlanState state, final short lifeCycleState) {
    final var plan = new BusinessDispatchPlanRecord();
    plan.setDispatchPlanId(planId);
    plan.setDispatchPlanType(BusinessDispatchType.CHANGE_PARTITION);
    plan.setDispatchState(state);
    plan.setApplyPlan(true);
    plan.setInitialize(true);
    plan.setExpectPartitionsCount(2);
    plan.setExpectReplicationFactor(1);
    final var execution = new BusinessDispatchPlanExecutionRecord();
    execution.setDispatchPlanId(planId);
    execution.setDispatchPlanExecutionId(planId * 10 + 1);
    execution.setExecutionOrder(0);
    BufferUtil.copyInto(execution, plan.executionPlan().add());
    repository
        .getAppliers()
        .applyState(
            planId,
            AdminValueType.BUSINESS_DISPATCH,
            AdminValueLifeCycle.fromProtocolValue(
                AdminValueType.BUSINESS_DISPATCH, lifeCycleState),
            plan);
  }

  @Test
  void shouldPersistBusinessPlanTerminalStateAndReleaseSingleSlot() {
    applyBusinessPlanLifecycle(1L, DispatchPlanState.SUCCEED);

    // 回归核心：完结计划终态必须落库——修复前 COMPLETED 只挪指针不落库，记录永远停留在
    // EXECUTED 成为僵尸，单槽闸门（getDispatchPlans + 终态判定）永久误拒后续调度
    final var plansAfterFirst = repository.businessRepository().getDispatchPlans();
    assertThat(plansAfterFirst).extracting(BusinessDispatchPlanRecord::getDispatchState)
        .containsExactly(DispatchPlanState.SUCCEED);

    // -1 = 最新计划：查询 API（businessDispatchQuery）从此可见
    final var latestAfterFirst = repository.businessRepository().getDispatchPlan(-1L);
    assertThat(latestAfterFirst).isNotNull();
    assertThat(latestAfterFirst.getDispatchPlanId()).isEqualTo(1L);
    assertThat(latestAfterFirst.getDispatchState()).isEqualTo(DispatchPlanState.SUCCEED);
  }

  @Test
  void shouldGcPredecessorPlanOnNextCompletionAndStayIdempotent() {
    applyBusinessPlanLifecycle(1L, DispatchPlanState.SUCCEED);
    applyBusinessPlanLifecycle(2L, DispatchPlanState.SUCCEED);

    // 前任计划 #1 及其明细被 GC；最新计划 #2 保留且终态可查
    assertThat(repository.businessRepository().getDispatchPlan(1L)).isNull();
    assertThat(repository.businessRepository().getDispatchPlanExecution(1L, 11L)).isNull();
    final var latest = repository.businessRepository().getDispatchPlan(-1L);
    assertThat(latest.getDispatchPlanId()).isEqualTo(2L);
    assertThat(latest.getDispatchState()).isEqualTo(DispatchPlanState.SUCCEED);
    assertThat(latest.executionPlan()).hasSize(1);

    // 完结事件重放幂等：指针已指向当前计划时不自删，记录仍在且终态不变
    applyBusinessPlanState(
        2L, DispatchPlanState.SUCCEED, BusinessDispatchPlanLifeCycle.COMPLETED.getValueState());
    final var replayed = repository.businessRepository().getDispatchPlan(2L);
    assertThat(replayed).isNotNull();
    assertThat(replayed.getDispatchState()).isEqualTo(DispatchPlanState.SUCCEED);
  }

  @Test
  void shouldPersistFailedPlanTerminalState() {
    // FAILED 与 COMPLETED 共用 dispatchPlanComplete：失败终态同样必须落库，否则僵尸占坑
    applyBusinessPlanLifecycle(1L, DispatchPlanState.FAILED);

    assertThat(repository.businessRepository().getDispatchPlans())
        .extracting(BusinessDispatchPlanRecord::getDispatchState)
        .containsExactly(DispatchPlanState.FAILED);
  }

  @Test
  void failedExecutionReregistersAtChainHeadUntilTerminal() {
    // 回归（扩容 #36 形态）：失败待重试（值态 WAIT）经 FAILED 生命周期回插 ORDER 索引，
    // getNext 仍取到失败执行（链头停在重试执行上）；终态 FAILED 值不回插，getNext 放行后继。
    // 修复前 dispatchPlanExecutionFail 只写明细列族——失败执行对 getNext 不可见，后继越位推进
    final long planId = 3L;
    final var plan = new BusinessDispatchPlanRecord();
    plan.setDispatchPlanId(planId);
    plan.setDispatchPlanType(BusinessDispatchType.CHANGE_PARTITION);
    plan.setDispatchState(DispatchPlanState.EXECUTED);
    plan.setApplyPlan(true);
    plan.setInitialize(true);
    plan.setExpectPartitionsCount(3);
    plan.setExpectReplicationFactor(1);
    for (int order = 0; order < 2; order++) {
      final var execution = new BusinessDispatchPlanExecutionRecord();
      execution.setDispatchPlanId(planId);
      execution.setDispatchPlanExecutionId(planId * 10 + order);
      execution.setExecutionOrder(order);
      execution.setDispatchExecutionState(DispatchExecutionState.WAIT);
      BufferUtil.copyInto(execution, plan.executionPlan().add());
    }
    repository
        .getAppliers()
        .applyState(
            planId,
            AdminValueType.BUSINESS_DISPATCH,
            AdminValueLifeCycle.fromProtocolValue(
                AdminValueType.BUSINESS_DISPATCH,
                BusinessDispatchPlanLifeCycle.PLAN_CREATED.getValueState()),
            plan);

    final var business = repository.businessRepository();
    // 派发（order 0）：EXECUTED 生命周期删除 ORDER 索引条目
    applyExecutionLifecycle(
        planId * 10,
        business
            .getDispatchPlanExecution(planId, planId * 10)
            .setDispatchExecutionState(DispatchExecutionState.EXECUTED),
        BusinessDispatchPlanExecutionLifeCycle.EXECUTED);

    // 失败待重试（处理器已把值态回退 WAIT）：FAILED 事件回插 ORDER 索引，链头仍是 order 0
    applyExecutionLifecycle(
        planId * 10,
        business
            .getDispatchPlanExecution(planId, planId * 10)
            .setDispatchExecutionState(DispatchExecutionState.WAIT),
        BusinessDispatchPlanExecutionLifeCycle.FAILED);
    final var retrying = business.getNextDispatchPlanExecution(planId);
    assertThat(retrying).isNotNull();
    assertThat(retrying.getExecutionOrder()).isZero();

    // 同一执行终态落定（值态 FAILED）：不再回插，getNext 放行 order 1
    applyExecutionLifecycle(
        planId * 10,
        business
            .getDispatchPlanExecution(planId, planId * 10)
            .setDispatchExecutionState(DispatchExecutionState.FAILED),
        BusinessDispatchPlanExecutionLifeCycle.FAILED);
    final var next = business.getNextDispatchPlanExecution(planId);
    assertThat(next).isNotNull();
    assertThat(next.getExecutionOrder()).isEqualTo(1);
  }

  /** 经 applier 通道驱动执行明细生命周期落库 */
  private void applyExecutionLifecycle(
      final long executionId,
      final BusinessDispatchPlanExecutionRecord execution,
      final BusinessDispatchPlanExecutionLifeCycle lifeCycle) {
    repository
        .getAppliers()
        .applyState(
            executionId,
            AdminValueType.BUSINESS_DISPATCH_EXECUTION,
            AdminValueLifeCycle.fromProtocolValue(
                AdminValueType.BUSINESS_DISPATCH_EXECUTION, lifeCycle.getValueState()),
            execution);
  }
}
