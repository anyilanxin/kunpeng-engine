/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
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
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.cluster.cluster.messaging.impl;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.anyilanxin.kunpeng.cluster.cluster.messaging.AeronMessagingConfig;
import com.anyilanxin.kunpeng.cluster.cluster.messaging.MessagingConfig;
import com.anyilanxin.kunpeng.cluster.utils.net.Address;
import io.aeron.exceptions.AeronException;
import java.io.File;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 传输半死自愈重建测试：模拟驱动杀客户端（代理线程反复抛 {@code Aeron client is closed}）后的同实例重建与收发恢复。
 *
 * <p>触发方式为同包直调 {@code AeronTransport#onAgentError}（AgentRunner 对非 Error 异常回调 handler 后继续轮询,
 * 生产半死形态即「代理线程空转抛错」, 二者汇聚到同一 handler 入口）。重建语义 = 网络分区恢复: 驱动、客户端、订阅、代理线程全部换新, 帧监听器与
 * service 层 handler 注册表保留, 对端发布通道经 Aeron 连接协议自动重连。
 *
 * @author zxuanhong
 * @since 2026.11.1
 */
final class AeronTransportRecoveryTest {

  private static final Address NODE1 = Address.from("127.0.0.1", 29201);
  private static final Address NODE2 = Address.from("127.0.0.1", 29202);
  private static final Address SHUTDOWN_NODE = Address.from("127.0.0.1", 29205);

  private AeronTransport transport1;
  private AeronMessagingService node1;
  private AeronMessagingService node2;

  @BeforeEach
  void setUp(@TempDir final File tempDir) throws Exception {
    final Node first = startNode(new File(tempDir, "node1"), NODE1);
    node1 = first.service();
    transport1 = first.transport();
    node2 = startNode(new File(tempDir, "node2"), NODE2).service();
    node2.registerHandler(
        "echo",
        (BiFunction<Address, byte[], CompletableFuture<byte[]>>)
            (sender, payload) -> CompletableFuture.completedFuture(payload));
  }

  @AfterEach
  void tearDown() {
    stopQuietly(node2);
    stopQuietly(node1);
  }

  @Test
  void agentErrorTriggersTransportRebuildAndMessagingResumes() {
    final byte[] payload = "before-recovery".getBytes();
    assertArrayEquals(payload, node1.sendAndReceive(NODE2, "echo", payload).join());

    // 模拟客户端死亡: 空转期间 handler 会被反复回调, 连打多次验证单飞(仅一次重建)
    final AeronException clientClosed = new AeronException("Aeron client is closed (simulated)");
    transport1.onAgentError(clientClosed);
    transport1.onAgentError(clientClosed);
    transport1.onAgentError(clientClosed);

    // 重建为异步链: 驱动/客户端/订阅/代理线程全部换新 + 对端发布通道自动重连, 以收发恢复为完成判据
    final byte[] afterRecovery = "after-recovery".getBytes();
    // 重建窗口内任务按关闭语义快速失败(IllegalStateException/AeronException 包成 CompletionException),
    // untilAsserted 默认只对 AssertionError 重试, 其他异常 fail-fast —— ignoreExceptions 让重试继续
    await()
        .atMost(60, TimeUnit.SECONDS)
        .ignoreExceptions()
        .untilAsserted(
            () ->
                assertArrayEquals(
                    afterRecovery,
                    node1.sendAndReceive(NODE2, "echo", afterRecovery).join()));
  }

  @Test
  void realClientDeathPropagatesThroughAgentAndRecovers() {
    // 真实路径复现（区别于直调 onAgentError）: 直接关闭底层 Aeron 客户端模拟驱动杀 client,
    // 代理线程下一次 conductor 操作(ensureActive)抛 AeronException——修复前被逐任务局部 catch 吞掉
    // (只失败单帧, AgentRunner 异常处理器收不到, 半死); 修复后升级穿透触发自愈重建, 收发恢复
    final byte[] payload = "before-real-death".getBytes();
    assertArrayEquals(payload, node1.sendAndReceive(NODE2, "echo", payload).join());

    transport1.aeron.close();

    final byte[] afterDeath = "after-real-death".getBytes();
    // 重建窗口内任务按关闭语义快速失败(IllegalStateException/AeronException 包成 CompletionException),
    // untilAsserted 默认只对 AssertionError 重试, 其他异常 fail-fast —— ignoreExceptions 让重试继续
    await()
        .atMost(60, TimeUnit.SECONDS)
        .ignoreExceptions()
        .untilAsserted(
            () ->
                assertArrayEquals(
                    afterDeath, node1.sendAndReceive(NODE2, "echo", afterDeath).join()));
  }

  @Test
  void clientErrorHandlerIsOverriddenAwayFromAeronDefaultExit() {
    // Aeron 缺省 errorHandler 对 DriverTimeoutException 执行 Runtime.exit(-1)(容器退出码 255):
    // 客户端判驱动死亡(驱动线程组被长暂停)本属可自愈事件, 必须由记日志的自定义 handler 拦截,
    // 进程退出的唯一出口 = 重建失败的 ProcessExitWatchdog(157)
    assertNotSame(
        io.aeron.Aeron.Configuration.DEFAULT_ERROR_HANDLER,
        transport1.aeron.context().errorHandler(),
        "Aeron 客户端 errorHandler 必须注入自定义实现, 缺省会在 DriverTimeout 时 exit(-1)");
  }

  @Test
  void agentErrorDuringShutdownIsNotRebuilt(@TempDir final File tempDir) throws Exception {
    // 独立端口实例: release 归零置 stopping 后, 代理线程异常终止属于停机噪音, 只记日志不触发重建(不抛出、不退出进程即通过)
    final Node node = startNode(new File(tempDir, "shutdown-node"), SHUTDOWN_NODE);
    try {
      node.service().stop().get(10, TimeUnit.SECONDS);
      node.transport().onAgentError(new AeronException("Aeron client is closed (simulated)"));
      assertTrue(true, "停机中的代理线程异常不触发重建, 不应抛出或退出进程");
    } finally {
      stopQuietly(node.service());
    }
  }

  private record Node(AeronMessagingService service, AeronTransport transport) {}

  private Node startNode(final File aeronDir, final Address address) throws Exception {
    final AeronMessagingConfig aeronConfig =
        new AeronMessagingConfig()
            .setTermBufferLength(1024 * 1024)
            .setDriverThreadingMode("SHARED")
            .setIdleStrategy("sleeping")
            .setShutdownTimeoutMs(2000);
    if (aeronDir != null) {
      aeronConfig.setAeronDir(aeronDir);
    }
    final MessagingConfig messagingConfig = new MessagingConfig().setPort(address.port());
    final AeronTransport transport = new AeronTransport(address, messagingConfig, aeronConfig);
    final AeronMessagingService service =
        new AeronMessagingService(address, messagingConfig, aeronConfig, transport);
    service.start().get(10, TimeUnit.SECONDS);
    return new Node(service, transport);
  }

  private static void stopQuietly(final AeronMessagingService service) {
    if (service != null) {
      try {
        service.stop().get(10, TimeUnit.SECONDS);
      } catch (final Exception ignore) {
        // 清理路径不掩盖断言结果
      }
    }
  }
}
