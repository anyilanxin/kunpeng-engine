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
package com.anyilanxin.orcheng.engine.query.business.instance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.anyilanxin.orcheng.bpm.common.BpmnElementType;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.variable.VariableRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.activityinstance.ActivityInstanceState;
import com.anyilanxin.orcheng.protocol.business.record.command.processinstance.ProcessInstanceState;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.modules.activityinstance.MutableActivityInstanceRepository;
import com.anyilanxin.orcheng.repository.business.modules.historyarchive.MutableHistoryArchiveRepository;
import com.anyilanxin.orcheng.repository.business.modules.processinstance.MutableProcessInstanceRepository;
import com.anyilanxin.orcheng.repository.business.modules.variable.MutableVariableRepository;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/**
 * 流程实例详情查询处理器单元测试：验证运行中实例合并历史归档（已完结活动与历史节点变量）与活跃列族（进行中活动与活跃变量，活跃优先），以及活动按起止时间升序排列。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class ProcessInstanceDetailProcessorTest {

  private final ProcessInstanceDetailProcessor processor = new ProcessInstanceDetailProcessor();

  @Test
  void shouldMergeArchivedAndActiveActivitiesAndVariablesForRunningInstance() {
    final long instanceId = 1000L;
    final long startActId = 1001L;
    final long doneTaskActId = 1002L;
    final long activeTaskActId = 1003L;

    final BusinessRepository repo = mock(BusinessRepository.class);
    final MutableHistoryArchiveRepository archive = mock(MutableHistoryArchiveRepository.class);
    final MutableProcessInstanceRepository piRepo = mock(MutableProcessInstanceRepository.class);
    final MutableActivityInstanceRepository actRepo = mock(MutableActivityInstanceRepository.class);
    final MutableVariableRepository varRepo = mock(MutableVariableRepository.class);
    when(repo.historyArchiveRepository()).thenReturn(archive);
    when(repo.processInstanceRepository()).thenReturn(piRepo);
    when(repo.instanceRepository()).thenReturn(actRepo);
    when(repo.variableRepository()).thenReturn(varRepo);

    final ProcessInstanceRecord running =
        instance(
            "expense", "差旅报销", 900L, ProcessInstanceState.ACTIVATED, 100L, -1L, "BIZ-1", "alice");
    when(archive.getProcessInstance(instanceId)).thenReturn(null);
    when(piRepo.getRecord(instanceId)).thenReturn(running);

    final ActivityInstanceRecord archivedStart =
        activity(
            "StartEvent_1",
            "开始",
            BpmnElementType.START_EVENT,
            ActivityInstanceState.COMPLETED,
            100L,
            105L);
    final ActivityInstanceRecord archivedTask =
        activity(
            "Task_Dept",
            "部门审批",
            BpmnElementType.USER_TASK,
            ActivityInstanceState.COMPLETED,
            106L,
            150L);
    final ActivityInstanceRecord activeTask =
        activity(
            "Task_Finance",
            "财务复核",
            BpmnElementType.USER_TASK,
            ActivityInstanceState.ACTIVE,
            151L,
            -1L);

    doAnswer(
            inv -> {
              final BiConsumer<Long, ActivityInstanceRecord> consumer = inv.getArgument(1);
              // 故意倒序喂入，验证处理器按 startTime 升序输出
              consumer.accept(doneTaskActId, archivedTask);
              consumer.accept(startActId, archivedStart);
              return null;
            })
        .when(archive)
        .forEachActivityInstance(eq(instanceId), any());

    final VariableRecord archivedTaskVar = variable(Map.of("approved", true));
    final VariableRecord archivedRootVar = variable(Map.of("amount", 100L));
    final VariableRecord activeRootVar = variable(Map.of("amount", 200L, "applicant", "alice"));
    final VariableRecord activeTaskVar = variable(Map.of("reviewer", "bob"));

    doAnswer(
            inv -> {
              final BiConsumer<Long, VariableRecord> consumer = inv.getArgument(1);
              consumer.accept(doneTaskActId, archivedTaskVar);
              consumer.accept(instanceId, archivedRootVar);
              return null;
            })
        .when(archive)
        .forEachVariable(eq(instanceId), any());

    when(actRepo.getActivityByProcessInstanceId(instanceId)).thenReturn(List.of(activeTaskActId));
    when(actRepo.getRecord(activeTaskActId)).thenReturn(activeTask);
    // 活跃列族中的流程变量应覆盖归档快照
    when(varRepo.getRecord(instanceId)).thenReturn(Optional.of(activeRootVar));
    when(varRepo.getRecord(activeTaskActId)).thenReturn(Optional.of(activeTaskVar));

    final ProcessInstanceDetailVo result =
        (ProcessInstanceDetailVo)
            processor.process(repo, new ProcessInstanceDetailQueryVo(1, instanceId));

    assertFalse(result.completed(), "运行中实例 completed 应为 false");
    assertEquals(3, result.activities().size(), "应包含归档与活跃全部 3 个活动");
    assertEquals(
        List.of(startActId, doneTaskActId, activeTaskActId),
        result.activities().stream().map(ProcessInstanceDetailVo.Activity::id).toList(),
        "活动按开始时间升序排列");
    assertEquals("COMPLETED", result.activities().get(0).state());
    assertEquals("ACTIVE", result.activities().get(2).state());

    assertEquals(3, result.variables().size(), "应合并流程根变量 + 已归档节点变量 + 活跃节点变量");
    final Map<Long, Map<String, Object>> varMap =
        result.variables().stream()
            .collect(
                Collectors.toMap(
                    ProcessInstanceDetailVo.VariableScope::scopeId,
                    ProcessInstanceDetailVo.VariableScope::variables));
    assertEquals(200L, varMap.get(instanceId).get("amount"), "活跃流程变量应覆盖归档值");
    assertEquals(true, varMap.get(doneTaskActId).get("approved"), "已完结节点变量应保留");
    assertEquals("bob", varMap.get(activeTaskActId).get("reviewer"), "进行中节点变量应保留");
  }

  @Test
  void shouldSortCompletedInstanceActivitiesChronologically() {
    final long instanceId = 2000L;
    final BusinessRepository repo = mock(BusinessRepository.class);
    final MutableHistoryArchiveRepository archive = mock(MutableHistoryArchiveRepository.class);
    when(repo.historyArchiveRepository()).thenReturn(archive);

    final ProcessInstanceRecord completed =
        instance(
            "expense", "差旅报销", 900L, ProcessInstanceState.COMPLETED, 100L, 300L, "BIZ-2", "alice");
    when(archive.getProcessInstance(instanceId)).thenReturn(completed);

    doAnswer(
            inv -> {
              final BiConsumer<Long, ActivityInstanceRecord> consumer = inv.getArgument(1);
              consumer.accept(
                  2002L,
                  activity(
                      "EndEvent_1",
                      "结束",
                      BpmnElementType.END_EVENT,
                      ActivityInstanceState.COMPLETED,
                      290L,
                      300L));
              consumer.accept(
                  2001L,
                  activity(
                      "StartEvent_1",
                      "开始",
                      BpmnElementType.START_EVENT,
                      ActivityInstanceState.COMPLETED,
                      100L,
                      110L));
              return null;
            })
        .when(archive)
        .forEachActivityInstance(eq(instanceId), any());

    final ProcessInstanceDetailVo result =
        (ProcessInstanceDetailVo)
            processor.process(repo, new ProcessInstanceDetailQueryVo(1, instanceId));

    assertTrue(result.completed(), "已完结实例 completed 应为 true");
    assertEquals(
        List.of(2001L, 2002L),
        result.activities().stream().map(ProcessInstanceDetailVo.Activity::id).toList(),
        "已完结实例活动按开始时间升序排列");
  }

  private static ProcessInstanceRecord instance(
      final String definitionKey,
      final String definitionName,
      final long definitionId,
      final ProcessInstanceState state,
      final long startTime,
      final long endTime,
      final String businessKey,
      final String startUser) {
    final ProcessInstanceRecord record = mock(ProcessInstanceRecord.class);
    when(record.getProcessDefinitionKey()).thenReturn(definitionKey);
    when(record.getProcessDefinitionName()).thenReturn(definitionName);
    when(record.getProcessDefinitionId()).thenReturn(definitionId);
    when(record.getState()).thenReturn(state);
    when(record.getStartTime()).thenReturn(startTime);
    when(record.getEndTime()).thenReturn(endTime);
    when(record.getBusinessKey()).thenReturn(businessKey);
    when(record.getStartUserId()).thenReturn(startUser);
    when(record.getTenantId()).thenReturn("<default>");
    return record;
  }

  private static ActivityInstanceRecord activity(
      final String key,
      final String name,
      final BpmnElementType type,
      final ActivityInstanceState state,
      final long startTime,
      final long endTime) {
    final ActivityInstanceRecord record = mock(ActivityInstanceRecord.class);
    when(record.getActivityDefinitionKey()).thenReturn(key);
    when(record.getActivityDefinitionName()).thenReturn(name);
    when(record.getActivityDefinitionType()).thenReturn(type);
    when(record.getParentActivityInstanceId()).thenReturn(-1L);
    when(record.getState()).thenReturn(state);
    when(record.getStartTime()).thenReturn(startTime);
    when(record.getEndTime()).thenReturn(endTime);
    return record;
  }

  private static VariableRecord variable(final Map<String, Object> values) {
    final VariableRecord record = mock(VariableRecord.class);
    when(record.getVariables()).thenReturn(values);
    return record;
  }
}
