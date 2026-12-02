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
package com.anyilanxin.kunpeng.repository.business.modules.historyarchive;

import com.anyilanxin.kunpeng.kvstore.ColumnFamily;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.kvstore.TransactionContext;
import com.anyilanxin.kunpeng.kvstore.types.BufferViewType;
import com.anyilanxin.kunpeng.kvstore.types.CompositeKeyType;
import com.anyilanxin.kunpeng.kvstore.types.EnumType;
import com.anyilanxin.kunpeng.kvstore.types.LongType;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.variable.VariableRecord;
import com.anyilanxin.kunpeng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.kunpeng.repository.business.BusinessRepositoryColumnFamilies;
import com.anyilanxin.kunpeng.repository.business.DataSplitRegister;
import com.anyilanxin.kunpeng.repository.business.ResourceDataSplit.DataVisitor;
import com.anyilanxin.kunpeng.repository.business.RockResourceDataSplit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import org.agrona.DirectBuffer;
import org.agrona.ExpandableArrayBuffer;

/**
 * 历史归档域仓储实现。
 *
 * <p>归档行 value 为终态事件 Record 的透传编码帧（structpack 自描述帧原样落库），读侧按实体类型解码—— 零新协议实体、零申号，Record
 * 字段演进即归档格式演进。摘要列族存储键为实例 id 按位取反，使升序遍历即实例 id 降序（最新完结在前）； 明细列族键为 实例 id + 实体类型 + 实体 id，实例 id
 * 前缀扫描即该实例全部明细。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class HistoryArchiveRepository
    implements MutableHistoryArchiveRepository, RockResourceDataSplit {
  /** 摘要行存储键：实例 id 按位取反 */
  private final LongType indexDbKey;

  private final BufferViewType indexFrameValue;
  private final ColumnFamily<LongType, BufferViewType> indexColumnFamily;

  /** 明细行存储键三段：实例 id + 实体类型 + 实体 id */
  private final LongType detailInstanceIdDbKey;

  private final EnumType<HistoryArchiveEntityType> detailEntityTypeDbKey;
  private final LongType detailEntityIdDbKey;
  private final CompositeKeyType<
          CompositeKeyType<LongType, EnumType<HistoryArchiveEntityType>>, LongType>
      detailDbKey;
  private final BufferViewType detailFrameValue;
  private final ColumnFamily<
          CompositeKeyType<
              CompositeKeyType<LongType, EnumType<HistoryArchiveEntityType>>, LongType>,
          BufferViewType>
      detailColumnFamily;

  /** 归档帧编码中间缓冲（Record 透传编码写入列族前先落此缓冲） */
  private final ExpandableArrayBuffer frameBuffer = new ExpandableArrayBuffer(2048);

  // 各实体类型解码复用缓冲（迭代/单查共用，跨调用覆写）
  private final ProcessInstanceRecord processInstanceRecordBuffer = new ProcessInstanceRecord();
  private final ActivityInstanceRecord activityInstanceRecordBuffer = new ActivityInstanceRecord();
  private final UserTaskRecord userTaskRecordBuffer = new UserTaskRecord();
  private final VariableRecord variableRecordBuffer = new VariableRecord();

  public HistoryArchiveRepository(
      final KvStore<BusinessRepositoryColumnFamilies> db,
      final TransactionContext transaction,
      final DataSplitRegister splitRegister) {
    splitRegister.register(this);
    indexDbKey = new LongType();
    indexFrameValue = new BufferViewType();
    indexColumnFamily =
        db.createColumnFamily(
            BusinessRepositoryColumnFamilies.HISTORY_ARCHIVE_INDEX,
            transaction,
            indexDbKey,
            indexFrameValue);

    detailInstanceIdDbKey = new LongType();
    detailEntityTypeDbKey = new EnumType<>(HistoryArchiveEntityType.class);
    detailEntityIdDbKey = new LongType();
    detailDbKey =
        new CompositeKeyType<>(
            new CompositeKeyType<>(detailInstanceIdDbKey, detailEntityTypeDbKey),
            detailEntityIdDbKey);
    detailFrameValue = new BufferViewType();
    detailColumnFamily =
        db.createColumnFamily(
            BusinessRepositoryColumnFamilies.HISTORY_ARCHIVE_DETAIL,
            transaction,
            detailDbKey,
            detailFrameValue);
  }

  @Override
  public void saveProcessInstance(
      final long processInstanceId, final ProcessInstanceRecord record) {
    indexDbKey.wrapLong(~processInstanceId);
    writeFrame(record, indexFrameValue);
    indexColumnFamily.put(indexDbKey, indexFrameValue);
  }

  @Override
  public void saveActivityInstance(
      final long processInstanceId, final ActivityInstanceRecord record) {
    wrapDetailKey(
        processInstanceId,
        HistoryArchiveEntityType.ACTIVITY_INSTANCE,
        record.getActivityInstanceId());
    writeFrame(record, detailFrameValue);
    detailColumnFamily.put(detailDbKey, detailFrameValue);
  }

  @Override
  public void saveUserTask(final long processInstanceId, final UserTaskRecord record) {
    wrapDetailKey(processInstanceId, HistoryArchiveEntityType.USER_TASK, record.getTaskId());
    writeFrame(record, detailFrameValue);
    detailColumnFamily.put(detailDbKey, detailFrameValue);
  }

  @Override
  public void saveVariable(final long processInstanceId, final VariableRecord record) {
    wrapDetailKey(processInstanceId, HistoryArchiveEntityType.VARIABLE, record.getScopId());
    writeFrame(record, detailFrameValue);
    detailColumnFamily.put(detailDbKey, detailFrameValue);
  }

  @Override
  public void deleteByInstance(final long processInstanceId) {
    // 先收集该实例全部明细行的（实体类型, 实体 id）再删除——迭代与删除分离，避免边迭代边删的不确定行为
    detailInstanceIdDbKey.wrapLong(processInstanceId);
    final List<HistoryArchiveEntityType> entityTypes = new ArrayList<>();
    final List<Long> entityIds = new ArrayList<>();
    detailColumnFamily.whileEqualPrefix(
        detailInstanceIdDbKey,
        (key, _) -> {
          entityTypes.add(key.getFirst().getSecond().getValue());
          entityIds.add(key.getSecond().getValue());
          return true;
        });
    for (int i = 0; i < entityTypes.size(); i++) {
      wrapDetailKey(processInstanceId, entityTypes.get(i), entityIds.get(i));
      detailColumnFamily.delete(detailDbKey);
    }
    indexDbKey.wrapLong(~processInstanceId);
    indexColumnFamily.delete(indexDbKey);
  }

  @Override
  public void whileInstanceReverse(
      final long startAfterInstanceId,
      final BiFunction<Long, ProcessInstanceRecord, Boolean> callback) {
    if (startAfterInstanceId > 0) {
      // 游标续扫：存储键 ~id 升序遍历即实例 id 降序；从游标存储键的严格后继（~id + 1 = -id）起
      indexDbKey.wrapLong(~startAfterInstanceId + 1);
      indexColumnFamily.whileTrue(
          indexDbKey,
          (key, value) ->
              callback.apply(~key.getValue(), decodeFrame(value, processInstanceRecordBuffer)));
    } else {
      indexColumnFamily.whileTrue(
          (key, value) ->
              callback.apply(~key.getValue(), decodeFrame(value, processInstanceRecordBuffer)));
    }
  }

  @Override
  public ProcessInstanceRecord getProcessInstance(final long processInstanceId) {
    indexDbKey.wrapLong(~processInstanceId);
    final BufferViewType frame = indexColumnFamily.get(indexDbKey);
    if (frame != null) {
      return decodeFrame(frame, processInstanceRecordBuffer);
    }
    return null;
  }

  @Override
  public void forEachActivityInstance(
      final long processInstanceId, final BiConsumer<Long, ActivityInstanceRecord> consumer) {
    wrapDetailPrefix(processInstanceId, HistoryArchiveEntityType.ACTIVITY_INSTANCE);
    detailColumnFamily.whileEqualPrefix(
        detailDbKey.getFirst(),
        (key, value) -> {
          consumer.accept(
              key.getSecond().getValue(), decodeFrame(value, activityInstanceRecordBuffer));
          return true;
        });
  }

  @Override
  public void forEachUserTask(
      final long processInstanceId, final BiConsumer<Long, UserTaskRecord> consumer) {
    wrapDetailPrefix(processInstanceId, HistoryArchiveEntityType.USER_TASK);
    detailColumnFamily.whileEqualPrefix(
        detailDbKey.getFirst(),
        (key, value) -> {
          consumer.accept(key.getSecond().getValue(), decodeFrame(value, userTaskRecordBuffer));
          return true;
        });
  }

  @Override
  public void forEachVariable(
      final long processInstanceId, final BiConsumer<Long, VariableRecord> consumer) {
    wrapDetailPrefix(processInstanceId, HistoryArchiveEntityType.VARIABLE);
    detailColumnFamily.whileEqualPrefix(
        detailDbKey.getFirst(),
        (key, value) -> {
          consumer.accept(key.getSecond().getValue(), decodeFrame(value, variableRecordBuffer));
          return true;
        });
  }

  @Override
  public void splitLocalFamilyData(final int resourceId, final DataVisitor visitor) {
    // 摘要行存储键为实例 id 取反，还原后按高位资源 id 过滤；明细行实例 id 段为原值直接过滤
    indexColumnFamily.forEach(
        (key, value) -> {
          if (check(~key.getValue(), resourceId)) {
            visitor.visit(
                writeKey(key, BusinessRepositoryColumnFamilies.HISTORY_ARCHIVE_INDEX),
                writeValue(value));
          }
        });
    detailColumnFamily.forEach(
        (key, value) -> {
          if (check(key.getFirst().getFirst().getValue(), resourceId)) {
            visitor.visit(
                writeKey(key, BusinessRepositoryColumnFamilies.HISTORY_ARCHIVE_DETAIL),
                writeValue(value));
          }
        });
  }

  private void wrapDetailKey(
      final long processInstanceId,
      final HistoryArchiveEntityType entityType,
      final long entityId) {
    detailInstanceIdDbKey.wrapLong(processInstanceId);
    detailEntityTypeDbKey.setValue(entityType);
    detailEntityIdDbKey.wrapLong(entityId);
  }

  private void wrapDetailPrefix(
      final long processInstanceId, final HistoryArchiveEntityType entityType) {
    detailInstanceIdDbKey.wrapLong(processInstanceId);
    detailEntityTypeDbKey.setValue(entityType);
  }

  /** Record 透传编码为归档帧：写入中间缓冲后以零拷贝视图交给列族 */
  private void writeFrame(final UnifiedRecordValue<?> record, final BufferViewType target) {
    record.write(frameBuffer, 0);
    target.wrapBuffer(frameBuffer, 0, record.getLength());
  }

  /** 归档帧解码为 Record（写入复用缓冲） */
  private <T extends UnifiedRecordValue<T>> T decodeFrame(
      final BufferViewType frame, final T recordBuffer) {
    final DirectBuffer view = frame.getValue();
    recordBuffer.wrap(view, 0, view.capacity());
    return recordBuffer;
  }
}
