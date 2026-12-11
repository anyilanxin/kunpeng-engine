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
package com.anyilanxin.orcheng.engine.query;

import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;
import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import tools.jackson.databind.ObjectMapper;

/**
 * 引擎查询消费侧客户端（随机分区路由与全分区拓扑轮询的公共组件，webapp 与连接器运行时复用）：经统一查询命令通道（单一 subject）向分区 leader 所在 broker
 * 发查询信封，失败信封转异常（原因必达）。
 *
 * <p>两种滚动分页策略（RocksDB 无真正分页，一律 cursor 续扫）：
 *
 * <ul>
 *   <li>{@link #randomPartitionPage}：随机分区路由——首页随机选分区分摊读负载，cursor 携带执行分区保证翻页钉住同一分区（各分区数据经分发
 *       最终一致但时序可能漂移，跨分区续扫有漏项风险）。适用于随定义分发全分区可得的数据（流程定义分页、流程元素分页）。
 *   <li>{@link #allPartitionsPage}：分区外层循环轮询——按拓扑分区序逐分区翻尽再进下一分区，全部翻尽 cursor 为 null。适用于按 key 分区分布的数据
 *       （活动实例分页）。
 * </ul>
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
public final class EngineQueryClient {

  private static final ObjectMapper JSON = new ObjectMapper();
  private static final Duration QUERY_TIMEOUT = Duration.ofSeconds(10);

  /** 查询信封发送面（注入便于直测路由与轮询逻辑，不经集群消息面）。 */
  public interface Sender {
    CompletableFuture<EngineQueryResponse> send(EngineQueryRequest request, MemberId leader);
  }

  /**
   * 滚动分页游标：钉住的分区 + 页内 after 游标（与具体 Vo 的 cursor 同型：null / Long / String）。
   *
   * @param partitionId 执行分区（首页由策略选定：随机或拓扑序）
   * @param after 页内游标（null 表示该分区首页）
   */
  public record PartitionCursor(int partitionId, Object after) {}

  /**
   * 滚动分页结果：当前页 + 下一页游标（null 表示整体翻尽）。
   *
   * @param page 当前页（分页 Vo）
   * @param nextCursor 下一页游标，翻尽为 null
   */
  public record ScrollPage<V extends PagedResult>(V page, PartitionCursor nextCursor) {}

  private final Sender sender;
  private final Function<Integer, MemberId> partitionLeaderResolver;
  private final List<Integer> partitions;
  private final String languageTag;

  public EngineQueryClient(
      final AtomixCluster atomixCluster,
      final Function<Integer, MemberId> partitionLeaderResolver,
      final List<Integer> partitions,
      final String languageTag) {
    this(
        (request, leader) ->
            atomixCluster
                .getCommunicationService()
                .send(
                    EngineQueryService.SUBJECT,
                    request,
                    JSON::writeValueAsBytes,
                    bytes -> JSON.readValue(bytes, EngineQueryResponse.class),
                    leader,
                    QUERY_TIMEOUT),
        partitionLeaderResolver,
        partitions,
        languageTag);
  }

  EngineQueryClient(
      final Sender sender,
      final Function<Integer, MemberId> partitionLeaderResolver,
      final List<Integer> partitions,
      final String languageTag) {
    this.sender = sender;
    this.partitionLeaderResolver = partitionLeaderResolver;
    this.partitions = List.copyOf(partitions);
    this.languageTag = languageTag;
  }

  /** 拓扑分区 id 列表（升序快照，构造时注入）。 */
  public List<Integer> partitions() {
    return partitions;
  }

  /** 随机选一个分区（分摊读负载）。 */
  public int randomPartition() {
    return partitions.get(ThreadLocalRandom.current().nextInt(partitions.size()));
  }

  /**
   * 单分区查询：路由到分区 leader 所在 broker，失败信封转异常（原因必达）。
   *
   * @param type 查询类型（QueryTypes 常量）
   * @param partitionId 目标分区
   * @param payload 查询请求（处理器 requestType 的形态）
   * @param dataType 响应数据类型
   * @return 响应数据（Jackson 转换）
   */
  public <R> R query(
      final String type, final int partitionId, final Object payload, final Class<R> dataType) {
    final EngineQueryResponse response =
        sender
            .send(
                new EngineQueryRequest(type, partitionId, languageTag, payload),
                leaderOf(partitionId))
            .join();
    if (!response.success()) {
      throw new IllegalStateException("引擎查询失败(" + response.code() + "): " + response.message());
    }
    return JSON.convertValue(response.data(), dataType);
  }

  /**
   * 随机分区滚动分页：首页随机选分区，翻页钉住 cursor 分区；页翻尽（nextCursor 为 null）即整体翻尽——定义级数据全分区可得，不跨分区续扫。
   *
   * @param type 查询类型
   * @param payloadFactory 页内游标 → 查询请求（把 after 填进请求 Vo 的 cursor 字段）
   * @param cursor 上一页返回的游标，null 表示首页
   * @param voType 分页响应类型
   * @return 当前页 + 下一页游标
   */
  public <V extends PagedResult> ScrollPage<V> randomPartitionPage(
      final String type,
      final Function<Object, Object> payloadFactory,
      final PartitionCursor cursor,
      final Class<V> voType) {
    final int partitionId = cursor == null ? randomPartition() : cursor.partitionId();
    final V page =
        query(
            type,
            partitionId,
            payloadFactory.apply(cursor == null ? null : cursor.after()),
            voType);
    return new ScrollPage<>(
        page,
        page.nextCursor() == null ? null : new PartitionCursor(partitionId, page.nextCursor()));
  }

  /**
   * 全分区轮询滚动分页（分区外层循环）：按拓扑分区序逐分区 cursor 续扫，本分区翻尽进下一分区首页，全部翻尽 nextCursor 为 null。 适用于按 key
   * 分区分布的数据（各分区的页互不重叠，聚合顺序为分区序）。
   *
   * @param type 查询类型
   * @param payloadFactory 页内游标 → 查询请求（null 游标表示分区首页）
   * @param cursor 上一页返回的游标，null 表示从首个分区开始
   * @param voType 分页响应类型
   * @return 当前页 + 下一页游标
   */
  public <V extends PagedResult> ScrollPage<V> allPartitionsPage(
      final String type,
      final Function<Object, Object> payloadFactory,
      final PartitionCursor cursor,
      final Class<V> voType) {
    int index = 0;
    Object after = null;
    if (cursor != null) {
      index = partitions.indexOf(cursor.partitionId());
      if (index < 0) {
        throw new IllegalArgumentException(
            "分页游标分区不在拓扑内: " + cursor.partitionId() + "，当前分区: " + partitions);
      }
      after = cursor.after();
    }
    while (true) {
      final int partitionId = partitions.get(index);
      final V page = query(type, partitionId, payloadFactory.apply(after), voType);
      if (page.nextCursor() != null) {
        return new ScrollPage<>(page, new PartitionCursor(partitionId, page.nextCursor()));
      }
      index++;
      if (index >= partitions.size()) {
        return new ScrollPage<>(page, null);
      }
      after = null;
    }
  }

  private MemberId leaderOf(final int partitionId) {
    final MemberId leader = partitionLeaderResolver.apply(partitionId);
    if (leader == null) {
      throw new IllegalStateException("分区暂无 leader: " + partitionId);
    }
    return Objects.requireNonNull(leader, "分区 leader 不可达: " + partitionId);
  }
}
