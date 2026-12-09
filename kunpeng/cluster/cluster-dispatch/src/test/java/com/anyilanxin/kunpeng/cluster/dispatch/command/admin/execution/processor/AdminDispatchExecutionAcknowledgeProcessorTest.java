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
package com.anyilanxin.kunpeng.cluster.dispatch.command.admin.execution.processor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anyilanxin.kunpeng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.kunpeng.cluster.dispatch.command.delayed.DelayedDelayChecker;
import com.anyilanxin.kunpeng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.DispatchExecutionState;
import com.anyilanxin.kunpeng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchPlanExecutionLifeCycle;
import com.anyilanxin.kunpeng.repository.admin.AdminImmutableRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.admin.ImmutableAdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 管理面执行明细 ack 处理器测试：失败 ack 明细回退 WAIT 写 FAILED 事件（getNext 按 WAIT 取件，链头停在重试执行上）、不推进后继； 进行中态防御性跳过。
 *
 * @author zxuanhong
 * @since 2026.12
 */
@SuppressWarnings("unchecked")
class AdminDispatchExecutionAcknowledgeProcessorTest {
  private static final long PLAN_ID = 100L;
  private static final long EXECUTION_ID = 200L;
  private static final long REQUEST_ID = 300L;

  private LogEventWriter writer;
  private ImmutableAdminRepository repositoryAdmin;
  private AdminDispatchExecutionAcknowledgeProcessor processor;
  private AdminLogRecord<AdminDispatchPlanExecutionRecord> record;

  @BeforeEach
  void setUp() {
    writer = mock(LogEventWriter.class);
    final AdminImmutableRepository repository = mock(AdminImmutableRepository.class);
    repositoryAdmin = mock(ImmutableAdminRepository.class);
    when(writer.getRepository()).thenReturn(repository);
    when(repository.adminRepository()).thenReturn(repositoryAdmin);
    when(writer.getDelayChecker()).thenReturn(mock(DelayedDelayChecker.class));
    processor = new AdminDispatchExecutionAcknowledgeProcessor(writer);
    record = mock(AdminLogRecord.class);
    when(record.getRequestId()).thenReturn(REQUEST_ID);
  }

  private AdminDispatchPlanExecutionRecord execution(final DispatchExecutionState state) {
    final AdminDispatchPlanExecutionRecord execution = new AdminDispatchPlanExecutionRecord();
    execution
        .setDispatchPlanId(PLAN_ID)
        .setDispatchPlanExecutionId(EXECUTION_ID)
        .setExecutionOrder(0)
        .setExecutionType(PartitionExecutionType.FREEZE)
        .setDispatchExecutionState(state);
    return execution;
  }

  @Test
  void failedAckReregistersExecutionAtChainHead() {
    // 失败 ack：明细回退 WAIT 写 FAILED 事件（管理面 getNext 按 WAIT 取件，链头停在重试执行上），
    // 处理器不推进后继（修复前不写事件、getNext 越过失败执行）
    when(repositoryAdmin.getDispatchPlanExecution(EXECUTION_ID))
        .thenReturn(execution(DispatchExecutionState.EXECUTED));
    final AdminDispatchPlanExecutionRecord value = execution(DispatchExecutionState.FAILED);
    value.setDispatchMessage("partition 1 is not led by this member");
    when(record.getValue()).thenReturn(value);

    processor.processRecord(record);

    assertEquals(DispatchExecutionState.WAIT, value.getDispatchExecutionState());
    verify(writer)
        .addEvent(EXECUTION_ID, AdminDispatchPlanExecutionLifeCycle.FAILED, REQUEST_ID, value);
    verify(repositoryAdmin, never()).getNextDispatchPlanExecution();
  }

  @Test
  void inProgressAckSkipsStateMachine() {
    // 管理面 ack 入口本已过滤 in-progress（日志后丢弃），处理器收到非终态仅防御：不置终态、不推进
    when(repositoryAdmin.getDispatchPlanExecution(EXECUTION_ID))
        .thenReturn(execution(DispatchExecutionState.EXECUTED));
    when(record.getValue()).thenReturn(execution(DispatchExecutionState.WAIT));

    processor.processRecord(record);

    verify(writer, never())
        .addEvent(anyLong(), any(), anyLong(), any(AdminDispatchPlanExecutionRecord.class));
    verify(repositoryAdmin, never()).getNextDispatchPlanExecution();
  }
}
