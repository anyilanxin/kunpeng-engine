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
package com.anyilanxin.kunpeng.repository.admin.modules.business;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.raft.partition.PartitionMetadata;
import com.anyilanxin.kunpeng.kvstore.ColumnFamily;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.kvstore.TransactionContext;
import com.anyilanxin.kunpeng.kvstore.types.CompositeKeyType;
import com.anyilanxin.kunpeng.kvstore.types.IntType;
import com.anyilanxin.kunpeng.kvstore.types.LongType;
import com.anyilanxin.kunpeng.kvstore.types.StringType;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.common.PartitionInfoMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.DispatchExecutionState;
import com.anyilanxin.kunpeng.repository.admin.AdminRepositoryColumnFamilies;
import com.anyilanxin.kunpeng.repository.admin.AdminRepositoryLoggers;
import com.anyilanxin.kunpeng.repository.admin.modules.business.record.BusinessClusterMetaEntity;
import com.anyilanxin.kunpeng.repository.admin.modules.business.record.BusinessDispatchPlanEntity;
import com.anyilanxin.kunpeng.repository.admin.modules.business.record.BusinessDispatchPlanExecutionEntity;
import com.anyilanxin.kunpeng.structpack.util.BufferUtil;
import java.util.ArrayList;
import java.util.List;
import org.agrona.collections.MutableLong;
import org.agrona.collections.MutableReference;
import org.slf4j.Logger;

/**
 * 业务域仓储实现：业务面调度计划等数据的读写。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessRepository implements MutableBusinessRepository {
  public static final Logger LOG = AdminRepositoryLoggers.ADMIN_REPOSITORY;
  private long nextDueDate;

  private final StringType clusterMetaDbKey;
  private final BusinessClusterMetaEntity clusterMetaValueType;
  private final BusinessClusterMetaRecord clusterMetaBuffer;
  private final ColumnFamily<StringType, BusinessClusterMetaEntity> clusterMetaColumnFamily;

  private final LongType dispatchPlanIdDbKey;
  private final BusinessDispatchPlanEntity dispatchPlanValueType;
  private final BusinessDispatchPlanRecord dispatchPlanBuffer;
  private final ColumnFamily<LongType, BusinessDispatchPlanEntity> dispatchPlanColumnFamily;

  private final StringType lastDispatchPlanKey;
  private final ColumnFamily<StringType, LongType> lastDispatchPlanColumnFamily;

  private final LongType dispatchPlanExecutionIdDbKey;
  private final BusinessDispatchPlanExecutionEntity dispatchPlanExecutionValueType;
  private final BusinessDispatchPlanExecutionRecord dispatchPlanExecutionBuffer;
  private final CompositeKeyType<LongType, LongType> dispatchPlanExecutionCompositeKey;
  private final ColumnFamily<
          CompositeKeyType<LongType, LongType>, BusinessDispatchPlanExecutionEntity>
      dispatchPlanExecutionColumnFamily;

  private final IntType dispatchPlanExecutionOrderDbKey;
  private final CompositeKeyType<LongType, IntType> dispatchPlanOrderCompositeKey;
  private final ColumnFamily<CompositeKeyType<LongType, IntType>, LongType>
      dispatchPlanExecutionOrderColumnFamily;

  public BusinessRepository(
      final KvStore<AdminRepositoryColumnFamilies> db, final TransactionContext transaction) {
    clusterMetaDbKey = new StringType();
    clusterMetaDbKey.wrapString("BUSINESS_CLUSTER_META");
    clusterMetaValueType = new BusinessClusterMetaEntity();
    clusterMetaBuffer = new BusinessClusterMetaRecord();
    clusterMetaColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.BUSINESS_CLUSTER_META,
            transaction,
            clusterMetaDbKey,
            clusterMetaValueType);

    dispatchPlanIdDbKey = new LongType();
    dispatchPlanValueType = new BusinessDispatchPlanEntity();
    dispatchPlanBuffer = new BusinessDispatchPlanRecord();
    dispatchPlanColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.BUSINESS_DISPATCH_PLAN,
            transaction,
            dispatchPlanIdDbKey,
            dispatchPlanValueType);

    lastDispatchPlanKey = new StringType();
    lastDispatchPlanKey.wrapString("LAST_DISPATCH_PLAN");
    lastDispatchPlanColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.BUSINESS_DISPATCH_PLAN_LAST,
            transaction,
            lastDispatchPlanKey,
            dispatchPlanIdDbKey);

    dispatchPlanExecutionIdDbKey = new LongType();
    dispatchPlanExecutionCompositeKey =
        new CompositeKeyType<>(dispatchPlanIdDbKey, dispatchPlanExecutionIdDbKey);
    dispatchPlanExecutionValueType = new BusinessDispatchPlanExecutionEntity();
    dispatchPlanExecutionBuffer = new BusinessDispatchPlanExecutionRecord();
    dispatchPlanExecutionColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.BUSINESS_DISPATCH_PLAN_EXECUTION,
            transaction,
            dispatchPlanExecutionCompositeKey,
            dispatchPlanExecutionValueType);

    dispatchPlanExecutionOrderDbKey = new IntType();
    dispatchPlanOrderCompositeKey =
        new CompositeKeyType<>(dispatchPlanIdDbKey, dispatchPlanExecutionOrderDbKey);
    dispatchPlanExecutionOrderColumnFamily =
        db.createColumnFamily(
            AdminRepositoryColumnFamilies.BUSINESS_DISPATCH_PLAN_EXECUTION_ORDER,
            transaction,
            dispatchPlanOrderCompositeKey,
            dispatchPlanExecutionIdDbKey);
  }

  @Override
  public void saveClusterMeta(final BusinessClusterMetaRecord clusterMeta) {
    clusterMetaValueType.wrap(clusterMeta);
    clusterMetaColumnFamily.put(clusterMetaDbKey, clusterMetaValueType);
  }

  @Override
  public void updateClusterMeta(final BusinessClusterMetaRecord clusterMeta) {
    clusterMetaValueType.wrap(clusterMeta);
    clusterMetaColumnFamily.put(clusterMetaDbKey, clusterMetaValueType);
  }

  @Override
  public void delayedDispatchPlan(final BusinessDispatchPlanRecord dispatchPlan) {
    updateDispatchPlan(dispatchPlan);
  }

  @Override
  public void saveDispatchPlan(final BusinessDispatchPlanRecord dispatchPlan) {
    updateDispatchPlan(dispatchPlan);
    for (final BusinessDispatchPlanExecutionRecord planExecutionRecord :
        dispatchPlan.executionPlan()) {
      saveDispatchPlanExecution(planExecutionRecord);
    }
  }

  @Override
  public void updateDispatchPlan(final BusinessDispatchPlanRecord dispatchPlan) {
    dispatchPlanIdDbKey.wrapLong(dispatchPlan.getDispatchPlanId());
    dispatchPlanValueType.wrap(dispatchPlan);
    dispatchPlanColumnFamily.put(dispatchPlanIdDbKey, dispatchPlanValueType);
  }

  @Override
  public void dispatchPlanComplete(final BusinessDispatchPlanRecord dispatchPlan) {
    final long dispatchPlanId = dispatchPlan.getDispatchPlanId();
    // GC 前任完结计划：get 把前任 id 载入键缓冲，按前任 id 删计划与明细（首份完结计划无前任，跳过）
    if (lastDispatchPlanColumnFamily.get(lastDispatchPlanKey) != null
        && dispatchPlanIdDbKey.getValue() != dispatchPlanId) {
      dispatchPlanColumnFamily.delete(dispatchPlanIdDbKey);
      dispatchPlanExecutionColumnFamily.whileEqualPrefix(
          dispatchPlanIdDbKey,
          (_, _) -> {
            dispatchPlanExecutionColumnFamily.delete(dispatchPlanExecutionCompositeKey);
          });
    }
    // 当前计划终态落库（SUCCEED/FAILED 由处理器置好）：单槽闸门按此判定放行，缺失即僵尸占坑
    updateDispatchPlan(dispatchPlan);
    // "最新完结计划"指针前移到当前计划
    dispatchPlanIdDbKey.wrapLong(dispatchPlanId);
    lastDispatchPlanColumnFamily.put(lastDispatchPlanKey, dispatchPlanIdDbKey);
  }

  @Override
  public void dispatchPlanExecution(
      final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    dispatchPlanIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanId());
    dispatchPlanExecutionOrderDbKey.wrapInt(dispatchPlanExecution.getExecutionOrder());
    dispatchPlanExecutionIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanExecutionId());
    dispatchPlanExecutionOrderColumnFamily.delete(dispatchPlanOrderCompositeKey);
  }

  @Override
  public void dispatchPlanExecutionFail(
      final long key, final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    saveFinishedDispatchPlanExecution(dispatchPlanExecution);
    if (dispatchPlanExecution.getDispatchExecutionState() != DispatchExecutionState.FAILED) {
      // 失败待重试（明细回退 WAIT）：回插 ORDER 索引，串行链头保持在重试执行上直至终态；
      // 终态 FAILED 值不回插，避免已完结明细被 getNext 再次取到
      dispatchPlanIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanId());
      dispatchPlanExecutionOrderDbKey.wrapInt(dispatchPlanExecution.getExecutionOrder());
      dispatchPlanExecutionIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanExecutionId());
      dispatchPlanExecutionOrderColumnFamily.put(
          dispatchPlanOrderCompositeKey, dispatchPlanExecutionIdDbKey);
    }
  }

  @Override
  public void dispatchPlanExecutionSuccess(
      final long key, final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    saveFinishedDispatchPlanExecution(dispatchPlanExecution);
  }

  @Override
  public void dispatchPlanExecutionProgress(
      final long key, final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    saveFinishedDispatchPlanExecution(dispatchPlanExecution);
  }

  /** 只更新执行明细列族，不回写 ORDER 索引，避免 getNextDispatchPlanExecution 重复取到 */
  private void saveFinishedDispatchPlanExecution(
      final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    dispatchPlanIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanId());
    dispatchPlanExecutionIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanExecutionId());
    dispatchPlanExecutionValueType.wrap(dispatchPlanExecution);
    dispatchPlanExecutionColumnFamily.put(
        dispatchPlanExecutionCompositeKey, dispatchPlanExecutionValueType);
  }

  private void saveDispatchPlanExecution(
      final BusinessDispatchPlanExecutionRecord dispatchPlanExecution) {
    dispatchPlanExecutionIdDbKey.wrapLong(dispatchPlanExecution.getDispatchPlanExecutionId());
    dispatchPlanExecutionValueType.wrap(dispatchPlanExecution);
    dispatchPlanExecutionColumnFamily.put(
        dispatchPlanExecutionCompositeKey, dispatchPlanExecutionValueType);

    dispatchPlanExecutionOrderDbKey.wrapInt(dispatchPlanExecution.getExecutionOrder());
    dispatchPlanExecutionOrderColumnFamily.put(
        dispatchPlanOrderCompositeKey, dispatchPlanExecutionIdDbKey);
  }

  @Override
  public BusinessDispatchPlanExecutionRecord getNextDispatchPlanExecution(
      final long dispatchPlanId) {
    final MutableReference<BusinessDispatchPlanExecutionRecord> reference =
        new MutableReference<>();
    dispatchPlanIdDbKey.wrapLong(dispatchPlanId);
    dispatchPlanExecutionOrderColumnFamily.whileEqualPrefix(
        dispatchPlanIdDbKey,
        (_, _) -> {
          if (dispatchPlanExecutionColumnFamily.get(dispatchPlanExecutionCompositeKey) != null) {
            dispatchPlanExecutionValueType.unwrap(dispatchPlanExecutionBuffer);
            final DispatchExecutionState state =
                dispatchPlanExecutionBuffer.getDispatchExecutionState();
            if (state == DispatchExecutionState.SUCCEED || state == DispatchExecutionState.FAILED) {
              // 终态明细的残留索引条目（正常流程在派发时即删；迟到终态 ack 与失败重注册交错时会留下）：
              // 跳过不返回——串行队列只产出非终态执行，否则链头会派发已完结明细且 ack 被幂等守卫跳过、链路停摆
              return true;
            }
            reference.set(dispatchPlanExecutionBuffer);
            return false;
          }
          return true;
        });
    return reference.get();
  }

  @Override
  public List<PartitionInfoMetaRecord> getPartitionInfoMeta(final String memberId) {
    final List<PartitionInfoMetaRecord> metaRecords = new ArrayList<>();
    final BusinessClusterMetaRecord clusterMeta = getClusterMeta();
    for (final PartitionInfoMetaRecord partitionInfoMetaRecord : clusterMeta.meta()) {
      final PartitionMetadata metadata = partitionInfoMetaRecord.toMetadata();
      if (metadata.members().contains(MemberId.from(memberId))) {
        metaRecords.add(partitionInfoMetaRecord);
      }
    }
    return metaRecords;
  }

  @Override
  public BusinessClusterMetaRecord getClusterMeta() {
    if (clusterMetaColumnFamily.get(clusterMetaDbKey) != null) {
      return clusterMetaValueType.unwrap(clusterMetaBuffer);
    }
    return null;
  }

  @Override
  public PartitionInfoMetaRecord getPartitionMeta(
      final String partitionGroup, final int partitionId) {
    final BusinessClusterMetaRecord clusterMeta = getClusterMeta();
    if (clusterMeta != null) {
      for (final PartitionInfoMetaRecord metaRecord : clusterMeta.meta()) {
        if (partitionGroup.equals(metaRecord.getPartitionGroup())
            && partitionId == metaRecord.getPartitionId()) {
          return metaRecord;
        }
      }
    }
    return null;
  }

  @Override
  public List<BusinessDispatchPlanRecord> getDispatchPlans() {
    final List<BusinessDispatchPlanRecord> plans = new ArrayList<>();
    dispatchPlanColumnFamily.forEach(
        (_, _) -> {
          final BusinessDispatchPlanRecord record = new BusinessDispatchPlanRecord();
          BufferUtil.copyInto(dispatchPlanValueType.unwrap(dispatchPlanBuffer), record);
          plans.add(record);
        });
    return plans;
  }

  @Override
  public BusinessDispatchPlanRecord getDispatchPlan(final long dispatchPlanId) {
    long targetPlanId = dispatchPlanId;
    if (targetPlanId < 0) {
      // -1 = 最新计划：取列族内最大计划 id（最新计划记录必留列族——前任仅在后续计划完结时才被 GC）
      final MutableLong maxPlanId = new MutableLong(-1);
      dispatchPlanColumnFamily.forEach(
          (key, _) -> {
            final long planId = key.getValue();
            if (planId > maxPlanId.get()) {
              maxPlanId.set(planId);
            }
          });
      if (maxPlanId.get() < 0) {
        return null;
      }
      targetPlanId = maxPlanId.get();
    }
    dispatchPlanIdDbKey.wrapLong(targetPlanId);
    if (dispatchPlanColumnFamily.get(dispatchPlanIdDbKey) != null) {
      final BusinessDispatchPlanRecord planRecord =
          dispatchPlanValueType.unwrap(dispatchPlanBuffer);
      dispatchPlanExecutionColumnFamily.whileEqualPrefix(
          dispatchPlanIdDbKey,
          (_, _) -> {
            BufferUtil.copyInto(
                dispatchPlanExecutionValueType.unwrap(dispatchPlanExecutionBuffer),
                planRecord.executionPlan().add());
          });
      return planRecord;
    }
    return null;
  }

  @Override
  public BusinessDispatchPlanExecutionRecord getDispatchPlanExecution(
      final long dispatchPlanId, final long dispatchPlanExecutionId) {
    dispatchPlanIdDbKey.wrapLong(dispatchPlanId);
    dispatchPlanExecutionIdDbKey.wrapLong(dispatchPlanExecutionId);
    if (dispatchPlanExecutionColumnFamily.get(dispatchPlanExecutionCompositeKey) != null) {
      return dispatchPlanExecutionValueType.unwrap(dispatchPlanExecutionBuffer);
    }
    return null;
  }
}
