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

import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnActivity;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnFlowElement;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnProcess;
import com.anyilanxin.orcheng.engine.query.QueryLimits;
import com.anyilanxin.orcheng.engine.query.QueryProcessor;
import com.anyilanxin.orcheng.engine.query.QueryTypes;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.modules.deployment.bpmnresource.record.ProcessDefinitionRuntime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 流程元素分页查询处理器：任意分区可执行（元素静态信息随定义分发全分区可得，消费方随机路由分摊读负载； 分页一致性由消费方 cursor
 * 钉住执行分区保证）。从定义运行时解析树收集元素（含子流程内嵌套元素、边界事件、事件子流程），元素 id 字典序 cursor 续扫（内存列表 过滤，无 RocksDB
 * 扫描——元素集合定义级有限）。
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
public final class ProcessElementPageProcessor implements QueryProcessor<ProcessElementQueryVo> {

  @Override
  public String type() {
    return QueryTypes.PROCESS_ELEMENT_PAGE;
  }

  @Override
  public Class<ProcessElementQueryVo> requestType() {
    return ProcessElementQueryVo.class;
  }

  @Override
  public Object process(final BusinessRepository repository, final ProcessElementQueryVo query) {
    final ProcessDefinitionRuntime runtime =
        repository.bpmnResourceRepository().getRuntime(query.processDefinitionId());
    if (runtime == null) {
      throw new IllegalArgumentException(
          "流程定义不存在: " + query.processDefinitionId() + "（分区 " + query.partitionId() + "）");
    }
    final int limit = QueryLimits.normalize(query.limit());
    final List<ProcessElementPageVo.Row> elements = new ArrayList<>();
    collect(runtime.executableProcess(), elements);
    elements.sort(Comparator.comparing(ProcessElementPageVo.Row::elementId));
    final String after = query.afterElementId();
    final List<ProcessElementPageVo.Row> remaining =
        (after == null || after.isBlank())
            ? elements
            : elements.stream().filter(row -> row.elementId().compareTo(after) > 0).toList();
    if (remaining.size() <= limit) {
      return new ProcessElementPageVo(remaining, null);
    }
    return new ProcessElementPageVo(
        remaining.subList(0, limit), remaining.get(limit - 1).elementId());
  }

  /** 收集元素全集：{@code getFlowElements()} 是扁平登记（含子流程内嵌套元素、子流程与事件子流程容器自身）， 边界事件挂活动之下不在扁平表——逐活动补收。 */
  private static void collect(
      final BpmnProcess process, final List<ProcessElementPageVo.Row> rows) {
    for (final BpmnFlowElement element : process.getFlowElements()) {
      rows.add(toRow(element));
      if (element instanceof BpmnActivity activity) {
        activity.getBoundaryEvents().forEach(boundary -> rows.add(toRow(boundary)));
      }
    }
  }

  private static ProcessElementPageVo.Row toRow(final BpmnFlowElement element) {
    return new ProcessElementPageVo.Row(
        element.getId(),
        element.getName(),
        element.getElementType() == null ? null : element.getElementType().name(),
        element.getDocumentation(),
        element.getProperties());
  }
}
