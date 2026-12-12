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
package com.anyilanxin.orcheng.gateway.grpc;

import com.anyilanxin.orcheng.actor.runtime.Actor;
import com.anyilanxin.orcheng.broker.client.business.client.BusinessCommandClient;
import com.anyilanxin.orcheng.broker.client.business.client.impl.DefaultBusinessCommandClient;
import com.anyilanxin.orcheng.broker.client.core.BrokerClient;
import com.anyilanxin.orcheng.broker.client.core.LanguageAwareBrokerClient;
import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;
import com.anyilanxin.orcheng.cluster.cluster.messaging.ClusterCommunicationService;
import com.anyilanxin.orcheng.cluster.config.topology.cluster.ClusterTopologyService;
import com.anyilanxin.orcheng.cluster.utils.TlsConfigUtil;
import com.anyilanxin.orcheng.configuration.SecurityCfg;
import com.anyilanxin.orcheng.configuration.gateway.GatewayAuthorizationCfg;
import com.anyilanxin.orcheng.configuration.gateway.GatewayCfg;
import com.anyilanxin.orcheng.configuration.gateway.GatewayGrpcNetworkCfg;
import com.anyilanxin.orcheng.configuration.gateway.GatewayThreadsCfg;
import com.anyilanxin.orcheng.gateway.grpc.gatewaydiscover.GatewayTopologyManager;
import com.anyilanxin.orcheng.gateway.grpc.gatewaydiscover.GatewayTopologyManagerImpl;
import com.anyilanxin.orcheng.gateway.grpc.health.ActiveConnectionCounter;
import com.anyilanxin.orcheng.gateway.grpc.health.GatewayHealthManager;
import com.anyilanxin.orcheng.gateway.grpc.health.impl.GatewayHealthManagerImpl;
import com.anyilanxin.orcheng.gateway.grpc.service.GrpcService;
import com.anyilanxin.orcheng.gateway.grpc.service.impl.*;
import com.anyilanxin.orcheng.gateway.job.GatewayJobHub;
import com.anyilanxin.orcheng.protocol.gateway.GatewayLoggers;
import com.anyilanxin.orcheng.utils.error.FatalErrorHandler;
import io.grpc.Server;
import io.grpc.netty.GrpcSslContexts;
import io.grpc.netty.NettyServerBuilder;
import io.micrometer.core.instrument.MeterRegistry;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;

/**
 * 网关 gRPC 服务器：装配业务服务、执行器与 TLS，并跟随 {@link Actor} 生命周期启停。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class GatewayGrpcService extends Actor {

  private static final Logger LOG = GatewayLoggers.GATEWAY_LOGGER_GRPC;

  private final GatewayCfg gatewayCfg;
  private final com.anyilanxin.orcheng.utils.jar.ExternalJarRepository jarRepository =
      new com.anyilanxin.orcheng.utils.jar.ExternalJarRepository();
  private final MeterRegistry meterRegistry;
  private final BrokerClient brokerClient;
  private final ClusterTopologyService topologyManager;
  private final GatewayTopologyManager gatewayTopologyManager;
  private final GatewayJobHub jobHub;
  private final ClusterCommunicationService communicationService;
  private final ActiveConnectionCounter connectionCounter = new ActiveConnectionCounter();
  private final GatewayHealthManager healthManager;
  private final List<GrpcService> grpcServices;
  private final Server grpcServer;
  private ExecutorService workerPool;

  public GatewayGrpcService(
      final GatewayCfg gatewayCfg,
      final MeterRegistry meterRegistry,
      final BrokerClient brokerClient,
      final ClusterTopologyService topologyManager,
      final GatewayTopologyManager gatewayTopologyManager,
      final GatewayJobHub jobHub,
      final AtomixCluster atomixCluster) {
    this.gatewayCfg = gatewayCfg;
    this.meterRegistry = meterRegistry;
    this.brokerClient = brokerClient;
    this.topologyManager = topologyManager;
    this.gatewayTopologyManager = gatewayTopologyManager;
    this.jobHub = jobHub;
    communicationService = atomixCluster.getCommunicationService();
    // 把本地连接计数交给拓扑管理器，供其对外发布网关负载。
    if (gatewayTopologyManager instanceof final GatewayTopologyManagerImpl impl) {
      impl.setConnectionCounter(connectionCounter);
    }
    grpcServices = createGrpcServices();
    healthManager = new GatewayHealthManagerImpl(grpcServices);
    grpcServer = createServer();
  }

  @Override
  protected void onActorStarting() {
    try {
      grpcServer.start();
    } catch (final IOException e) {
      throw new UncheckedIOException(e);
    }
    LOG.info("gRPC server started on port {} (grpc-tcp)", grpcServer.getPort());
  }

  @Override
  public void close() {
    grpcServer.shutdown();
    workerPool.shutdown();
    try {
      if (!workerPool.awaitTermination(15, TimeUnit.SECONDS)) {
        workerPool.shutdownNow();
      }
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      workerPool.shutdownNow();
    }
    super.close();
  }

  private List<GrpcService> createGrpcServices() {
    final GrpcErrorHandle errorHandle = new GrpcErrorHandle();
    // 业务命令统一走泛型完全确定的命令面客户端（按域拆分）；包一层语言盖章装饰器，当前调用语言随传输帧信封携带
    final BusinessCommandClient commands =
        new DefaultBusinessCommandClient(
            new LanguageAwareBrokerClient(brokerClient, LanguageContext::current));
    return List.of(
        new GrpcDeploymentServiceImpl(commands.deployment(), errorHandle),
        new GrpcIncidentServiceImpl(commands.incident(), errorHandle),
        new GrpcMessageServiceImpl(commands.message(), errorHandle),
        new GrpcSignalServiceImpl(commands.signal(), errorHandle),
        new GrpcJobServiceImpl(commands.job(), errorHandle, jobHub),
        new GrpcProcessInstanceServiceImpl(commands.processInstance(), errorHandle),
        new GrpcUserTaskServiceImpl(commands.userTask(), errorHandle),
        new GrpcVariableServiceImpl(commands.variable(), errorHandle),
        new GrpcExpressionServiceImpl(commands.expression(), errorHandle),
        new GrpcClusterManageServiceImpl(
            brokerClient,
            errorHandle,
            topologyManager,
            gatewayTopologyManager,
            connectionCounter,
            communicationService));
  }

  private Server createServer() {
    final NettyServerBuilder builder = configureNetwork(gatewayCfg.getNetwork());
    configureExecutor(builder);
    configureTls(builder);
    // 活跃 RPC 流计数（网关负载/活跃连接的事实源，经 GatewayTopologyManager 发布）：不注册则计数恒 0
    builder.addStreamTracerFactory(connectionCounter);
    builder.intercept(
        new AuthorizationMetadataInterceptor(
            mountCustomInterceptor(gatewayCfg.getAuthorization()),
            OidcTokenResolver.of(gatewayCfg.getAuthorization())));
    builder.intercept(new LanguageServerInterceptor());
    for (final GrpcService service : grpcServices) {
      builder.addService(service);
    }
    return builder.addService(healthManager.getHealthService()).build();
  }

  /**
   * 挂载自定义授权拦截器（与 sink 同款外部 jar 装载）：className 必填，jarPath 有值经 ExternalJarRepository 装载 （同内容 jar
   * 去重共享加载器），空则网关 classpath 查找；未配置返回 null
   */
  private AuthorizationInterceptor mountCustomInterceptor(final GatewayAuthorizationCfg cfg) {
    if (cfg == null
        || cfg.getInterceptor() == null
        || cfg.getInterceptor().getClassName() == null
        || cfg.getInterceptor().getClassName().isBlank()) {
      return null;
    }
    final com.anyilanxin.orcheng.configuration.gateway.InterceptorCfg interceptorCfg =
        cfg.getInterceptor();
    try {
      final ClassLoader classLoader =
          interceptorCfg.isExternal()
              ? jarRepository.load(interceptorCfg.getJarPath())
              : AuthorizationInterceptor.class.getClassLoader();
      final Class<?> clazz = Class.forName(interceptorCfg.getClassName(), true, classLoader);
      return (AuthorizationInterceptor) clazz.getDeclaredConstructor().newInstance();
    } catch (final ReflectiveOperationException
        | com.anyilanxin.orcheng.utils.jar.ExternalJarLoadException e) {
      throw new IllegalStateException(
          "自定义授权拦截器装载失败(无参构造是唯一实例化入口):" + interceptorCfg.getClassName(), e);
    }
  }

  private NettyServerBuilder configureNetwork(final GatewayGrpcNetworkCfg cfg) {
    requirePositive(cfg.getMinKeepAliveInterval(), "客户端最小保活间隔");
    final int maxMessageSize = positiveSize(cfg.getMaxMessageSize().toBytes(), "最大消息体积");
    final int flowControlWindow = positiveSize(cfg.getFlowControlWindow().toBytes(), "流控窗口");
    final int maxInboundMetadataSize =
        positiveSize(cfg.getMaxInboundMetadataSize().toBytes(), "请求元数据体积上限");
    requirePositive(cfg.getKeepAliveTime(), "服务端保活探测间隔");
    requirePositive(cfg.getKeepAliveTimeout(), "服务端保活超时");

    return NettyServerBuilder.forAddress(new InetSocketAddress(cfg.getHost(), cfg.getPort()))
        .maxInboundMessageSize(maxMessageSize)
        .maxInboundMetadataSize(maxInboundMetadataSize)
        .flowControlWindow(flowControlWindow)
        .permitKeepAliveTime(cfg.getMinKeepAliveInterval().toMillis(), TimeUnit.MILLISECONDS)
        .permitKeepAliveWithoutCalls(false)
        // 服务端主动保活：探测 NAT/负载均衡之后的半开连接，避免孤儿流在执行器里持续堆积。
        .keepAliveTime(cfg.getKeepAliveTime().toNanos(), TimeUnit.NANOSECONDS)
        .keepAliveTimeout(cfg.getKeepAliveTimeout().toNanos(), TimeUnit.NANOSECONDS);
  }

  private void configureExecutor(final NettyServerBuilder builder) {
    final GatewayThreadsCfg threads = gatewayCfg.getThreads();
    // 异步模式允许 FJP 在请求处理阻塞时弹性扩线程（上限约两倍核数），但用 maxThreads 封顶，防止雪崩。
    workerPool =
        new ForkJoinPool(
            threads.getGrpcMinThreads(),
            new GrpcPoolThreadFactory(),
            FatalErrorHandler.uncaughtExceptionHandler(LOG),
            true,
            0,
            threads.getGrpcMaxThreads(),
            1,
            pool -> false,
            1,
            TimeUnit.MINUTES);
    builder.executor(workerPool);
  }

  private void configureTls(final NettyServerBuilder builder) {
    final SecurityCfg security = gatewayCfg.getNetwork().getSecurity();
    if (!security.isEnabled()) {
      return;
    }

    try {
      builder.sslContext(loadSslContext(security));
    } catch (final Exception e) {
      throw new IllegalArgumentException("gRPC 服务端 TLS 配置无法加载", e);
    }
  }

  private SslContext loadSslContext(final SecurityCfg security) throws Exception {
    final SslContextBuilder builder;
    final var keyStorePath = security.getKeyStore().getFilePath();
    if (keyStorePath != null) {
      final var identity =
          TlsConfigUtil.loadServerIdentity(
              keyStorePath.toPath(), security.getKeyStore().getPassword().toCharArray());
      builder = SslContextBuilder.forServer(identity.privateKey(), identity.certificateChain());
    } else {
      builder =
          SslContextBuilder.forServer(
              security.getCertificateChainPath(), security.getPrivateKeyPath());
    }
    return GrpcSslContexts.configure(builder).build();
  }

  private static void requirePositive(final Duration value, final String label) {
    if (value.isNegative() || value.isZero()) {
      throw new IllegalArgumentException(label + "必须为正数");
    }
  }

  private static int positiveSize(final long bytes, final String label) {
    if (bytes <= 0 || bytes > Integer.MAX_VALUE) {
      throw new IllegalArgumentException(label + "必须为正数");
    }
    return (int) bytes;
  }

  private static final class GrpcPoolThreadFactory
      implements ForkJoinPool.ForkJoinWorkerThreadFactory {

    @Override
    public ForkJoinWorkerThread newThread(final ForkJoinPool pool) {
      final var worker = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
      worker.setName("kp-grpc-worker-" + worker.getPoolIndex());
      return worker;
    }
  }
}
