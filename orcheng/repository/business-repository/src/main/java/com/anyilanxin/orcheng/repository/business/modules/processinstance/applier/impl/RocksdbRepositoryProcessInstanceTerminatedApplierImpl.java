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
package com.anyilanxin.orcheng.repository.business.modules.processinstance.applier.impl;

import com.anyilanxin.orcheng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.processinstance.ProcessInstanceLifeCycle;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.modules.historyarchive.MutableHistoryArchiveRepository;
import com.anyilanxin.orcheng.repository.business.modules.processinstance.MutableProcessInstanceRepository;
import com.anyilanxin.orcheng.repository.business.modules.processinstance.applier.RepositoryProcessInstanceApplier;

/**
 * 流程实例已终止事件应用器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class RocksdbRepositoryProcessInstanceTerminatedApplierImpl
    implements RepositoryProcessInstanceApplier<ProcessInstanceRecord> {
  private final MutableProcessInstanceRepository processInstance;
  private final MutableHistoryArchiveRepository historyArchive;

  public RocksdbRepositoryProcessInstanceTerminatedApplierImpl(
      final BusinessRepository repository) {
    processInstance = repository.processInstanceRepository();
    historyArchive = repository.historyArchiveRepository();
  }

  @Override
  public void applyState(final long key, final ProcessInstanceRecord recordValue) {
    // 终态归档先于活跃行删除：同一事件内两个仓储写，回放保持一致
    historyArchive.saveProcessInstance(key, recordValue);
    processInstance.delete(key);
  }

  @Override
  public ProcessInstanceLifeCycle valueState() {
    return ProcessInstanceLifeCycle.TERMINATED;
  }
}
