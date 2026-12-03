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
package com.anyilanxin.kunpeng.gateway.webapp.controller;

import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionDetailQueryVo;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionDetailVo;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionPageVo;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionQueryVo;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstanceDetailQueryVo;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstanceDetailVo;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstancePageVo;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstanceQueryVo;
import com.anyilanxin.kunpeng.engine.query.business.job.JobPageVo;
import com.anyilanxin.kunpeng.engine.query.business.job.JobQueryVo;
import com.anyilanxin.kunpeng.engine.query.business.usertask.UserTaskPageVo;
import com.anyilanxin.kunpeng.engine.query.business.usertask.UserTaskQueryVo;
import com.anyilanxin.kunpeng.gateway.webapp.ConditionalOnWebappEnabled;
import com.anyilanxin.kunpeng.gateway.webapp.core.WebappResult;
import com.anyilanxin.kunpeng.gateway.webapp.service.WebappBusinessQueryService;
import com.anyilanxin.kunpeng.protocol.common.LanguageConstant;
import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import com.anyilanxin.kunpeng.protocol.common.Protocol;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * 业务数据查询接口：流程定义/实例/用户任务/job 四域只读查询（cursor 分页 + 值级过滤），
 * 定义固定路由部署分区、其余显式指定分区，不聚合多分区。全部只读，写操作（改派/办理等）列二期。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@RestController
@RequestMapping(
    value = "/{version}/webapp/business",
    version = "v1",
    produces = MediaType.APPLICATION_JSON_VALUE)
@ConditionalOnWebappEnabled
public class WebappBusinessQueryController {

  /** 流程定义查询固定路由部署分区 */
  private static final int DEPLOYMENT_PARTITION = Protocol.DEPLOYMENT_PARTITION;

  private final WebappBusinessQueryService queryService;

  public WebappBusinessQueryController(final WebappBusinessQueryService queryService) {
    this.queryService = queryService;
  }

  /** 流程定义分页（定义 id 升序，cursor 续扫；不含 XML 大字段） */
  @GetMapping("/definitions")
  public Mono<WebappResult<ProcessDefinitionPageVo>> definitions(
      @RequestParam(name = "after", defaultValue = "0") final long afterDefinitionId,
      @RequestParam(name = "limit", defaultValue = "0") final int limit,
      @RequestParam(name = "tenantId", required = false) final String tenantId,
      @RequestParam(name = "definitionKey", required = false) final String definitionKey,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.definitions(
                    new ProcessDefinitionQueryVo(
                        DEPLOYMENT_PARTITION, afterDefinitionId, limit, tenantId, definitionKey),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** 流程定义详情（含 BPMN XML 全文，供图渲染） */
  @GetMapping("/definitions/{definitionId}")
  public Mono<WebappResult<ProcessDefinitionDetailVo>> definitionDetail(
      @PathVariable final long definitionId,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.definitionDetail(
                    new ProcessDefinitionDetailQueryVo(DEPLOYMENT_PARTITION, definitionId),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** 流程实例分页（实例 id 降序；completed=true 查历史归档、false 查运行中活跃列族） */
  @GetMapping("/instances")
  public Mono<WebappResult<ProcessInstancePageVo>> instances(
      @RequestParam(name = "partitionId") final int partitionId,
      @RequestParam(name = "completed", defaultValue = "false") final boolean completed,
      @RequestParam(name = "after", defaultValue = "0") final long afterInstanceId,
      @RequestParam(name = "limit", defaultValue = "0") final int limit,
      @RequestParam(name = "state", required = false) final String state,
      @RequestParam(name = "definitionKey", required = false) final String definitionKey,
      @RequestParam(name = "tenantId", required = false) final String tenantId,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.instances(
                    new ProcessInstanceQueryVo(
                        partitionId,
                        completed,
                        afterInstanceId,
                        limit,
                        state,
                        definitionKey,
                        tenantId),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** 流程实例详情（基础信息 + 变量 + 流转明细；运行中读活跃、完结读归档） */
  @GetMapping("/instances/{partitionId}/{instanceId}")
  public Mono<WebappResult<ProcessInstanceDetailVo>> instanceDetail(
      @PathVariable final int partitionId,
      @PathVariable final long instanceId,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.instanceDetail(
                    new ProcessInstanceDetailQueryVo(partitionId, instanceId),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** 用户任务分页（任务 id 降序，只查活跃任务） */
  @GetMapping("/user-tasks")
  public Mono<WebappResult<UserTaskPageVo>> userTasks(
      @RequestParam(name = "partitionId") final int partitionId,
      @RequestParam(name = "after", defaultValue = "0") final long afterTaskId,
      @RequestParam(name = "limit", defaultValue = "0") final int limit,
      @RequestParam(name = "state", required = false) final String state,
      @RequestParam(name = "assignee", required = false) final String assignee,
      @RequestParam(name = "definitionKey", required = false) final String definitionKey,
      @RequestParam(name = "tenantId", required = false) final String tenantId,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.userTasks(
                    new UserTaskQueryVo(
                        partitionId, afterTaskId, limit, state, assignee, definitionKey, tenantId),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** job 分页（job id 降序，只查活跃 job） */
  @GetMapping("/jobs")
  public Mono<WebappResult<JobPageVo>> jobs(
      @RequestParam(name = "partitionId") final int partitionId,
      @RequestParam(name = "after", defaultValue = "0") final long afterJobId,
      @RequestParam(name = "limit", defaultValue = "0") final int limit,
      @RequestParam(name = "state", required = false) final String state,
      @RequestParam(name = "jobType", required = false) final String jobType,
      @RequestParam(name = "lockOwner", required = false) final String lockOwner,
      @RequestParam(name = "tenantId", required = false) final String tenantId,
      @RequestHeader(name = LanguageConstant.X_KUNPENG_LANGUAGE, required = false)
          final String languageHeader) {
    return Mono.fromSupplier(
            () ->
                queryService.jobs(
                    new JobQueryVo(
                        partitionId, afterJobId, limit, state, jobType, lockOwner, tenantId),
                    resolveLanguage(languageHeader)))
        .map(WebappResult::ok);
  }

  /** 请求语言解析：缺头为 UNSET；非法值抛 IllegalArgumentException（错误信封响亮呈现，不静默兜底） */
  private static LanguageType resolveLanguage(final String languageHeader) {
    if (languageHeader == null || languageHeader.isBlank()) {
      return LanguageType.UNSET;
    }
    return LanguageType.fromTag(languageHeader);
  }
}
