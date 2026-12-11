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

import com.anyilanxin.kunpeng.engine.query.QueryLimits;
import com.anyilanxin.kunpeng.engine.query.QueryProcessor;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.record.command.activityinstance.ActivityInstanceState;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.ArrayList;
import java.util.List;

/**
 * 活动实例分页查询处理器：按流程定义 + 活动定义 key 在本分区活跃定义索引列族上滚动扫描（起点为严格后继， 续扫无重漏），只收集非终态行（COMPLETED / TERMINATED
 * 跳过——跳过行不推进 cursor，下页重扫成本可忽略）；收集满页后再命中一条即停（nextCursor 有据可依）。 实例按 key 分区分布，本处理器只负责单分区页；
 * 全分区聚合由消费方拓扑轮询（分区外层循环 cursor）完成。
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
public final class ActivityInstancePageProcessor
    implements QueryProcessor<ActivityInstanceQueryVo> {

  @Override
  public String type() {
    return QueryTypes.ACTIVITY_INSTANCE_PAGE;
  }

  @Override
  public Class<ActivityInstanceQueryVo> requestType() {
    return ActivityInstanceQueryVo.class;
  }

  @Override
  public Object process(final BusinessRepository repository, final ActivityInstanceQueryVo query) {
    if (query.activityDefinitionKey() == null || query.activityDefinitionKey().isBlank()) {
      throw new IllegalArgumentException("活动定义 key（activityDefinitionKey）必填");
    }
    final int limit = QueryLimits.normalize(query.limit());
    final List<ActivityInstancePageVo.Row> rows = new ArrayList<>(limit);
    final long[] lastId = {0};
    final boolean[] more = {false};
    repository
        .instanceRepository()
        .whileActivityInstance(
            query.processDefinitionId(),
            query.activityDefinitionKey(),
            query.afterActivityInstanceId(),
            (id, record) -> {
              if (isTerminal(record.getState())) {
                return true;
              }
              if (rows.size() == limit) {
                more[0] = true;
                return false;
              }
              rows.add(toRow(id, record));
              lastId[0] = id;
              return true;
            });
    return new ActivityInstancePageVo(rows, more[0] ? lastId[0] : null);
  }

  private static boolean isTerminal(final ActivityInstanceState state) {
    return state == ActivityInstanceState.COMPLETED || state == ActivityInstanceState.TERMINATED;
  }

  private static ActivityInstancePageVo.Row toRow(
      final long id, final ActivityInstanceRecord record) {
    return new ActivityInstancePageVo.Row(
        id,
        record.getProcessInstanceId(),
        record.getRootProcessInstanceId(),
        record.getProcessDefinitionKey(),
        record.getActivityDefinitionKey(),
        record.getActivityDefinitionName(),
        record.getActivityDefinitionType() == null
            ? null
            : record.getActivityDefinitionType().name(),
        record.getState() == null ? null : record.getState().name(),
        record.getTaskId(),
        record.getAssignee(),
        record.getStartTime(),
        record.getIncidentId());
  }
}
