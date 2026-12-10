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

import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.activityinstance.ActivityInstanceState;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.rocksdb.DefaultRocksdbFactory;
import com.anyilanxin.kunpeng.configuration.broker.rocksdb.RocksdbConfiguration;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 活动定义索引列族的行为验证：按定义+元素全局检索、cursor 续扫无重漏、save/delete 维护。 */
class ActivityInstanceIndexTest {
  @TempDir Path tempDir;

  private KvStore<BusinessRepositoryColumnFamilies> db;

  @Test
  void shouldScanByDefinitionAndActivityKeyInAscendingOrder() throws Exception {
    final var repository = repository();
    save(repository, 10, 1, "task-a", 1001);
    save(repository, 10, 1, "task-a", 1003);
    save(repository, 10, 1, "task-b", 1002);
    save(repository, 11, 2, "task-a", 1004);
    save(repository, 20, 1, "task-a", 1005);

    assertEquals(List.of(1001L, 1003L), scan(repository, 10, "task-a", 0));
    assertEquals(List.of(1002L), scan(repository, 10, "task-b", 0));
    assertEquals(List.of(1004L), scan(repository, 11, "task-a", 0));
    assertEquals(List.of(1005L), scan(repository, 20, "task-a", 0));
    closeDb();
  }

  @Test
  void shouldResumeAfterCursorWithoutOverlap() throws Exception {
    final var repository = repository();
    save(repository, 1, 1, "task-a", 101);
    save(repository, 1, 1, "task-a", 102);
    save(repository, 1, 1, "task-a", 103);

    assertEquals(List.of(101L, 102L, 103L), scan(repository, 1, "task-a", 0));
    // 游标 101 严格后继：不含 101，无重漏
    assertEquals(List.of(102L, 103L), scan(repository, 1, "task-a", 101));
    assertEquals(List.of(103L), scan(repository, 1, "task-a", 102));
    assertEquals(List.of(), scan(repository, 1, "task-a", 103));
    closeDb();
  }

  @Test
  void shouldRemoveIndexRowOnDelete() throws Exception {
    final var repository = repository();
    save(repository, 1, 1, "task-a", 201);
    save(repository, 1, 1, "task-a", 202);
    assertEquals(List.of(201L, 202L), scan(repository, 1, "task-a", 0));

    repository.instanceRepository().delete(0, -1, 201);
    assertEquals(List.of(202L), scan(repository, 1, "task-a", 0));
    closeDb();
  }

  @Test
  void shouldKeepIndexRowOnStateUpdate() throws Exception {
    final var repository = repository();
    save(repository, 1, 1, "task-a", 301);
    assertEquals(List.of(301L), scan(repository, 1, "task-a", 0));

    // update 只改状态不动索引：索引行保持，实体状态可读
    repository
        .instanceRepository()
        .update(
            301,
            new ActivityInstanceRecord()
                .setActivityInstanceId(301)
                .setProcessInstanceId(900)
                .setRootProcessInstanceId(900)
                .setProcessDefinitionId(1)
                .setProcessDefinitionKey("proc-1")
                .setActivityDefinitionKey("task-a")
                .setState(ActivityInstanceState.COMPLETED));
    final var ids = scan(repository, 1, "task-a", 0);
    assertEquals(List.of(301L), ids);
    assertEquals(
        ActivityInstanceState.COMPLETED,
        repository.instanceRepository().getRecord(301).getState());
    closeDb();
  }

  private List<Long> scan(
      final RocksdbBusinessRepository repository,
      final long definitionId,
      final String activityKey,
      final long after) {
    final List<Long> ids = new ArrayList<>();
    repository
        .instanceRepository()
        .whileActivityInstance(
            definitionId,
            activityKey,
            after,
            (id, record) -> {
              ids.add(id);
              return true;
            });
    return ids;
  }

  private void save(
      final RocksdbBusinessRepository repository,
      final long definitionId,
      final int unused,
      final String activityKey,
      final long activityInstanceId) {
    repository
        .instanceRepository()
        .save(
            activityInstanceId,
            new ActivityInstanceRecord()
                .setActivityInstanceId(activityInstanceId)
                .setProcessInstanceId(activityInstanceId * 10)
                .setRootProcessInstanceId(activityInstanceId * 10)
                .setProcessDefinitionId(definitionId)
                .setProcessDefinitionKey("proc-" + definitionId)
                .setActivityDefinitionKey(activityKey)
                .setState(ActivityInstanceState.ACTIVE));
  }

  private RocksdbBusinessRepository repository() {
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
