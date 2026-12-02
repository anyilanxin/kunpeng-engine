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

import com.anyilanxin.kunpeng.engine.query.QueryProcessor;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.kunpeng.protocol.business.impl.record.command.variable.VariableRecord;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.ArrayList;
import java.util.List;

/**
 * 流程实例详情查询处理器（显式分区）：先归档后活跃双来源——完结实例读历史归档（INDEX 头 + DETAIL 活动/变量透传帧）， 运行中实例读活跃列族（实例子索引逐活动行 +
 * 变量按作用域：实例根 + 各活动实例作用域）。变量值经文档解码全新物化，跨迭代步无别名。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ProcessInstanceDetailProcessor
    implements QueryProcessor<ProcessInstanceDetailQueryVo> {

  @Override
  public String type() {
    return QueryTypes.PROCESS_INSTANCE_DETAIL;
  }

  @Override
  public Class<ProcessInstanceDetailQueryVo> requestType() {
    return ProcessInstanceDetailQueryVo.class;
  }

  @Override
  public Object process(
      final BusinessRepository repository, final ProcessInstanceDetailQueryVo query) {
    // 先归档后活跃：完结实例在归档，运行中在活跃列族，两处皆无为不存在
    final ProcessInstanceRecord archived =
        repository.historyArchiveRepository().getProcessInstance(query.processInstanceId());
    if (archived != null) {
      return completedDetail(repository, query.processInstanceId(), archived);
    }
    final ProcessInstanceRecord running =
        repository.processInstanceRepository().getRecord(query.processInstanceId());
    if (running == null) {
      throw new IllegalStateException("流程实例不存在: " + query.processInstanceId());
    }
    return runningDetail(repository, query.processInstanceId(), running);
  }

  /** 已完结详情：归档 INDEX 头 + DETAIL 活动/变量（透传帧按实体类型解码） */
  private static ProcessInstanceDetailVo completedDetail(
      final BusinessRepository repository,
      final long processInstanceId,
      final ProcessInstanceRecord instance) {
    final List<ProcessInstanceDetailVo.VariableScope> variables = new ArrayList<>();
    repository
        .historyArchiveRepository()
        .forEachVariable(
            processInstanceId,
            (scopeId, record) ->
                variables.add(
                    new ProcessInstanceDetailVo.VariableScope(scopeId, record.getVariables())));
    final List<ProcessInstanceDetailVo.Activity> activities = new ArrayList<>();
    repository
        .historyArchiveRepository()
        .forEachActivityInstance(
            processInstanceId,
            (activityId, record) -> activities.add(toActivity(activityId, record)));
    return new ProcessInstanceDetailVo(
        processInstanceId,
        instance.getProcessDefinitionKey(),
        instance.getProcessDefinitionName(),
        instance.getProcessDefinitionId(),
        instance.getState().name(),
        true,
        instance.getStartTime(),
        instance.getEndTime(),
        instance.getBusinessKey(),
        instance.getStartUserId(),
        instance.getTenantId(),
        variables,
        activities);
  }

  /** 运行中详情：活跃实例行 + 活动子索引逐行 + 变量按作用域（实例根 + 各活动实例作用域） */
  private static ProcessInstanceDetailVo runningDetail(
      final BusinessRepository repository,
      final long processInstanceId,
      final ProcessInstanceRecord instance) {
    final List<ProcessInstanceDetailVo.VariableScope> variables = new ArrayList<>();
    final VariableRecord variable =
        repository.variableRepository().getRecord(processInstanceId).orElse(null);
    if (variable != null) {
      variables.add(
          new ProcessInstanceDetailVo.VariableScope(processInstanceId, variable.getVariables()));
    }
    final List<Long> activityIds =
        repository.instanceRepository().getActivityByProcessInstanceId(processInstanceId);
    final List<ProcessInstanceDetailVo.Activity> activities = new ArrayList<>(activityIds.size());
    for (final long activityId : activityIds) {
      final ActivityInstanceRecord activity = repository.instanceRepository().getRecord(activityId);
      if (activity != null) {
        activities.add(toActivity(activityId, activity));
        // 活动实例即变量作用域（本地变量），有快照则收进变量集
        final VariableRecord scoped =
            repository.variableRepository().getRecord(activityId).orElse(null);
        if (scoped != null) {
          variables.add(
              new ProcessInstanceDetailVo.VariableScope(activityId, scoped.getVariables()));
        }
      }
    }
    return new ProcessInstanceDetailVo(
        processInstanceId,
        instance.getProcessDefinitionKey(),
        instance.getProcessDefinitionName(),
        instance.getProcessDefinitionId(),
        instance.getState().name(),
        false,
        instance.getStartTime(),
        instance.getEndTime(),
        instance.getBusinessKey(),
        instance.getStartUserId(),
        instance.getTenantId(),
        variables,
        activities);
  }

  private static ProcessInstanceDetailVo.Activity toActivity(
      final long activityId, final ActivityInstanceRecord record) {
    return new ProcessInstanceDetailVo.Activity(
        activityId,
        record.getActivityDefinitionKey(),
        record.getActivityDefinitionName(),
        record.getActivityDefinitionType().name(),
        record.getParentActivityInstanceId(),
        record.getState().name(),
        record.getStartTime(),
        record.getEndTime());
  }
}
