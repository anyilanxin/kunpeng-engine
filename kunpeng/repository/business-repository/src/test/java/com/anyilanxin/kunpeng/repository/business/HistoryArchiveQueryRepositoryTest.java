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
package com.anyilanxin.kunpeng.repository.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anyilanxin.kunpeng.bpm.common.BpmnElementType;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.RocksdbConfiguration;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.deployment.ProcessDefinitionRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.variable.VariableRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.activityinstance.ActivityInstanceState;
import com.anyilanxin.kunpeng.protocol.business.record.command.processinstance.ProcessInstanceState;
import com.anyilanxin.kunpeng.protocol.business.record.command.usertask.UserTaskState;
import com.anyilanxin.kunpeng.repository.business.modules.historyarchive.ImmutableHistoryArchiveRepository;
import com.anyilanxin.kunpeng.repository.business.modules.historyarchive.MutableHistoryArchiveRepository;
import com.anyilanxin.kunpeng.rocksdb.DefaultRocksdbFactory;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 历史归档与分区查询游标语义测试：终态数据归档透传往返全保真、TTL 双动作删除幂等、归档 INDEX/流程定义/活跃实例三个遍历面的
 * cursor 续扫无重漏（升序严格大于游标、降序严格小于游标）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class HistoryArchiveQueryRepositoryTest {
  @TempDir Path tempDir;

  private KvStore<BusinessRepositoryColumnFamilies> db;

  @Test
  void shouldArchiveTerminalDataAndReadBack() throws Exception {
    final MutableBusinessRepository repository = repository();
    final MutableHistoryArchiveRepository archive = repository.historyArchiveRepository();
    archive.saveProcessInstance(5, terminalInstance(5));
    archive.saveActivityInstance(5, terminalActivity(501, 500));
    archive.saveActivityInstance(5, terminalActivity(502, 500));
    archive.saveUserTask(5, terminalTask(61, 501));
    archive.saveVariable(5, variableSnapshot(501));
    closeDb();

    final MutableBusinessRepository read = repository();
    final var readArchive = read.historyArchiveRepository();
    final var summary = readArchive.getProcessInstance(5);
    assertEquals(ProcessInstanceState.COMPLETED, summary.getState(), "归档摘要终态往返");
    assertEquals("order-process", summary.getProcessDefinitionKey(), "定义键往返");
    assertEquals("订单流程", summary.getProcessDefinitionName(), "定义名往返");
    assertEquals(1000, summary.getStartTime(), "开始时间往返");
    assertEquals(2000, summary.getEndTime(), "结束时间往返");
    assertEquals("bk-1", summary.getBusinessKey(), "业务键往返");
    assertEquals("user-1", summary.getStartUserId(), "发起人往返");
    assertEquals(10, summary.getProcessDefinitionId(), "定义 id 往返");

    final List<Long> activityIds = new ArrayList<>();
    readArchive.forEachActivityInstance(
        5,
        (id, record) -> {
          activityIds.add(id);
          assertEquals(ActivityInstanceState.COMPLETED, record.getState(), "活动终态往返");
          assertTrue(record.getActivityDefinitionKey().startsWith("task-"), "活动定义键往返");
          assertEquals(500, record.getParentActivityInstanceId(), "父引用往返");
        });
    assertEquals(List.of(501L, 502L), activityIds, "实例前缀扫描命中全部活动明细");

    final List<Long> taskIds = new ArrayList<>();
    readArchive.forEachUserTask(
        5,
        (id, record) -> {
          taskIds.add(id);
          assertEquals(UserTaskState.COMPLETED, record.getState(), "任务终态往返");
          assertEquals("assignee-1", record.getAssignee(), "办理人往返");
        });
    assertEquals(List.of(61L), taskIds, "任务明细命中");

    final List<Long> scopeIds = new ArrayList<>();
    readArchive.forEachVariable(
        5,
        (scopeId, record) -> {
          scopeIds.add(scopeId);
          final Map<String, Object> variables = record.getVariables();
          // 文档数值读侧回读 Long（DocumentCodec 契约），断言按数值比较
          assertEquals(1, ((Number) variables.get("amount")).longValue(), "变量数值往返");
          assertEquals("x", variables.get("flag"), "变量字符串往返");
        });
    assertEquals(List.of(501L), scopeIds, "变量作用域明细命中");
    closeDb();
  }

  @Test
  void shouldDeleteArchiveRowsOnCleanupTrigger() throws Exception {
    final MutableBusinessRepository repository = repository();
    final MutableHistoryArchiveRepository archive = repository.historyArchiveRepository();
    archive.saveProcessInstance(5, terminalInstance(5));
    archive.saveActivityInstance(5, terminalActivity(501, 500));
    archive.saveUserTask(5, terminalTask(61, 501));
    archive.saveVariable(5, variableSnapshot(501));
    archive.saveProcessInstance(6, terminalInstance(6));
    closeDb();

    final MutableBusinessRepository read = repository();
    final var readArchive = read.historyArchiveRepository();
    // TTL 双动作的引擎侧删除：摘要 + 全部明细定点删除
    readArchive.deleteByInstance(5);
    assertNull(readArchive.getProcessInstance(5), "摘要行已删");
    final List<Long> remains = new ArrayList<>();
    readArchive.forEachActivityInstance(5, (id, _) -> remains.add(id));
    readArchive.forEachUserTask(5, (id, _) -> remains.add(id));
    readArchive.forEachVariable(5, (scopeId, _) -> remains.add(scopeId));
    assertTrue(remains.isEmpty(), "明细行已删");
    assertEquals(
        ProcessInstanceState.COMPLETED,
        readArchive.getProcessInstance(6).getState(),
        "他实例归档不受影响");
    // 幂等：归档行不存在时空转无害
    readArchive.deleteByInstance(5);
    closeDb();
  }

  @Test
  void archiveListCursorPaginationShouldHaveNoDupOrMiss() throws Exception {
    final MutableBusinessRepository repository = repository();
    final MutableHistoryArchiveRepository archive = repository.historyArchiveRepository();
    for (long id = 1; id <= 5; id++) {
      archive.saveProcessInstance(id, terminalInstance(id));
    }
    closeDb();

    final MutableBusinessRepository read = repository();
    final var readArchive = read.historyArchiveRepository();
    assertEquals(
        List.of(5L, 4L, 3L, 2L, 1L), collectArchivePage(readArchive, 0, 5), "首页全量降序");
    assertEquals(List.of(5L, 4L), collectArchivePage(readArchive, 0, 2), "首页限两行");
    assertEquals(List.of(3L, 2L), collectArchivePage(readArchive, 4, 2), "游标续扫不重不漏");
    assertEquals(List.of(1L), collectArchivePage(readArchive, 2, 2), "尾页单行");
    assertEquals(List.of(), collectArchivePage(readArchive, 1, 2), "末游标空页");
    closeDb();
  }

  @Test
  void definitionListCursorShouldStartStrictlyAfter() throws Exception {
    final MutableBusinessRepository repository = repository();
    for (final long id : new long[] {10, 20, 30}) {
      repository.bpmnResourceRepository().save(id, definition(id));
    }
    closeDb();

    final MutableBusinessRepository read = repository();
    assertEquals(
        List.of(10L, 20L, 30L), collectDefinitionPage(read, 0), "首页全量升序");
    assertEquals(List.of(20L, 30L), collectDefinitionPage(read, 10), "游标严格大于起点（无重复）");
    assertEquals(List.of(30L), collectDefinitionPage(read, 20), "续扫直达尾行");
    assertEquals(List.of(), collectDefinitionPage(read, 30), "尾游标空页");
    closeDb();
  }

  @Test
  void activeInstanceListCursorShouldBeStrictlyBelow() throws Exception {
    final MutableBusinessRepository repository = repository();
    for (final long id : new long[] {3, 1, 2}) {
      repository.processInstanceRepository().save(id, terminalInstance(id));
    }
    closeDb();

    final MutableBusinessRepository read = repository();
    assertEquals(
        List.of(3L, 2L, 1L), collectInstancePage(read, 0), "活跃实例首页降序");
    assertEquals(List.of(1L), collectInstancePage(read, 2), "游标严格小于起点（无重复）");
    assertEquals(List.of(), collectInstancePage(read, 1), "末游标空页");
    closeDb();
  }

  /** 归档分页读取（模拟查询服务收集语义：满页后再命中一条即停） */
  private static List<Long> collectArchivePage(
      final ImmutableHistoryArchiveRepository archive,
      final long afterInstanceId,
      final int limit) {
    final List<Long> rows = new ArrayList<>(limit);
    archive.whileInstanceReverse(
        afterInstanceId,
        (id, _) -> {
          if (rows.size() == limit) {
            return false;
          }
          rows.add(id);
          return true;
        });
    return rows;
  }

  private static List<Long> collectDefinitionPage(
      final MutableBusinessRepository repository, final long afterDefinitionId) {
    final List<Long> rows = new ArrayList<>();
    repository
        .bpmnResourceRepository()
        .whileRecord(
            afterDefinitionId,
            (id, _) -> {
              rows.add(id);
              return true;
            });
    return rows;
  }

  private static List<Long> collectInstancePage(
      final MutableBusinessRepository repository, final long afterInstanceId) {
    final List<Long> rows = new ArrayList<>();
    repository
        .processInstanceRepository()
        .whileRecordReverse(
            afterInstanceId,
            (id, _) -> {
              rows.add(id);
              return true;
            });
    return rows;
  }

  private static ProcessInstanceRecord terminalInstance(final long id) {
    final ProcessInstanceRecord record = new ProcessInstanceRecord();
    record.setProcessInstanceId(id);
    record.setRootProcessInstanceId(id);
    record.setProcessDefinitionId(10);
    record.setProcessDefinitionKey("order-process");
    record.setProcessDefinitionName("订单流程");
    record.setState(ProcessInstanceState.COMPLETED);
    record.setStartTime(1000);
    record.setEndTime(2000);
    record.setDuration(1000);
    record.setBusinessKey("bk-1");
    record.setStartUserId("user-1");
    record.setTenantId("tenant-a");
    return record;
  }

  private static ActivityInstanceRecord terminalActivity(
      final long activityInstanceId, final long parentActivityInstanceId) {
    final ActivityInstanceRecord record = new ActivityInstanceRecord();
    record.setActivityInstanceId(activityInstanceId);
    record.setParentActivityInstanceId(parentActivityInstanceId);
    record.setProcessInstanceId(5);
    record.setRootProcessInstanceId(5);
    record.setProcessDefinitionId(10);
    record.setProcessDefinitionKey("order-process");
    record.setActivityDefinitionKey("task-" + activityInstanceId);
    record.setActivityDefinitionName("任务" + activityInstanceId);
    record.setActivityDefinitionType(BpmnElementType.USER_TASK);
    record.setState(ActivityInstanceState.COMPLETED);
    record.setStartTime(1100);
    record.setEndTime(1900);
    record.setTenantId("tenant-a");
    return record;
  }

  private static UserTaskRecord terminalTask(final long taskId, final long activityInstanceId) {
    final UserTaskRecord record = new UserTaskRecord();
    record.setTaskId(taskId);
    record.setActivityInstanceId(activityInstanceId);
    record.setProcessInstanceId(5);
    record.setProcessDefinitionId(10);
    record.setProcessDefinitionKey("order-process");
    record.setTaskDefinitionKey("task-" + activityInstanceId);
    record.setTaskDefinitionName("任务" + activityInstanceId);
    record.setAssignee("assignee-1");
    record.setState(UserTaskState.COMPLETED);
    record.setStartTime(1100);
    record.setEndTime(1900);
    record.setTenantId("tenant-a");
    return record;
  }

  private static VariableRecord variableSnapshot(final long scopeId) {
    final VariableRecord record = new VariableRecord();
    record.setScopId(scopeId);
    record.setProcessInstanceId(5);
    record.setProcessDefinitionId(10);
    record.setVariables(Map.of("amount", 1, "flag", "x"));
    record.setTenantId("tenant-a");
    return record;
  }

  private static ProcessDefinitionRecord definition(final long id) {
    final ProcessDefinitionRecord record = new ProcessDefinitionRecord();
    record.setProcessDefinitionId(id);
    record.setProcessDefinitionKey("order-process");
    record.setProcessDefinitionName("订单流程");
    record.setProcessDefinitionVersion((int) id / 10);
    record.setHistoryTimeToLive(30);
    record.setDeploymentId(100);
    record.setTenantId("tenant-a");
    // save 会解析资源并填充运行时缓存，必须有合法 XML 且流程 id 与定义键一致
    record.setResource(MINIMAL_BPMN_XML.getBytes(StandardCharsets.UTF_8));
    return record;
  }

  private static final String MINIMAL_BPMN_XML =
      "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
          + "<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\""
          + " targetNamespace=\"http://kunpeng.io/test\">"
          + "<process id=\"order-process\" isExecutable=\"true\"/>"
          + "</definitions>";

  private MutableBusinessRepository repository() {
    db =
        new DefaultRocksdbFactory<BusinessRepositoryColumnFamilies>()
            .createDb(
                tempDir.resolve("live").toString(),
                new SimpleMeterRegistry(),
                0,
                new RocksdbConfiguration(),
                BusinessRepositoryColumnFamilies.DEFAULT);
    return new RocksdbBusinessRepository(null, db, null, new SimpleMeterRegistry());
  }

  private void closeDb() throws Exception {
    db.close();
  }
}
