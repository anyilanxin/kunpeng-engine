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
package com.anyilanxin.orcheng.repository.admin;

import com.anyilanxin.orcheng.actor.runtime.Actor;
import com.anyilanxin.orcheng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.orcheng.cluster.cluster.PartitionId;
import com.anyilanxin.orcheng.eventlog.BatchEntryReader;
import com.anyilanxin.orcheng.eventlog.EventLog;
import com.anyilanxin.orcheng.eventlog.LoggedEntry;
import com.anyilanxin.orcheng.eventlog.RecordAvailableListener;
import com.anyilanxin.orcheng.kvstore.RepositoryTransaction;
import com.anyilanxin.orcheng.kvstore.TransactionContext;
import com.anyilanxin.orcheng.protocol.admin.AdminValueLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.AdminValueType;
import com.anyilanxin.orcheng.protocol.admin.impl.AdminRecordMetadata;
import com.anyilanxin.orcheng.protocol.admin.impl.record.DefaultRecordValueMapper;
import com.anyilanxin.orcheng.protocol.admin.record.RecordType;
import com.anyilanxin.orcheng.protocol.admin.record.RecordValueMapper;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.repository.admin.modules.key.MutableKeyRepository;
import com.anyilanxin.orcheng.repository.admin.modules.position.MutablePositionRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 日志事件重放状态机
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class AdminRepositoryProcessService extends Actor implements RecordAvailableListener {
  private static final Logger LOG = LoggerFactory.getLogger(AdminRepositoryProcessService.class);
  private final EventLog logStream;
  private BatchEntryReader logStreamReader;
  private boolean processing = false;
  private long processPosition = -1;
  private MutablePositionRepository repositoryPosition;
  private MutableKeyRepository repositoryKey;
  private final AdminRecordMetadata metadata = new AdminRecordMetadata();
  private RepositoryTransaction currentTransaction;
  private final RaftPartitionResources partitionResources;
  private final PartitionId partitionId;
  private final AdminRepositoryAppliers applier;
  private final AdminRepository repository;
  private final RecordValueMapper valueMapper;
  private final TransactionContext context;
  private final MeterRegistry meterRegistry;

  public AdminRepositoryProcessService(
      final EventLog logStream,
      final AdminRepository repository,
      final PartitionId partitionId,
      final RaftPartitionResources partitionResources,
      final MeterRegistry meterRegistry) {
    this.meterRegistry = meterRegistry;
    applier = repository.getAppliers();
    valueMapper = DefaultRecordValueMapper.getInstance();
    this.logStream = logStream;
    this.repository = repository;
    context = repository.getContext();
    this.partitionId = partitionId;
    this.partitionResources = partitionResources;
  }

  @Override
  protected void onActorStarting() {
    logStreamReader = logStream.newBatchReader();
    initRepositoryPosition();
    logStreamReader.seekToNextBatch(processPosition);
  }

  private void initRepositoryPosition() {
    repositoryPosition = repository.positionRepository();
    repositoryKey = repository.keyRepository();
    processPosition = repositoryPosition.getLastSuccessfulProcessedRecordPosition();
  }

  @Override
  protected void onActorStarted() {
    logStream.registerRecordAvailableListener(this);
    actor.submit(this::processNextReplayEvent);
  }

  @Override
  public void close() {
    logStream.removeRecordAvailableListener(this);
    if (currentTransaction != null) {
      try {
        currentTransaction.rollback();
        currentTransaction = null;
      } catch (final Exception e) {
        throw new RuntimeException(e);
      }
    }
  }

  @Override
  public void onRecordAvailable() {
    actor.submit(this::processNextReplayEvent);
  }

  void processNextReplayEvent() {
    if (processing || !logStreamReader.hasNext()) {
      return;
    }
    processing = true;
    try {
      while (logStreamReader.hasNext()) {
        final BatchEntryReader.Batch batch = logStreamReader.next();
        processReplayEvent(batch);
      }
      processing = false;
      actor.submit(this::processNextReplayEvent);
    } catch (final Exception e) {
      processing = false;
      // 停在失败批次（位置不推进）：越过它会永久丢失该批投影；后续 record-available 触发会从失败位置重试
      LOG.error("Failed to process log records; replay halted at position {}", processPosition, e);
    }
  }

  void processReplayEvent(final BatchEntryReader.Batch batch) throws Exception {
    currentTransaction = context.getCurrentTransaction();
    currentTransaction.run(
        () -> {
          while (batch.hasNext()) {
            final LoggedEntry loggedEvent = batch.next();
            metadata.reset();
            loggedEvent.readMetadata(metadata);
            final AdminValueType valueType = metadata.getValueType();
            final AdminValueLifeCycle lifeCycle = metadata.getLifeCycle();
            final RecordType recordType = metadata.getRecordType();
            final long key = loggedEvent.getKey();
            if (recordType == RecordType.EVENT) {
              final UnifiedRecordValue recordValue = valueMapper.getCacheValue(lifeCycle);
              recordValue.reset();
              loggedEvent.readValue(recordValue);
              applier.applyState(key, valueType, lifeCycle, recordValue);
            }
            processPosition = loggedEvent.getPosition();
            repositoryKey.setKeyIfHigher(key);
          }
          repositoryPosition.markAsProcessed(processPosition);
        });
    currentTransaction.commit();
    currentTransaction = null;
  }
}
