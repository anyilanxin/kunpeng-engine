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
package com.anyilanxin.kunpeng.engine.query;

import com.anyilanxin.kunpeng.cluster.cluster.AtomixCluster;
import com.anyilanxin.kunpeng.repository.business.BusinessRepository;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import tools.jackson.databind.ObjectMapper;

/**
 * 引擎查询统一通道实现：单一 subject 应答处理器，请求信封按类型路由到 {@link QueryProcessor}，读经 {@link PartitionedQueryExecutor}
 * 落目标分区 actor 线程。所有失败路径（类型未注册、请求非法、分区不归本节点、处理异常） 都以结构化响应信封回包——错误必达，不做兜底。
 *
 * <p>载荷 JSON 编解码（Jackson 3，字段名即跨进程契约；消费方用 Jackson 2 解码同构信封）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class DefaultEngineQueryService implements EngineQueryService {

  /** 消息载荷 JSON 编解码 */
  private static final ObjectMapper JSON = new ObjectMapper();

  private final QueryProcessors processors;
  private final PartitionedQueryExecutor executor;

  public DefaultEngineQueryService(
      final Collection<? extends QueryProcessor<?>> processors,
      final PartitionedQueryExecutor executor) {
    this.processors = new QueryProcessors(processors);
    this.executor = executor;
  }

  @Override
  public void register(final AtomixCluster atomixCluster) {
    atomixCluster
        .getCommunicationService()
        .replyToAsync(
            SUBJECT,
            bytes -> JSON.readValue(bytes, EngineQueryRequest.class),
            this::handle,
            JSON::writeValueAsBytes,
            Runnable::run);
  }

  @Override
  public void unregister(final AtomixCluster atomixCluster) {
    atomixCluster.getCommunicationService().unsubscribe(SUBJECT);
  }

  /** 信封处理入口（包内可见：同包通道分发测试直测路由与错误映射，不经集群消息面） */
  CompletableFuture<EngineQueryResponse> handle(final EngineQueryRequest request) {
    final QueryProcessor<?> processor = processors.processorOf(request.type());
    if (processor == null) {
      return CompletableFuture.completedFuture(EngineQueryResponse.notFound(request.type()));
    }
    final Object query;
    try {
      query = JSON.convertValue(request.payload(), processor.requestType());
    } catch (final Exception e) {
      return CompletableFuture.completedFuture(
          EngineQueryResponse.badRequest("查询请求反序列化失败: " + e.getMessage()));
    }
    try {
      return executor
          .onPartition(request.partitionId(), repository -> invoke(processor, repository, query))
          .thenApply(EngineQueryResponse::ok)
          .exceptionally(DefaultEngineQueryService::responseOf);
    } catch (final Exception e) {
      return CompletableFuture.completedFuture(responseOf(e));
    }
  }

  @SuppressWarnings("unchecked")
  private static Object invoke(
      final QueryProcessor processor, final BusinessRepository repository, final Object query) {
    return processor.process(repository, query);
  }

  /** 异常映射信封：IllegalArgumentException → 400（请求非法），其余 → 500；原因消息必达 */
  private static EngineQueryResponse responseOf(final Throwable error) {
    final Throwable cause =
        error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
    return cause instanceof IllegalArgumentException
        ? EngineQueryResponse.badRequest(cause.getMessage())
        : EngineQueryResponse.error(cause.getMessage());
  }
}
