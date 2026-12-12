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
package com.anyilanxin.orcheng.repository.business.modules.usertask.applier.impl;

import com.anyilanxin.orcheng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.usertask.UserTaskLifeCycle;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.modules.historyarchive.MutableHistoryArchiveRepository;
import com.anyilanxin.orcheng.repository.business.modules.usertask.MutableUserTaskRepository;
import com.anyilanxin.orcheng.repository.business.modules.usertask.applier.RepositoryUserTaskApplier;

/**
 * 用户任务已终止事件应用器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class RocksdbRepositoryUserTaskTerminatedApplierImpl
    implements RepositoryUserTaskApplier<UserTaskRecord> {
  private final MutableUserTaskRepository userTask;
  private final MutableHistoryArchiveRepository historyArchive;

  public RocksdbRepositoryUserTaskTerminatedApplierImpl(final BusinessRepository repository) {
    userTask = repository.userTaskRepository();
    historyArchive = repository.historyArchiveRepository();
  }

  @Override
  public UserTaskLifeCycle valueState() {
    return UserTaskLifeCycle.TERMINATED;
  }

  @Override
  public void applyState(final long key, final UserTaskRecord recordValue) {
    // 终态归档先于活跃行删除：同一事件内两个仓储写，回放保持一致
    historyArchive.saveUserTask(recordValue.getProcessInstanceId(), recordValue);
    userTask.delete(key);
  }
}
