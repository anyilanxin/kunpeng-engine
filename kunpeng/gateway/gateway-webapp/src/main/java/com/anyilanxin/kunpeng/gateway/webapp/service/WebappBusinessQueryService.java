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
package com.anyilanxin.kunpeng.gateway.webapp.service;

import static com.anyilanxin.kunpeng.protocol.common.ClusterCommonConstant.BUSINESS_RAFT_GROUP;

import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.cluster.cluster.Member;
import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.kunpeng.engine.query.EngineQueryRequest;
import com.anyilanxin.kunpeng.engine.query.EngineQueryResponse;
import com.anyilanxin.kunpeng.engine.query.EngineQueryService;
import com.anyilanxin.kunpeng.engine.query.QueryTypes;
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
import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import com.anyilanxin.kunpeng.protocol.common.Protocol;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import org.springframework.stereotype.Service;

/**
 * 业务数据查询转发：经引擎查询统一通道（单一 subject 信封）单播到目标分区 leader 所在 broker（数据真身在 broker 分区
 * RocksDB），本服务只做拓扑路由与信封编解码——流程定义固定路由部署分区，其余查询显式指定分区，一次请求恰打一个分区， 不做跨分区聚合。
 *
 * <p>broker 成员不可达、分区无 leader、查询报错（limit 超上限/分区不归该节点等，信封 fail 携带原因）都直接抛出—— 事实呈现，不做兜底。载荷 JSON 编解码用
 * Jackson 2（关未知字段失败容忍新旧版本混布；broker 侧 Jackson 3 同构信封）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Service
public class WebappBusinessQueryService {

  /** 查询单播超时 */
  private static final Duration QUERY_TIMEOUT = Duration.ofSeconds(8);

  /** 消息载荷 JSON 编解码（Jackson 2，与 broker 侧 Jackson 3 共享信封字段名契约） */
  private static final ObjectMapper JSON =
      new ObjectMapper().disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

  private final AtomixCluster atomixCluster;
  private final ClusterTopologyService topologyService;

  public WebappBusinessQueryService(
      final AtomixCluster atomixCluster, final ClusterTopologyService topologyService) {
    this.atomixCluster = atomixCluster;
    this.topologyService = topologyService;
  }

  /**
   * 流程定义分页查询（固定路由部署分区）。
   *
   * @param query 查询请求
   * @return 当页行与下一页 cursor
   */
  public ProcessDefinitionPageVo definitions(
      final ProcessDefinitionQueryVo query, final LanguageType language) {
    return query(
        QueryTypes.PROCESS_DEFINITION_PAGE,
        Protocol.DEPLOYMENT_PARTITION,
        query,
        ProcessDefinitionPageVo.class,
        language);
  }

  /**
   * 流程定义详情（含 BPMN XML，固定路由部署分区）。
   *
   * @param query 详情请求
   * @return 定义详情
   */
  public ProcessDefinitionDetailVo definitionDetail(
      final ProcessDefinitionDetailQueryVo query, final LanguageType language) {
    return query(
        QueryTypes.PROCESS_DEFINITION_DETAIL,
        Protocol.DEPLOYMENT_PARTITION,
        query,
        ProcessDefinitionDetailVo.class,
        language);
  }

  /**
   * 流程实例分页查询（显式分区；运行中读活跃列族、已完结读历史归档）。
   *
   * @param query 查询请求
   * @return 当页行与下一页 cursor
   */
  public ProcessInstancePageVo instances(
      final ProcessInstanceQueryVo query, final LanguageType language) {
    return query(
        QueryTypes.PROCESS_INSTANCE_PAGE,
        query.partitionId(),
        query,
        ProcessInstancePageVo.class,
        language);
  }

  /**
   * 流程实例详情（基础信息 + 变量 + 流转明细；先归档后活跃双来源）。
   *
   * @param query 详情请求
   * @return 实例详情
   */
  public ProcessInstanceDetailVo instanceDetail(
      final ProcessInstanceDetailQueryVo query, final LanguageType language) {
    return query(
        QueryTypes.PROCESS_INSTANCE_DETAIL,
        query.partitionId(),
        query,
        ProcessInstanceDetailVo.class,
        language);
  }

  /**
   * 用户任务分页查询（显式分区，只查活跃任务）。
   *
   * @param query 查询请求
   * @return 当页行与下一页 cursor
   */
  public UserTaskPageVo userTasks(final UserTaskQueryVo query, final LanguageType language) {
    return query(
        QueryTypes.USER_TASK_PAGE, query.partitionId(), query, UserTaskPageVo.class, language);
  }

  /**
   * job 分页查询（显式分区，只查活跃 job）。
   *
   * @param query 查询请求
   * @return 当页行与下一页 cursor
   */
  public JobPageVo jobs(final JobQueryVo query, final LanguageType language) {
    return query(QueryTypes.JOB_PAGE, query.partitionId(), query, JobPageVo.class, language);
  }

  /** 统一信封查询：按类型与分区发到分区 leader 所在 broker，失败信封转异常（原因必达） */
  private <R> R query(
      final String type,
      final int partitionId,
      final Object payload,
      final Class<R> dataType,
      final LanguageType language) {
    final EngineQueryResponse response =
        atomixCluster
            .getCommunicationService()
            .send(
                EngineQueryService.SUBJECT,
                new EngineQueryRequest(
                    type,
                    partitionId,
                    language == null || language == LanguageType.UNSET ? null : language.tag(),
                    payload),
                WebappBusinessQueryService::encode,
                WebappBusinessQueryService::decodeEnvelope,
                leaderMemberOf(partitionId).id(),
                QUERY_TIMEOUT)
            .join();
    if (!response.success()) {
      throw new IllegalStateException("引擎查询失败(" + response.code() + "): " + response.message());
    }
    return JSON.convertValue(response.data(), dataType);
  }

  /** 解析目标分区 leader 所在 broker 成员（无 leader / 成员不可达直接抛） */
  private Member leaderMemberOf(final int partitionId) {
    final MemberId leader =
        topologyService.getPartitionLeader(PartitionId.from(BUSINESS_RAFT_GROUP, partitionId));
    if (leader == null) {
      throw new IllegalStateException("分区暂无 leader: " + partitionId);
    }
    final Member member = atomixCluster.getMembershipService().getMember(leader);
    if (member == null) {
      throw new IllegalStateException("分区 leader 不在成员清单: " + leader.id());
    }
    if (!member.isReachable()) {
      throw new IllegalStateException("分区 leader 不可达: " + leader.id());
    }
    return member;
  }

  private static byte[] encode(final Object value) {
    try {
      return JSON.writeValueAsBytes(value);
    } catch (final com.fasterxml.jackson.core.JsonProcessingException e) {
      throw new IllegalStateException("查询请求序列化失败", e);
    }
  }

  private static EngineQueryResponse decodeEnvelope(final byte[] payload) {
    try {
      return JSON.readValue(payload, EngineQueryResponse.class);
    } catch (final java.io.IOException e) {
      throw new IllegalStateException("查询响应反序列化失败", e);
    }
  }
}
