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
package com.anyilanxin.kunpeng.engine.query.business.usertask;

import com.anyilanxin.kunpeng.engine.query.QueryLimits;
import com.anyilanxin.kunpeng.engine.query.QueryProcessor;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.usertask.UserTaskState;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 用户任务分页查询处理器（显式分区）：只查活跃用户任务列族（任务终态即删活跃行，历史任务经实例详情归档可查）， 任务 id 降序 cursor
 * 续扫满页即停；值级过滤（状态/办理人/定义键/租户）在遍历内做。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class UserTaskPageProcessor implements QueryProcessor<UserTaskQueryVo> {

  @Override
  public String type() {
    return QueryTypes.USER_TASK_PAGE;
  }

  @Override
  public Class<UserTaskQueryVo> requestType() {
    return UserTaskQueryVo.class;
  }

  @Override
  public Object process(final BusinessRepository repository, final UserTaskQueryVo query) {
    final int limit = QueryLimits.normalize(query.limit());
    final UserTaskState state = parseStateFilter(query.state());
    final List<UserTaskPageVo.Row> rows = new ArrayList<>(limit);
    final long[] lastId = {0};
    final boolean[] more = {false};
    repository
        .userTaskRepository()
        .whileRecordReverse(
            query.afterTaskId(),
            (id, record) -> {
              if (matches(query, state, record)) {
                if (rows.size() == limit) {
                  more[0] = true;
                  return false;
                }
                rows.add(toRow(id, record));
                lastId[0] = id;
              }
              return true;
            });
    return new UserTaskPageVo(rows, more[0] ? lastId[0] : null);
  }

  private static UserTaskState parseStateFilter(final String state) {
    return state == null || state.isBlank() ? null : UserTaskState.valueOf(state.trim());
  }

  private static boolean matches(
      final UserTaskQueryVo query, final UserTaskState state, final UserTaskRecord record) {
    return (state == null || record.getState() == state)
        && matchesFilter(query.assignee(), record.getAssignee())
        && matchesFilter(query.definitionKey(), record.getProcessDefinitionKey())
        && matchesFilter(query.tenantId(), record.getTenantId());
  }

  private static UserTaskPageVo.Row toRow(final long id, final UserTaskRecord record) {
    return new UserTaskPageVo.Row(
        id,
        record.getProcessInstanceId(),
        record.getProcessDefinitionKey(),
        record.getTaskDefinitionKey(),
        record.getTaskDefinitionName(),
        record.getAssignee(),
        record.getOwner(),
        record.getState().name(),
        record.getPriority(),
        record.getDueDate(),
        record.getFollowUpDate(),
        record.getStartTime(),
        record.getEndTime(),
        record.getTenantId());
  }

  private static boolean matchesFilter(final String filter, final String actual) {
    return filter == null || filter.isBlank() || Objects.equals(filter.trim(), actual);
  }
}
