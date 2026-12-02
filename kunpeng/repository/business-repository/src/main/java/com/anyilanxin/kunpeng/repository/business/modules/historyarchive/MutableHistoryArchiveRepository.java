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

import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.variable.VariableRecord;

/**
 * 历史归档域可写仓储接口：各实体终态事件应用时的归档写入口与到期清理入口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface MutableHistoryArchiveRepository extends ImmutableHistoryArchiveRepository {

  /**
   * 归档流程实例终态记录：写摘要行（列表分页与详情头数据源；实例头不另写明细行——明细列族只存子实体）。
   *
   * @param processInstanceId 流程实例 id
   * @param record 终态事件携带的实例记录
   */
  void saveProcessInstance(final long processInstanceId, final ProcessInstanceRecord record);

  /**
   * 归档活动实例终态记录（明细行）。
   *
   * @param processInstanceId 归档所属流程实例 id
   * @param record 终态事件携带的活动实例记录
   */
  void saveActivityInstance(final long processInstanceId, final ActivityInstanceRecord record);

  /**
   * 归档用户任务终态记录（明细行）。
   *
   * @param processInstanceId 归档所属流程实例 id
   * @param record 终态事件携带的用户任务记录
   */
  void saveUserTask(final long processInstanceId, final UserTaskRecord record);

  /**
   * 归档变量快照（明细行，来自完结链变量历史事件的全量值）。
   *
   * @param processInstanceId 归档所属流程实例 id
   * @param record 变量历史事件携带的变量记录
   */
  void saveVariable(final long processInstanceId, final VariableRecord record);

  /**
   * 删除某实例的全部归档行（摘要行 + 全部明细行）。到期清理触发时与既有清理记录删除同事件执行， 幂等：归档行不存在时空转无害。
   *
   * @param processInstanceId 流程实例 id
   */
  void deleteByInstance(final long processInstanceId);
}
