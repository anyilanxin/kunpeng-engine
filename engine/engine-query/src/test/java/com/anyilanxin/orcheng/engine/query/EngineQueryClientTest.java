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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/** 查询客户端的路由与滚动分页策略：随机分区分摊、cursor 钉分区、全分区外层循环轮询、失败信封转异常。 */
class EngineQueryClientTest {

  private static final MemberId LEADER = MemberId.from("node-1");
  private static final List<Integer> PARTITIONS = List.of(1, 2, 3);

  @Test
  void shouldRandomPartitionPageAndPinPartitionAcrossPages() {
    // 随机分布：大量首页请求应命中多个分区（随机分摊读负载）
    final var hits = new HashMap<Integer, Integer>();
    for (var i = 0; i < 200; i++) {
      hits.merge(client().randomPartition(), 1, Integer::sum);
    }
    assertTrue(hits.size() > 1, "随机分区应命中多个分区: " + hits);
    assertEquals(PARTITIONS, List.copyOf(hits.keySet()).stream().sorted().toList());

    // 首页随机选分区，翻页钉住执行分区
    final var sent = new ArrayList<EngineQueryRequest>();
    final var client =
        new EngineQueryClient(
            (request, leader) -> {
              sent.add(request);
              return CompletableFuture.completedFuture(EngineQueryResponse.ok(fakePage(request)));
            },
            partition -> LEADER,
            PARTITIONS,
            null);
    final var first = client.randomPartitionPage("t", after -> Collections.singletonMap("after", after), null, FakePage.class);
    final int pinned = first.nextCursor().partitionId();
    final var second =
        client.randomPartitionPage("t", after -> Collections.singletonMap("after", after), first.nextCursor(), FakePage.class);
    assertEquals(pinned, second.nextCursor().partitionId());
    // 第二页请求钉同一分区且 after 透传
    assertEquals(pinned, sent.get(1).partitionId());
    assertEquals(101L, ((Map<?, ?>) sent.get(1).payload()).get("after"));

    // 翻尽：nextCursor 为 null
    final var clientExhausted =
        new EngineQueryClient(
            (request, leader) ->
                CompletableFuture.completedFuture(EngineQueryResponse.ok(new FakePage(List.of(), null))),
            partition -> LEADER,
            PARTITIONS,
            null);
    final var page =
        clientExhausted.randomPartitionPage("t", after -> Collections.singletonMap("after", after), null, FakePage.class);
    assertNull(page.nextCursor());
  }

  @Test
  void shouldScrollAllPartitionsInOuterLoopOrder() {
    // 分区 1 一页翻尽 → 分区 2 首页带游标 → 分区 2 游标页翻尽 → 分区 3 空页 → 整体翻尽
    final var scenario = new HashMap<String, FakePage>();
    scenario.put("1|null", new FakePage(List.of("1a"), null));
    scenario.put("2|null", new FakePage(List.of("2a", "2b"), 9L));
    scenario.put("2|9", new FakePage(List.of(), null));
    scenario.put("3|null", new FakePage(List.of(), null));
    final var sent = new ArrayList<EngineQueryRequest>();
    final var client =
        new EngineQueryClient(
            (request, leader) -> {
              sent.add(request);
              final Object after =
                  request.payload() instanceof Map<?, ?> map ? map.get("after") : null;
              return CompletableFuture.completedFuture(
                  EngineQueryResponse.ok(
                      scenario.get(request.partitionId() + "|" + after)));
            },
            partition -> LEADER,
            PARTITIONS,
            null);

    // 首页：分区 1（一页翻尽则自动进分区 2，返回分区 2 的页）
    final var first = client.allPartitionsPage("t", after -> Collections.singletonMap("after", after), null, FakePage.class);
    assertEquals(2, first.nextCursor().partitionId());
    assertEquals(List.of("2a", "2b"), first.page().rows());

    // 续页：钉分区 2，after=9；分区 2 翻尽自动进分区 3（空页），全部翻尽 → cursor null
    final var second =
        client.allPartitionsPage("t", after -> Collections.singletonMap("after", after), first.nextCursor(), FakePage.class);
    assertNull(second.nextCursor());
    assertEquals(List.of(), second.page().rows());

    // 请求序列：分区 1 → 分区 2 → 分区 2(游标) → 分区 3
    assertEquals(List.of(1, 2, 2, 3), sent.stream().map(EngineQueryRequest::partitionId).toList());
  }

  @Test
  void shouldRejectCursorPartitionOutsideTopologyAndSurfaceFailureEnvelope() {
    final var client = client();
    assertThrows(
        IllegalArgumentException.class,
        () ->
            client.allPartitionsPage(
                "t", after -> Collections.singletonMap("after", after), new EngineQueryClient.PartitionCursor(99, null), FakePage.class));

    final var failing =
        new EngineQueryClient(
            (request, leader) ->
                CompletableFuture.completedFuture(EngineQueryResponse.error("boom")),
            partition -> LEADER,
            PARTITIONS,
            null);
    final var error =
        assertThrows(
            IllegalStateException.class,
            () -> failing.query("t", 1, Map.of(), FakePage.class));
    assertTrue(error.getMessage().contains("boom"));
  }

  @Test
  void shouldQuerySinglePartitionViaLeaderRouting() {
    final var routed = new ArrayList<Integer>();
    final var client =
        new EngineQueryClient(
            (request, leader) -> {
              routed.add(leader.hashCode());
              return CompletableFuture.completedFuture(EngineQueryResponse.ok(fakePage(request)));
            },
            partition -> MemberId.from("leader-" + partition),
            PARTITIONS,
            "zh-CN");
    final var page = client.query("t", 2, Collections.singletonMap("k", "v"), FakePage.class);
    assertNotNull(page);
    assertEquals(1, routed.size());
  }

  private static EngineQueryClient client() {
    return new EngineQueryClient(
        (request, leader) ->
            CompletableFuture.completedFuture(EngineQueryResponse.ok(fakePage(request))),
        partition -> LEADER,
        PARTITIONS,
        null);
  }

  private static FakePage fakePage(final EngineQueryRequest request) {
    return new FakePage(List.of("r-" + request.partitionId()), 101L);
  }

  /** 测试用分页响应：实现 PagedResult（Long cursor）。 */
  public record FakePage(List<String> rows, Long nextCursor) implements PagedResult {}
}
