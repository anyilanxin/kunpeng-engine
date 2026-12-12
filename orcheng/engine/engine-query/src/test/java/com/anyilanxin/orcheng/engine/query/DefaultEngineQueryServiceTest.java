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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anyilanxin.orcheng.engine.query.business.definition.ProcessDefinitionQueryVo;
import com.anyilanxin.orcheng.repository.business.BusinessRepository;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

/**
 * 引擎查询统一通道分发测试：信封按类型路由、请求体反序列化、错误路径结构化回包（404 未注册 / 400 请求非法 / 500 处理失败）与
 * 分区执行面契约（信封分区透传、读函数恰执行一次）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class DefaultEngineQueryServiceTest {

  @Test
  void shouldRouteEnvelopeByTypeAndReturnOk() {
    final StubExecutor executor = new StubExecutor();
    final DefaultEngineQueryService service =
        new DefaultEngineQueryService(List.of(new StubProcessor("stub-result")), executor);

    final var response =
        service
            .handle(new EngineQueryRequest(QueryTypes.PROCESS_DEFINITION_PAGE, 1, null, null))
            .join();

    assertTrue(response.success(), "成功信封");
    assertEquals(200, response.code(), "成功码");
    assertEquals("stub-result", response.data(), "处理器产出进 data");
    assertEquals(1, executor.partitionOf, "信封分区透传到执行面");
    assertEquals(1, executor.invocations, "读函数恰执行一次");
  }

  @Test
  void shouldReturnNotFoundForUnregisteredType() {
    final DefaultEngineQueryService service =
        new DefaultEngineQueryService(List.of(), new StubExecutor());

    final var response = service.handle(new EngineQueryRequest("no-such-type", 1, null, null)).join();

    assertFalse(response.success(), "失败信封");
    assertEquals(404, response.code(), "未注册类型 404");
    assertTrue(response.message().contains("no-such-type"), "类型名进错误消息");
  }

  @Test
  void shouldMapIllegalArgumentExceptionToBadRequest() {
    final DefaultEngineQueryService service =
        new DefaultEngineQueryService(
            List.of(new ThrowingProcessor(new IllegalArgumentException("limit 超上限 200: 999"))),
            new StubExecutor());

    final var response =
        service.handle(new EngineQueryRequest(QueryTypes.PROCESS_DEFINITION_PAGE, 1, null, null)).join();

    assertFalse(response.success(), "失败信封");
    assertEquals(400, response.code(), "请求非法 400");
    assertEquals("limit 超上限 200: 999", response.message(), "原因必达");
  }

  @Test
  void shouldMapProcessingErrorTo500() {
    final DefaultEngineQueryService service =
        new DefaultEngineQueryService(
            List.of(new ThrowingProcessor(new IllegalStateException("流程定义不存在: 7"))),
            new StubExecutor());

    final var response =
        service.handle(new EngineQueryRequest(QueryTypes.PROCESS_DEFINITION_PAGE, 1, null, null)).join();

    assertFalse(response.success(), "失败信封");
    assertEquals(500, response.code(), "处理失败 500");
    assertEquals("流程定义不存在: 7", response.message(), "原因必达");
  }

  @Test
  void shouldDecodePayloadToProcessorRequestType() {
    final var received = new ProcessDefinitionQueryVo[] {null};
    final DefaultEngineQueryService service =
        new DefaultEngineQueryService(
            List.of(
                new QueryProcessor<ProcessDefinitionQueryVo>() {
                  @Override
                  public String type() {
                    return QueryTypes.PROCESS_DEFINITION_PAGE;
                  }

                  @Override
                  public Class<ProcessDefinitionQueryVo> requestType() {
                    return ProcessDefinitionQueryVo.class;
                  }

                  @Override
                  public Object process(
                      final BusinessRepository repository, final ProcessDefinitionQueryVo request) {
                    received[0] = request;
                    return "ok";
                  }
                }),
            new StubExecutor());

    final var response =
        service
            .handle(
                new EngineQueryRequest(
                    QueryTypes.PROCESS_DEFINITION_PAGE,
                    1,
                    null,
                    Map.of(
                        "partitionId", 1,
                        "afterDefinitionId", 20L,
                        "limit", 50,
                        "tenantId", "t",
                        "definitionKey", "k")))
            .join();

    assertTrue(response.success(), "载荷反序列化成功");
    assertEquals(
        new ProcessDefinitionQueryVo(1, 20, 50, "t", "k"),
        received[0],
        "载荷按处理器请求类型反序列化（字段名即契约）");
  }

  /** 立即执行读函数的桩执行面（真实执行面把读提交到分区 actor，此处同步等价） */
  private static final class StubExecutor implements PartitionedQueryExecutor {
    private int partitionOf = -1;
    private int invocations;

    @Override
    public <R> CompletableFuture<R> onPartition(
        final int partitionId, final Function<BusinessRepository, R> reader) {
      partitionOf = partitionId;
      invocations++;
      try {
        return CompletableFuture.completedFuture(reader.apply(null));
      } catch (final Exception e) {
        return CompletableFuture.failedFuture(e);
      }
    }
  }

  /** 恒返回固定产出的桩处理器 */
  private record StubProcessor(String result) implements QueryProcessor<Object> {
    @Override
    public String type() {
      return QueryTypes.PROCESS_DEFINITION_PAGE;
    }

    @Override
    public Class<Object> requestType() {
      return Object.class;
    }

    @Override
    public Object process(final BusinessRepository repository, final Object request) {
      return result;
    }
  }

  /** 处理即抛的处理器（错误映射路径） */
  private record ThrowingProcessor(RuntimeException error) implements QueryProcessor<Object> {
    @Override
    public String type() {
      return QueryTypes.PROCESS_DEFINITION_PAGE;
    }

    @Override
    public Class<Object> requestType() {
      return Object.class;
    }

    @Override
    public Object process(final BusinessRepository repository, final Object request) {
      throw error;
    }
  }
}
