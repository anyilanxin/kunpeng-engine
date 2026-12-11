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
package com.anyilanxin.orcheng.engine.query.business.definition;

import com.anyilanxin.orcheng.engine.query.QueryProcessor;
import com.anyilanxin.orcheng.engine.query.QueryTypes;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.deployment.ProcessDefinitionRecord;
import com.anyilanxin.orcheng.protocol.common.Protocol;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import java.nio.charset.StandardCharsets;

/**
 * 流程定义详情查询处理器（固定路由部署分区）：单查定义行并补全 BPMN XML 全文（资源行经部署链落库，get 时拼装）， 供控制台流程图渲染。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ProcessDefinitionDetailProcessor
    implements QueryProcessor<ProcessDefinitionDetailQueryVo> {

  @Override
  public String type() {
    return QueryTypes.PROCESS_DEFINITION_DETAIL;
  }

  @Override
  public Class<ProcessDefinitionDetailQueryVo> requestType() {
    return ProcessDefinitionDetailQueryVo.class;
  }

  @Override
  public Object process(
      final BusinessRepository repository, final ProcessDefinitionDetailQueryVo query) {
    if (query.partitionId() != Protocol.DEPLOYMENT_PARTITION) {
      throw new IllegalArgumentException(
          "流程定义查询分区必须为部署分区 " + Protocol.DEPLOYMENT_PARTITION + ": " + query.partitionId());
    }
    final ProcessDefinitionRecord record =
        repository.bpmnResourceRepository().get(query.processDefinitionId());
    if (record == null) {
      throw new IllegalStateException("流程定义不存在: " + query.processDefinitionId());
    }
    return new ProcessDefinitionDetailVo(
        query.processDefinitionId(),
        record.getProcessDefinitionKey(),
        record.getProcessDefinitionName(),
        record.getProcessDefinitionVersion(),
        record.getVersionTag(),
        record.getTenantId(),
        record.getDeploymentId(),
        record.getHistoryTimeToLive(),
        new String(record.getResource(), StandardCharsets.UTF_8));
  }
}
