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
package com.anyilanxin.orcheng.broker.query;

import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.business.ClusterBusinessService;
import com.anyilanxin.orcheng.broker.business.raft.BusinessPartitionService;
import com.anyilanxin.orcheng.broker.business.raft.step.transition.BusinessTransitionContent;
import com.anyilanxin.orcheng.engine.query.PartitionedQueryExecutor;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import com.anyilanxin.orcheng.repository.business.BusinessRepositoryFactory;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 业务分区查询执行面（broker 侧实现引擎查询的 {@link PartitionedQueryExecutor}）：分区解析 + 分区 actor 线程分发 +
 * 分区仓储缓存。分区归属、transition 链与仓储生命周期都是 broker 的内部事实——引擎查询模块只面向 SPI。
 *
 * <p><b>线程与一致性</b>：读操作经目标分区 transition actor 的并发控制提交——与引擎写、分区角色转换在同一 actor 上串行，
 * 仓储复用缓冲零并发竞争；库关闭（分区转非活跃）与读取不可能交错。
 *
 * <p><b>仓储缓存</b>：每分区持一个 {@link BusinessRepository}（与引擎侧仓储同构独立实例），按工厂身份换代——
 * 库关闭重开时工厂换新实例，缓存随之重建；旧实例的事务随库关闭释放（换代频度与分区角色转换同级，同快照提供者按次创建先例）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class BusinessPartitionQueryExecutor implements PartitionedQueryExecutor {

  private final ClusterBusinessService clusterBusinessService;

  /** 分区仓储缓存（键分区 id；条目只被对应分区 actor 线程读写） */
  private final Map<Integer, CachedRepository> repositoryCache = new ConcurrentHashMap<>();

  public BusinessPartitionQueryExecutor(final ClusterBusinessService clusterBusinessService) {
    this.clusterBusinessService = clusterBusinessService;
  }

  @Override
  public <R> CompletableFuture<R> onPartition(
      final int partitionId, final Function<BusinessRepository, R> reader) {
    if (partitionId <= 0) {
      throw new IllegalArgumentException("partitionId 必须显式指定(>0): " + partitionId);
    }
    final BusinessPartitionService partition = clusterBusinessService.getRaftPartition(partitionId);
    if (partition == null) {
      throw new IllegalStateException("分区不归本节点持有: " + partitionId);
    }
    final var transition = partition.context().getPartitionTransition();
    if (transition == null) {
      throw new IllegalStateException("分区尚未完成启动: " + partitionId);
    }
    final BusinessTransitionContent content = transition.content();
    // 读与引擎写/角色转换同 actor 串行；读函数异常经 call 异常完成（错误回包）
    final ActorFuture<R> actorFuture =
        content
            .getConcurrencyControl()
            .call(() -> reader.apply(repositoryOf(partitionId, content)));
    final CompletableFuture<R> result = new CompletableFuture<>();
    actorFuture.onComplete(
        (value, error) -> {
          if (error != null) {
            result.completeExceptionally(error);
          } else {
            result.complete(value);
          }
        });
    return result;
  }

  private BusinessRepository repositoryOf(
      final int partitionId, final BusinessTransitionContent content) {
    final BusinessRepositoryFactory factory = content.getRepositoryFactory();
    if (factory == null) {
      throw new IllegalStateException("分区库未打开(非活跃): " + partitionId);
    }
    final CachedRepository cached = repositoryCache.get(partitionId);
    if (cached != null && cached.factory == factory) {
      return cached.repository;
    }
    final BusinessRepository repository = factory.create();
    repositoryCache.put(partitionId, new CachedRepository(factory, repository));
    return repository;
  }

  private record CachedRepository(
      BusinessRepositoryFactory factory, BusinessRepository repository) {}
}
