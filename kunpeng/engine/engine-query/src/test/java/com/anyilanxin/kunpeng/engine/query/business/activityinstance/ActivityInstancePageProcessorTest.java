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
package com.anyilanxin.kunpeng.engine.query.business.activityinstance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.activityinstance.ActivityInstanceState;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import com.anyilanxin.kunpeng.repository.business.modules.activityinstance.MutableActivityInstanceRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 活动实例分页处理器：终态过滤、limit 截断、nextCursor 有据可依、cursor 透传。 */
class ActivityInstancePageProcessorTest {

  @Test
  void shouldFilterTerminalRowsAndCarryCursor() {
    final var repository = mock(BusinessRepository.class);
    final var instanceRepository = mock(MutableActivityInstanceRepository.class);
    org.mockito.Mockito.when(repository.instanceRepository()).thenReturn(instanceRepository);
    // 模拟索引扫描：5 行（2 终态跳过）
    stubScan(
        instanceRepository,
        List.of(
            row(11, ActivityInstanceState.COMPLETED),
            row(12, ActivityInstanceState.ACTIVE),
            row(13, ActivityInstanceState.TERMINATED),
            row(14, ActivityInstanceState.ACTIVE),
            row(15, ActivityInstanceState.TAKING)));

    final var processor = new ActivityInstancePageProcessor();
    assertEquals(QueryTypes.ACTIVITY_INSTANCE_PAGE, processor.type());

    // limit=2：收 12/14，满页后再命中 15 即停（nextCursor=14）
    final var page =
        (ActivityInstancePageVo)
            processor.process(repository, new ActivityInstanceQueryVo(1, 100, "task-a", 0, 2));
    assertEquals(List.of(12L, 14L), page.rows().stream().map(ActivityInstancePageVo.Row::activityInstanceId).toList());
    assertEquals(14L, page.nextCursor());

    // cursor 严格后继：从 14 续扫，只剩 15
    final var next =
        (ActivityInstancePageVo)
            processor.process(repository, new ActivityInstanceQueryVo(1, 100, "task-a", 14, 2));
    assertEquals(List.of(15L), next.rows().stream().map(ActivityInstancePageVo.Row::activityInstanceId).toList());
    assertNull(next.nextCursor());
  }

  @Test
  void shouldMapRowFieldsAndRejectBlankActivityKey() {
    final var repository = mock(BusinessRepository.class);
    final var instanceRepository = mock(MutableActivityInstanceRepository.class);
    org.mockito.Mockito.when(repository.instanceRepository()).thenReturn(instanceRepository);
    stubScan(instanceRepository, List.of(record(21, ActivityInstanceState.ACTIVE)));

    final var page =
        (ActivityInstancePageVo)
            processor().process(repository, new ActivityInstanceQueryVo(3, 200, "watch", 0, 50));
    final var row = page.rows().get(0);
    assertEquals(21L, row.activityInstanceId());
    assertEquals(210L, row.processInstanceId());
    assertEquals("proc-200", row.processDefinitionKey());
    assertEquals("watch", row.activityDefinitionKey());
    assertEquals("ACTIVE", row.state());
    assertNotNull(row.startTime());

    assertThrows(
        IllegalArgumentException.class,
        () -> processor().process(repository, new ActivityInstanceQueryVo(3, 200, " ", 0, 50)));
    assertThrows(
        IllegalArgumentException.class,
        () -> processor().process(repository, new ActivityInstanceQueryVo(3, 200, null, 0, 50)));
  }

  private static ActivityInstancePageProcessor processor() {
    return new ActivityInstancePageProcessor();
  }

  private static void stubScan(
      final MutableActivityInstanceRepository instanceRepository, final List<ActivityInstanceRecord> records) {
    doAnswer(
            invocation -> {
              @SuppressWarnings("unchecked")
              final var callback =
                  (java.util.function.BiFunction<Long, ActivityInstanceRecord, Boolean>)
                      invocation.getArgument(3);
              final var after = invocation.<Long>getArgument(2);
              for (final var record : records) {
                if (record.getActivityInstanceId() <= after) {
                  continue;
                }
                if (!callback.apply(record.getActivityInstanceId(), record)) {
                  break;
                }
              }
              return null;
            })
        .when(instanceRepository)
        .whileActivityInstance(anyLong(), anyString(), anyLong(), any());
  }

  private static ActivityInstanceRecord row(
      final long id, final ActivityInstanceState state) {
    return record(id, state);
  }

  private static ActivityInstanceRecord record(final long id, final ActivityInstanceState state) {
    return new ActivityInstanceRecord()
        .setActivityInstanceId(id)
        .setProcessInstanceId(id * 10)
        .setRootProcessInstanceId(id * 10)
        .setProcessDefinitionId(200)
        .setProcessDefinitionKey("proc-200")
        .setActivityDefinitionKey("watch")
        .setActivityDefinitionName("Watch")
        .setState(state)
        .setStartTime(1000)
        .setTaskId(-1)
        .setAssignee("")
        .setIncidentId(-1);
  }

}
