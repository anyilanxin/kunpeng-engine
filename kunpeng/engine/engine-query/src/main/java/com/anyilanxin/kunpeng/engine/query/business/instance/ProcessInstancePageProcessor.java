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
package com.anyilanxin.kunpeng.engine.query.business.instance;

import com.anyilanxin.kunpeng.engine.query.QueryLimits;
import com.anyilanxin.kunpeng.engine.query.QueryProcessor;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.processinstance.ProcessInstanceState;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 流程实例分页查询处理器（显式分区）：completed=true 读历史归档 INDEX（最新完结在前）、false 读活跃实例列族（最新创建在前）， 实例 id 均降序 cursor
 * 续扫满页即停；值级过滤（状态/定义键/租户）在遍历内做。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ProcessInstancePageProcessor implements QueryProcessor<ProcessInstanceQueryVo> {

  @Override
  public String type() {
    return QueryTypes.PROCESS_INSTANCE_PAGE;
  }

  @Override
  public Class<ProcessInstanceQueryVo> requestType() {
    return ProcessInstanceQueryVo.class;
  }

  @Override
  public Object process(final BusinessRepository repository, final ProcessInstanceQueryVo query) {
    final int limit = QueryLimits.normalize(query.limit());
    final ProcessInstanceState state = parseStateFilter(query.state());
    final List<ProcessInstancePageVo.Row> rows = new ArrayList<>(limit);
    final long[] lastId = {0};
    final boolean[] more = {false};
    if (query.completed()) {
      repository
          .historyArchiveRepository()
          .whileInstanceReverse(
              query.afterInstanceId(),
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
    } else {
      repository
          .processInstanceRepository()
          .whileRecordReverse(
              query.afterInstanceId(),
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
    }
    return new ProcessInstancePageVo(rows, more[0] ? lastId[0] : null);
  }

  private static ProcessInstanceState parseStateFilter(final String state) {
    return state == null || state.isBlank() ? null : ProcessInstanceState.valueOf(state.trim());
  }

  private static boolean matches(
      final ProcessInstanceQueryVo query,
      final ProcessInstanceState state,
      final ProcessInstanceRecord record) {
    return (state == null || record.getState() == state)
        && matchesFilter(query.definitionKey(), record.getProcessDefinitionKey())
        && matchesFilter(query.tenantId(), record.getTenantId());
  }

  private static ProcessInstancePageVo.Row toRow(
      final long id, final ProcessInstanceRecord record) {
    return new ProcessInstancePageVo.Row(
        id,
        record.getProcessDefinitionKey(),
        record.getProcessDefinitionName(),
        record.getState().name(),
        record.getStartTime(),
        record.getEndTime(),
        record.getBusinessKey(),
        record.getStartUserId(),
        record.getTenantId());
  }

  private static boolean matchesFilter(final String filter, final String actual) {
    return filter == null || filter.isBlank() || Objects.equals(filter.trim(), actual);
  }
}
