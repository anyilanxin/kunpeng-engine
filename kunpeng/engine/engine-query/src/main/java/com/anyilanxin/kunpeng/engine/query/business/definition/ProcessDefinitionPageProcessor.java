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
package com.anyilanxin.kunpeng.engine.query.business.definition;

import com.anyilanxin.kunpeng.engine.query.QueryLimits;
import com.anyilanxin.kunpeng.engine.query.QueryProcessor;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.deployment.ProcessDefinitionRecord;
import com.anyilanxin.kunpeng.protocol.common.Protocol;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 流程定义分页查询处理器：固定路由部署分区（写侧权威），定义 id 升序 cursor 续扫（whileRecord 起点为严格后继，续扫无重漏）， 收集满页后再命中一条即停（nextCursor
 * 有据可依，每页成本 O(limit)+跳过的不匹配行）；响应不含 BPMN XML 大字段。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ProcessDefinitionPageProcessor
    implements QueryProcessor<ProcessDefinitionQueryVo> {

  @Override
  public String type() {
    return QueryTypes.PROCESS_DEFINITION_PAGE;
  }

  @Override
  public Class<ProcessDefinitionQueryVo> requestType() {
    return ProcessDefinitionQueryVo.class;
  }

  @Override
  public Object process(final BusinessRepository repository, final ProcessDefinitionQueryVo query) {
    if (query.partitionId() != Protocol.DEPLOYMENT_PARTITION) {
      throw new IllegalArgumentException(
          "流程定义查询分区必须为部署分区 " + Protocol.DEPLOYMENT_PARTITION + ": " + query.partitionId());
    }
    final int limit = QueryLimits.normalize(query.limit());
    final List<ProcessDefinitionPageVo.Row> rows = new ArrayList<>(limit);
    final long[] lastId = {0};
    final boolean[] more = {false};
    repository
        .bpmnResourceRepository()
        .whileRecord(
            query.afterDefinitionId(),
            (id, record) -> {
              if (matches(query, record)) {
                if (rows.size() == limit) {
                  more[0] = true;
                  return false;
                }
                rows.add(toRow(id, record));
                lastId[0] = id;
              }
              return true;
            });
    return new ProcessDefinitionPageVo(rows, more[0] ? lastId[0] : null);
  }

  private static boolean matches(
      final ProcessDefinitionQueryVo query, final ProcessDefinitionRecord record) {
    return matchesFilter(query.tenantId(), record.getTenantId())
        && matchesFilter(query.definitionKey(), record.getProcessDefinitionKey());
  }

  private static ProcessDefinitionPageVo.Row toRow(
      final long id, final ProcessDefinitionRecord record) {
    return new ProcessDefinitionPageVo.Row(
        id,
        record.getProcessDefinitionKey(),
        record.getProcessDefinitionName(),
        record.getProcessDefinitionVersion(),
        record.getVersionTag(),
        record.getTenantId(),
        record.getDeploymentId(),
        record.getHistoryTimeToLive());
  }

  private static boolean matchesFilter(final String filter, final String actual) {
    return filter == null || filter.isBlank() || Objects.equals(filter.trim(), actual);
  }
}
