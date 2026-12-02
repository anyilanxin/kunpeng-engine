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
package com.anyilanxin.kunpeng.repository.business.modules.activityinstance.applier.impl;

import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.activityinstance.ActivityInstanceLifeCycle;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import com.anyilanxin.kunpeng.repository.business.modules.activityinstance.MutableActivityInstanceRepository;
import com.anyilanxin.kunpeng.repository.business.modules.activityinstance.applier.RepositoryActivityInstanceApplier;
import com.anyilanxin.kunpeng.repository.business.modules.historyarchive.MutableHistoryArchiveRepository;

/**
 * 活动实例已终止事件应用器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class RocksdbRepositoryActivityInstanceTerminatedApplierImpl
    implements RepositoryActivityInstanceApplier<ActivityInstanceRecord> {
  private final MutableActivityInstanceRepository activityInstance;
  private final MutableHistoryArchiveRepository historyArchive;

  public RocksdbRepositoryActivityInstanceTerminatedApplierImpl(
      final BusinessRepository repository) {
    activityInstance = repository.instanceRepository();
    historyArchive = repository.historyArchiveRepository();
  }

  @Override
  public void applyState(final long key, final ActivityInstanceRecord recordValue) {
    // 终态归档先于活跃行删除：同一事件内两个仓储写，回放保持一致
    historyArchive.saveActivityInstance(recordValue.getProcessInstanceId(), recordValue);
    activityInstance.delete(
        recordValue.getProcessInstanceId(), recordValue.getParentActivityInstanceId(), key);
  }

  @Override
  public ActivityInstanceLifeCycle valueState() {
    return ActivityInstanceLifeCycle.TERMINATED;
  }
}
