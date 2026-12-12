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
package com.anyilanxin.orcheng.cluster.cluster.messaging.impl;

import com.anyilanxin.orcheng.cluster.cluster.messaging.AeronMessagingConfig;
import com.anyilanxin.orcheng.cluster.cluster.messaging.MessagingConfig;
import com.anyilanxin.orcheng.cluster.utils.concurrent.ProcessExitWatchdog;
import com.anyilanxin.orcheng.cluster.utils.net.Address;
import io.aeron.Aeron;
import io.aeron.ExclusivePublication;
import io.aeron.FragmentAssembler;
import io.aeron.Publication;
import io.aeron.Subscription;
import io.aeron.exceptions.AeronException;
import java.net.ConnectException;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;
import org.agrona.DirectBuffer;
import org.agrona.concurrent.Agent;
import org.agrona.concurrent.AgentRunner;
import org.agrona.concurrent.BackoffIdleStrategy;
import org.agrona.concurrent.BusySpinIdleStrategy;
import org.agrona.concurrent.IdleStrategy;
import org.agrona.concurrent.ManyToOneConcurrentArrayQueue;
import org.agrona.concurrent.SleepingMillisIdleStrategy;
import org.agrona.concurrent.UnsafeBuffer;
import org.agrona.concurrent.YieldingIdleStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Aeron 传输底座：由 {@link AeronMessagingService} 与 {@link AeronUnicastService} 引用计数共享。
 *
 * <p>职责：内嵌/外部 Media Driver 与 Aeron 客户端生命周期、两条接收流（RPC 与单播）的订阅、单代理线程上的
 * 发送队列（有界入队、背压重试与投递截止）、发布通道缓存，以及超时扫描回调。 开启 {@code localIpc} 后自寻址消息（目的地=本节点绑定地址）短路走 {@code
 * aeron:ipc} 共享内存通道，帧格式与收发管线不变。
 *
 * <p>替代原 Netty 方案中的：连接池（ChannelPool）、TCP 心跳（HeartbeatHandler，Aeron 驱动的状态报文天然保活）、 协议版本协商（帧内版本字节）。
 *
 * <p>线程模型：{@link #submit(SendTask)} 与 {@link #submitBroadcast(BroadcastTask)}
 * 可任意线程调用；其余状态仅代理线程访问（节流留痕时间戳等少量例外已注明）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class AeronTransport {

  private static final Logger LOGGER = LoggerFactory.getLogger(AeronTransport.class);
  private static final int FRAGMENT_LIMIT = 10;
  private static final String IPC_CHANNEL = "aeron:ipc";

  /** 传输自愈失败时的进程退出码：与虚拟机错误退出码 156（{@code VirtualMachineErrorHandler}）区分，排障时可直接定位到 Aeron 传输层。 */
  private static final int TRANSPORT_EXIT_CODE = 157;

  /** MDC 广播目的地空闲淘汰阈值：超过该时长未被任何广播指向的目的地自动移除（成员退出后回收）。 */
  private static final long BROADCAST_DESTINATION_TTL_NS = TimeUnit.SECONDS.toNanos(60);

  private static final long BROADCAST_DESTINATION_SWEEP_NS = TimeUnit.SECONDS.toNanos(1);

  /** 单播发布通道空闲驱逐阈值：成员下线后其通道不再使用，不驱逐会无限累积（每条独占 term 缓冲） */
  private static final long UNICAST_PUBLICATION_TTL_NS = TimeUnit.SECONDS.toNanos(60);

  private static final long UNICAST_PUBLICATION_SWEEP_NS = TimeUnit.SECONDS.toNanos(1);

  private final MessagingConfig messagingConfig;
  private final AeronMessagingConfig config;
  private final Address bindAddress;
  private final String bindChannel;
  private final String bindEndpoint;
  private final ReentrantLock lifecycleLock = new ReentrantLock();
  private final AtomicInteger refCount = new AtomicInteger();

  private volatile boolean running;

  /** 系统停机中：由 {@link #release()} 在关闭链开始前置位，代理线程此刻的异常终止属正常停机噪音，不触发自愈重建。 {@link #retain()} 成功重启后复位。 */
  private volatile boolean stopping;

  /** 自愈重建单飞标志：代理线程空转反复抛错会反复回调 {@link #onAgentError}，重建在途时静默丢弃后续触发。 */
  private final AtomicBoolean recoveryInFlight = new AtomicBoolean();

  private AeronFrameCrypto crypto;
  private AeronProcessDriverHolder processDriver;

  /** 包私有：测试以真实路径关闭客户端（模拟驱动杀 client）复现代理线程异常链。 */
  Aeron aeron;

  private Subscription messagingSubscription;
  private Subscription unicastSubscription;
  private Subscription ipcMessagingSubscription;
  private Subscription ipcUnicastSubscription;
  private AgentRunner agentRunner;

  /**
   * 发送入队队列（任意业务线程生产 → 代理线程单点消费）。
   *
   * <p>有界（{@link
   * AeronMessagingConfig#getSendQueueCapacity()}）：代理线程停滞（如对端不可达、任务滞留重试至投递截止）时，无界队列会随提交速率无限增长直至内存耗尽；有界将其转化为显式背压拒绝。
   *
   * <p>单消费者约束：仅代理线程消费；停机排空（{@link #failPendingSends}）必须在 {@code
   * agentRunner.close()}（阻塞等待代理线程退出）之后执行。
   */
  private final ManyToOneConcurrentArrayQueue<SendTask> sendQueue;

  /** 广播入队队列，拓扑与容量语义同 {@link #sendQueue}。 */
  private final ManyToOneConcurrentArrayQueue<BroadcastTask> broadcastQueue;

  private long lastBroadcastDropWarnNs; // agent 线程独占：广播超时丢弃的节流留痕时间戳

  private final AtomicLong lastQueueFullWarnNs = new AtomicLong(); // 任意提交线程：入队背压拒绝的节流留痕时间戳
  private final List<Tickable> tickables = new CopyOnWriteArrayList<>();
  private volatile FrameListener messagingListener = (buffer, offset, length) -> {};
  private volatile FrameListener unicastListener = (buffer, offset, length) -> {};

  public AeronTransport(
      final Address bindAddress,
      final MessagingConfig messagingConfig,
      final AeronMessagingConfig config) {
    this.messagingConfig = messagingConfig;
    this.config = config;
    this.bindAddress = bindAddress;
    this.bindEndpoint = endpoint(bindAddress);
    this.bindChannel = "aeron:udp?endpoint=" + bindEndpoint + tuningParams();
    this.sendQueue = new ManyToOneConcurrentArrayQueue<>(config.getSendQueueCapacity());
    this.broadcastQueue = new ManyToOneConcurrentArrayQueue<>(config.getSendQueueCapacity());
  }

  /**
   * 通道 URI 的调优参数段（mtu / so-sndbuf / so-rcvbuf；0 值项跳过、沿用内核与驱动默认）。
   *
   * <p>大报文吞吐对 MTU 高度敏感（消息按 MTU 切片逐数据报收发），接收缓冲不足则丢包触发 NAK 重传—— 两项此前不可配导致所有部署硬吃 Aeron 默认值（基准探针实测该缺口价值
   * 6 倍吞吐）。
   */
  private String tuningParams() {
    final StringBuilder params = new StringBuilder();
    if (config.getMtuLength() > 0) {
      params.append("|mtu=").append(config.getMtuLength());
    }
    if (config.getSocketSendBufferBytes() > 0) {
      params.append("|so-sndbuf=").append(config.getSocketSendBufferBytes());
    }
    if (config.getSocketReceiveBufferBytes() > 0) {
      params.append("|so-rcvbuf=").append(config.getSocketReceiveBufferBytes());
    }
    return params.toString();
  }

  /** 帧监听器（RPC 流）。 */
  interface FrameListener {
    void onFrame(DirectBuffer buffer, int offset, int length);
  }

  /** 周期回调（超时扫描等），在代理线程上执行。 */
  interface Tickable {
    void tick(long nowNs);
  }

  /** 一次待发送的帧：目标发布通道 + 帧字节 + 完成回调（可为 null 表示尽力而为）。 */
  static final class SendTask {
    final String channelUri;
    final int streamId;
    final UnsafeBuffer frame;
    final CompletableFuture<Void> completion;
    final long deadlineNs;

    /** 启用加密后由代理线程填充的密文视图；重试复用同一份密文（同一消息的重复投递）。 */
    UnsafeBuffer wireFrame;

    SendTask(
        final String channelUri,
        final int streamId,
        final byte[] frameBytes,
        final CompletableFuture<Void> completion,
        final long deadlineNs) {
      this.channelUri = channelUri;
      this.streamId = streamId;
      this.frame = new UnsafeBuffer(Objects.requireNonNull(frameBytes));
      this.completion = completion;
      this.deadlineNs = deadlineNs;
    }

    void succeed() {
      if (completion != null) {
        completion.complete(null);
      }
    }

    void fail(final Throwable error) {
      if (completion != null) {
        completion.completeExceptionally(error);
      }
    }
  }

  /**
   * 一次待广播的帧：MDC 多目的地发布（{@code control-mode=manual}），组帧/加密一次、由驱动扇出到全部目的地。
   *
   * <p>替代「逐目的地一条发布通道 + 逐次 offer」的扇出方式：内存从「目的地数 × term」降为单条 term，CPU 从 N 次 offer 降为 1 次。
   */
  static final class BroadcastTask {
    final Set<String> destinationUris;
    final int streamId;
    final UnsafeBuffer frame;
    final CompletableFuture<Void> completion;
    final long deadlineNs;

    /** 启用加密后由代理线程填充的密文视图；重试复用同一份密文。 */
    UnsafeBuffer wireFrame;

    BroadcastTask(
        final Collection<Address> destinations,
        final int streamId,
        final byte[] frameBytes,
        final CompletableFuture<Void> completion,
        final long deadlineNs) {
      final LinkedHashSet<String> uris = new LinkedHashSet<>();
      for (final Address destination : destinations) {
        uris.add("aeron:udp?endpoint=" + endpoint(destination));
      }
      this.destinationUris = Set.copyOf(uris);
      this.streamId = streamId;
      this.frame = new UnsafeBuffer(Objects.requireNonNull(frameBytes));
      this.completion = completion;
      this.deadlineNs = deadlineNs;
    }

    void succeed() {
      if (completion != null) {
        completion.complete(null);
      }
    }

    void fail(final Throwable error) {
      if (completion != null) {
        completion.completeExceptionally(error);
      }
    }
  }

  void setMessagingListener(final FrameListener listener) {
    messagingListener = Objects.requireNonNull(listener);
  }

  void setUnicastListener(final FrameListener listener) {
    unicastListener = Objects.requireNonNull(listener);
  }

  void addTickable(final Tickable tickable) {
    tickables.add(tickable);
  }

  /** 任意线程调用：入队一帧；由代理线程在实际投递成功后完成 future。队列满按背压拒绝。 */
  void submit(final SendTask task) {
    if (!running) {
      task.fail(new IllegalStateException("Aeron transport is not running."));
      return;
    }
    if (!sendQueue.offer(task)) {
      warnQueueFullThrottled(task.channelUri);
      task.fail(new IllegalStateException("发送队列已满(背压): " + task.channelUri));
      return;
    }
    if (!running) {
      // 与停止竞态：failPendingSends 已清排后 offer 进来的任务无人消费，按失败归还调用方
      task.fail(new IllegalStateException("Aeron transport is not running."));
    }
  }

  /** 任意线程调用：入队一次多目的地广播；由代理线程在实际投递成功后完成 future。队列满按背压拒绝。 */
  void submitBroadcast(final BroadcastTask task) {
    if (!running) {
      task.fail(new IllegalStateException("Aeron transport is not running."));
      return;
    }
    if (task.destinationUris.isEmpty()) {
      task.succeed();
      return;
    }
    if (!broadcastQueue.offer(task)) {
      warnQueueFullThrottled(task.destinationUris.toString());
      task.fail(new IllegalStateException("广播队列已满(背压): " + task.destinationUris));
      return;
    }
    if (!running) {
      task.fail(new IllegalStateException("Aeron transport is not running."));
    }
  }

  /** 引用计数 +1；0→1 时启动驱动、客户端、订阅与代理线程。 */
  CompletableFuture<AeronTransport> retain() {
    lifecycleLock.lock();
    try {
      if (running) {
        refCount.incrementAndGet();
        return CompletableFuture.completedFuture(this);
      }
      try {
        startLocked();
      } catch (final Exception error) {
        stopLockedQuietly();
        return CompletableFuture.failedFuture(error);
      }
      running = true;
      stopping = false;
      refCount.set(1);
      return CompletableFuture.completedFuture(this);
    } finally {
      lifecycleLock.unlock();
    }
  }

  /** 引用计数 -1；归零时释放全部资源。 */
  CompletableFuture<Void> release() {
    lifecycleLock.lock();
    try {
      if (!running) {
        return CompletableFuture.completedFuture(null);
      }
      if (refCount.decrementAndGet() > 0) {
        return CompletableFuture.completedFuture(null);
      }
      // 停机标记先于关闭链置位：关闭期间代理线程的异常终止属正常噪音，不触发自愈重建
      stopping = true;
      stopLockedQuietly();
      running = false;
      return CompletableFuture.completedFuture(null);
    } finally {
      lifecycleLock.unlock();
    }
  }

  private void startLocked() {
    // 每传输实例独占驱动：同进程双实例（集群面/业务面）网络收发不共线程，快照复制风暴不影响业务命令路径；
    // 同 JVM 多节点（测试、基准）同样各自驱动互不干扰
    final String dir;
    if (config.isEmbeddedDriver()) {
      processDriver = AeronProcessDriverHolder.exclusive(messagingConfig, config);
      dir = processDriver.aeronDir();
    } else {
      processDriver = null;
      dir = AeronProcessDriverHolder.externalDir(config);
    }

    final Aeron.Context clientContext = new Aeron.Context().aeronDirectoryName(dir);
    if (config.getDriverTimeoutMs() > 0) {
      clientContext.driverTimeoutMs(config.getDriverTimeoutMs());
    }
    // 拦截 Aeron 缺省 errorHandler 对 DriverTimeoutException 的 Runtime.exit(-1): 驱动线程组被长暂停
    // (宿主机休眠唤醒/负载饥饿, 实跑 ~17s)后客户端判驱动死亡, 缺省行为直接杀进程(退出码 -1), 自愈重建
    // 没有执行机会。客户端死亡属可自愈事件: 传输级感知走代理线程异常链(AeronException 升级),
    // 进程退出的唯一出口是重建失败的 ProcessExitWatchdog
    clientContext.errorHandler(error -> LOGGER.error("Aeron 客户端内部异常(conductor 终止或关闭期错误)", error));
    aeron = Aeron.connect(clientContext);
    messagingSubscription = aeron.addSubscription(bindChannel, config.getStreamId());
    unicastSubscription = aeron.addSubscription(bindChannel, config.getUnicastStreamId());
    if (config.isLocalIpcEnabled()) {
      // 自寻址短路接收侧：与 UDP 入订同一代理线程轮询，帧经同一解密/解帧/分发管线
      ipcMessagingSubscription = aeron.addSubscription(IPC_CHANNEL, config.getStreamId());
      ipcUnicastSubscription = aeron.addSubscription(IPC_CHANNEL, config.getUnicastStreamId());
    }

    crypto = null;
    if (config.isCryptoEnabled()) {
      final String senderId =
          config.getCryptoSenderId() != null ? config.getCryptoSenderId() : bindEndpoint;
      crypto = new AeronFrameCrypto(config.getCryptoKeys(), config.getSendCryptoKeyId(), senderId);
      LOGGER.info(
          "Aeron 传输加密已启用: senderId={}, 发送密钥 keyId={}, 接收兼容密钥 {}",
          senderId,
          crypto.sendKeyId(),
          config.getCryptoKeys().keySet());
    }

    final TransportAgent agent = new TransportAgent();
    agentRunner = new AgentRunner(idleStrategy(config), this::onAgentError, null, agent);
    AgentRunner.startOnThread(agentRunner);
    LOGGER.info(
        "Aeron transport started: dir={}, bindChannel={}, stream={}/{}, localIpc={}",
        dir,
        bindChannel,
        config.getStreamId(),
        config.getUnicastStreamId(),
        config.isLocalIpcEnabled());
  }

  /**
   * 关闭链：先摘字段引用再逐项关闭，且每项经 {@link #runBounded(String, Runnable)} 有界等待（详见 {@link
   * AeronMessagingConfig#getShutdownTimeoutMs()}）。
   *
   * <p>顺序约束（单消费者模型）：失败排空入队队列必须在代理线程退出之后执行。正常路径 {@link AgentRunner#close()}
   * 阻塞等待代理线程退出后返回；极端情况下（关闭超时放弃等待，WARN 留痕）代理线程可能仍存活，排空与消费存在并发
   * poll——队列本身线程安全，最坏漏掉极少量任务的失败完成（其调用方按投递截止超时兜住），可接受。
   */
  private void stopLockedQuietly() {
    crypto = null;
    final AgentRunner runner = agentRunner;
    agentRunner = null;
    if (runner != null) {
      runBounded("传输代理线程", runner::close);
    }
    failPendingSends(new IllegalStateException("Aeron transport closed."));
    final Subscription messaging = messagingSubscription;
    messagingSubscription = null;
    if (messaging != null) {
      runBounded("消息流订阅", messaging::close);
    }
    final Subscription unicast = unicastSubscription;
    unicastSubscription = null;
    if (unicast != null) {
      runBounded("单播流订阅", unicast::close);
    }
    final Subscription ipcMessaging = ipcMessagingSubscription;
    ipcMessagingSubscription = null;
    if (ipcMessaging != null) {
      runBounded("IPC 消息流订阅", ipcMessaging::close);
    }
    final Subscription ipcUnicast = ipcUnicastSubscription;
    ipcUnicastSubscription = null;
    if (ipcUnicast != null) {
      runBounded("IPC 单播流订阅", ipcUnicast::close);
    }
    final Aeron client = aeron;
    aeron = null;
    if (client != null) {
      runBounded("Aeron 客户端", client::close);
    }
    final AeronProcessDriverHolder driver = processDriver;
    processDriver = null;
    if (driver != null) {
      runBounded("内嵌 Media Driver", driver::release);
    }
  }

  /**
   * 有界执行单个关闭动作：后台线程执行，等待至多 {@link AeronMessagingConfig#getShutdownTimeoutMs()} 毫秒。
   *
   * <p>这些关闭动作底层多为无限等待实现（agrona 的线程 join 环、驱动目录删除的磁盘 IO），传输半死态下任一卡死即拖死整条停机链——超时后记 WARN
   * 放弃等待继续后续清理，被放弃的关闭在后台线程继续进行（动作持有的是局部引用，与重建/重启后的新实例无字段冲突）。
   */
  private void runBounded(final String what, final Runnable action) {
    final CompletableFuture<Void> completion =
        CompletableFuture.runAsync(
            () -> {
              try {
                action.run();
              } catch (final Throwable error) {
                // 关闭动作自身的异常（如 conductor 已死时 subscription.close 抛 AeronException）不阻断关闭链
                LOGGER.warn("{} 关闭动作异常(忽略, 继续后续清理)", what, error);
              }
            });
    try {
      completion.get(config.getShutdownTimeoutMs(), TimeUnit.MILLISECONDS);
    } catch (final TimeoutException error) {
      LOGGER.warn("{} 关闭超时({}ms), 放弃等待继续清理(后台关闭仍在进行)", what, config.getShutdownTimeoutMs());
    } catch (final ExecutionException error) {
      // 关闭动作的异常已在后台任务内记 WARN, 此处不重复
    } catch (final InterruptedException error) {
      Thread.currentThread().interrupt();
    }
  }

  /** 广播超时丢弃的节流留痕（10s 窗口一次）：completion 无人消费时这是唯一的丢包可观测点。 */
  private void warnBroadcastDropThrottled(final BroadcastTask task, final long nowNs) {
    if (nowNs - lastBroadcastDropWarnNs < TimeUnit.SECONDS.toNanos(10)) {
      return;
    }
    lastBroadcastDropWarnNs = nowNs;
    LOGGER.warn("广播投递超时被丢弃(目的地未连接或持续背压): stream={} 目的地={}", task.streamId, task.destinationUris);
  }

  /** 入队背压拒绝的节流留痕（10s 窗口一次）：代理线程停滞时按提交速率拒绝，不节流会刷爆 WARN。 */
  private void warnQueueFullThrottled(final String destination) {
    final long nowNs = System.nanoTime();
    if (nowNs - lastQueueFullWarnNs.get() < TimeUnit.SECONDS.toNanos(10)) {
      return;
    }
    lastQueueFullWarnNs.set(nowNs);
    LOGGER.warn("发送/广播入队队列已满(背压), 代理线程积压, 最近被拒目的地: {}", destination);
  }

  /**
   * 停机排空入队队列。
   *
   * <p>单消费者约束：入队队列仅允许代理线程消费，本方法从停机线程 poll 的前提是 {@code agentRunner.close()} 已（有界）等待代理线程退出（见 {@link
   * #stopLockedQuietly} 的调用顺序与超时竞态说明），该顺序不可颠倒。
   */
  private void failPendingSends(final Throwable error) {
    SendTask task;
    while ((task = sendQueue.poll()) != null) {
      task.fail(error);
    }
    BroadcastTask broadcast;
    while ((broadcast = broadcastQueue.poll()) != null) {
      broadcast.fail(error);
    }
  }

  /**
   * 代理线程异常汇聚点（{@link AgentRunner} 的异常回调，运行在代理线程上）。
   *
   * <p>agrona 对非 Error 异常只回调本方法后继续 doWork 轮询——典型半死形态：驱动判客户端心跳超时（长 GC、宿主机休眠唤醒）杀掉客户端后，代理线程每轮 poll 抛
   * {@code Aeron client is closed}，进程 gRPC/REST 面活着、集群与业务消息面全瘫。此处触发自愈重建，而非任其空转。 代理线程内部的逐任务/逐流局部
   * catch 已将 {@link AeronException} 升级上抛（吞掉 = 本入口收不到、自愈不触发，2026-12-04 实跑踩坑）；非 Aeron
   * 的单帧/单流异常仍就地降级不杀代理线程。
   *
   * <p>重建经单飞标志幂等：空转期间的重复回调静默丢弃（重建在途）。重建本身异步提交到独立 daemon 线程——不占用将死的代理线程，也避免与并发 {@link #release()}
   * 的关闭链在锁上互相等待。重建窗口内的消息语义等同网络分区：membership gossip 周期重发、raft leader 补日志，协议内建自愈。
   *
   * <p>包私有：测试以同包直调模拟客户端死亡，驱动真实重建链。
   */
  void onAgentError(final Throwable error) {
    if (stopping || !running) {
      LOGGER.error("Aeron 传输代理线程异常终止(系统停机中, 不重建)", error);
      return;
    }
    if (!recoveryInFlight.compareAndSet(false, true)) {
      return;
    }
    LOGGER.error("Aeron 传输代理线程异常, 触发自愈重建: bindChannel={}", bindChannel, error);
    Thread.ofPlatform()
        .daemon()
        .name("aeron-transport-recovery-" + bindEndpoint)
        .start(this::recoverTransport);
  }

  /**
   * 自愈重建：生命周期锁内先全量关闭（复用 {@link #stopLockedQuietly()} 的有界关闭链）再全量重启（复用 {@link #startLocked()}）。
   *
   * <p>同实例重建保留 {@code messagingListener}/{@code unicastListener}（volatile 实例字段）与 service 层 handler
   * 注册表，上层无感；驱动、客户端、订阅、代理线程全部换新。 重建失败即看门狗退出进程（禁兜底：不重试第二次——传输已不可信，继续半死运行比停机更糟）。
   */
  private void recoverTransport() {
    lifecycleLock.lock();
    try {
      // 重建任务排队期间系统可能已开始停机（release 持锁置 stopping），此刻放弃重建
      if (stopping || !running) {
        return;
      }
      try {
        LOGGER.warn("Aeron 传输自愈重建开始: bindChannel={}", bindChannel);
        stopLockedQuietly();
        startLocked();
        LOGGER.info("Aeron 传输自愈重建完成: bindChannel={}", bindChannel);
      } catch (final Throwable error) {
        LOGGER.error(
            "Aeron 传输自愈重建失败, 看门狗退出进程: bindChannel={}, exitCode={}",
            bindChannel,
            TRANSPORT_EXIT_CODE,
            error);
        ProcessExitWatchdog.DEFAULT.exit(
            TRANSPORT_EXIT_CODE,
            "Aeron transport recovery failed: bindChannel=" + bindChannel,
            TimeUnit.SECONDS.toMillis(15));
      } finally {
        recoveryInFlight.set(false);
      }
    } finally {
      lifecycleLock.unlock();
    }
  }

  private static IdleStrategy idleStrategy(final AeronMessagingConfig config) {
    return switch (config.getIdleStrategy()) {
      case "sleeping" -> new SleepingMillisIdleStrategy(1);
      case "yielding" -> new YieldingIdleStrategy();
      case "busy-spin" -> new BusySpinIdleStrategy();
      default -> new BackoffIdleStrategy(1, 1, 1_000, 1_000_000);
    };
  }

  /** 发布通道 URI 缓存：URI 由（地址, term 长度）决定，逐条消息重复拼接属纯浪费 */
  private final Map<Address, Map<Integer, String>> publicationChannelCache =
      new ConcurrentHashMap<>();

  /** 目的地发布通道 URI（每个对端一条独占发布通道，term 长度按流配置）。 */
  String publicationChannel(final Address destination, final int termBufferLength) {
    return publicationChannelCache
        .computeIfAbsent(destination, ignored -> new ConcurrentHashMap<>())
        .computeIfAbsent(
            termBufferLength,
            ignored ->
                isSelfIpc(destination)
                    ? IPC_CHANNEL + "?term-length=" + termBufferLength
                    : "aeron:udp?endpoint="
                        + endpoint(destination)
                        + "|term-length="
                        + termBufferLength
                        + tuningParams());
  }

  /**
   * 本机自寻址判定（目的地=本节点绑定地址）：命中且开启 {@code localIpc} 时短路走共享内存通道， 省去 UDP 内核回环两次网络栈穿越；ipc 通道不携带 mtu/so-buf
   * 等 UDP socket 参数。 绑定地址与目的地主机串不一致时不命中、维持 UDP——miss 只损失优化不损语义。
   */
  private boolean isSelfIpc(final Address destination) {
    return config.isLocalIpcEnabled() && bindAddress.equals(destination);
  }

  private static String endpoint(final Address address) {
    final String host = address.host();
    return host.contains(":") ? "[" + host + "]:" + address.port() : host + ":" + address.port();
  }

  /** 启用加密时返回该任务的密文视图（首个投递轮次加密一次，重试复用）；未启用时原样返回明文帧。 */
  private UnsafeBuffer wireFrame(final SendTask task) {
    if (crypto == null) {
      return task.frame;
    }
    if (task.wireFrame == null) {
      // 包裹任务自持的新密文数组(重试复用): 修复共享暂存区在重试窗口被其他帧加密覆写导致的 AEAD 认证失败
      task.wireFrame = new UnsafeBuffer(crypto.encrypt(task.frame, task.frame.capacity()));
    }
    return task.wireFrame;
  }

  /** 广播任务同语义的密文视图：一次加密、扇出复用。 */
  private UnsafeBuffer wireFrame(final BroadcastTask task) {
    if (crypto == null) {
      return task.frame;
    }
    if (task.wireFrame == null) {
      // 包裹任务自持的新密文数组(重试复用): 修复共享暂存区在重试窗口被其他帧加密覆写导致的 AEAD 认证失败
      task.wireFrame = new UnsafeBuffer(crypto.encrypt(task.frame, task.frame.capacity()));
    }
    return task.wireFrame;
  }

  /** 接收分派：加密信封先解密（失败即丢弃该帧），明文帧（0x01 版本字节）原样放行以支持滚动升级。 */
  private void dispatchFrame(
      final FrameListener listener, final DirectBuffer buffer, final int offset, final int length) {
    if (crypto != null && AeronFrameCrypto.isEncryptedFrame(buffer, offset)) {
      final UnsafeBuffer plain = crypto.decrypt(buffer, offset, length);
      if (plain == null) {
        return;
      }
      listener.onFrame(plain, 0, plain.capacity());
      return;
    }
    listener.onFrame(buffer, offset, length);
  }

  /** 代理线程主体：发送队列 → 广播队列 → 两条接收流 → 目的地淘汰 → 超时扫描。 */
  private final class TransportAgent implements Agent {
    private final ArrayDeque<SendTask> pending = new ArrayDeque<>();
    private final ArrayDeque<BroadcastTask> pendingBroadcasts = new ArrayDeque<>();
    private final HashMap<String, ExclusivePublication> publications = new HashMap<>();
    private final HashMap<Integer, ExclusivePublication> broadcastPublications = new HashMap<>();

    /** streamId → (目的地通道 URI → 最近使用 nanoTime)；代理线程访问。 */
    private final HashMap<Integer, HashMap<String, Long>> broadcastDestinations = new HashMap<>();

    /** 单播通道 URI → 最近使用 nanoTime；代理线程访问 */
    private final HashMap<String, Long> publicationLastUseNs = new HashMap<>();

    private long lastDestinationSweepNs;
    private long lastPublicationSweepNs;
    private final FragmentAssembler messagingAssembler =
        new FragmentAssembler(
            (buffer, offset, length, header) ->
                dispatchFrame(messagingListener, buffer, offset, length));
    private final FragmentAssembler unicastAssembler =
        new FragmentAssembler(
            (buffer, offset, length, header) ->
                dispatchFrame(unicastListener, buffer, offset, length));

    // IPC 入流必须各持独立重组器：FragmentAssembler 的重组缓冲按 sessionId 键控，
    // UDP 与 IPC 两条入流的会话号空间独立，共享实例在会话号撞车且分片在途时会串包
    private final FragmentAssembler ipcMessagingAssembler =
        new FragmentAssembler(
            (buffer, offset, length, header) ->
                dispatchFrame(messagingListener, buffer, offset, length));
    private final FragmentAssembler ipcUnicastAssembler =
        new FragmentAssembler(
            (buffer, offset, length, header) ->
                dispatchFrame(unicastListener, buffer, offset, length));

    @Override
    public String roleName() {
      return "orcheng-aeron-transport";
    }

    @Override
    public int doWork() {
      int work = 0;
      work += drainSendQueue();
      work += drainBroadcasts();
      work += pollInbound(messagingSubscription, messagingAssembler, "RPC 流");
      work += pollInbound(unicastSubscription, unicastAssembler, "单播流");
      work += pollInbound(ipcMessagingSubscription, ipcMessagingAssembler, "RPC IPC 流");
      work += pollInbound(ipcUnicastSubscription, ipcUnicastAssembler, "单播 IPC 流");
      sweepIdleBroadcastDestinations(System.nanoTime());
      sweepIdlePublications(System.nanoTime());
      final long nowNs = System.nanoTime();
      for (final Tickable tickable : tickables) {
        try {
          tickable.tick(nowNs);
        } catch (final Exception error) {
          LOGGER.error("超时扫描回调失败: {}", tickable, error);
        }
      }
      return work;
    }

    /**
     * 单条入流轮询（订阅可为 null=本机 IPC 未启用）；单流异常只损失该轮该流，不允许杀死代理线程。
     *
     * <p>例外：{@link AeronException}（客户端/驱动级死亡，conductor {@code ensureActive}
     * 抛出）必须上抛——它意味着整个传输不可用而非单流问题， 吞掉会掩盖半死态（AgentRunner 异常处理器收不到、自愈不触发）。上抛后被 {@code onAgentError}
     * 捕获触发重建。
     */
    private int pollInbound(
        final Subscription subscription, final FragmentAssembler assembler, final String stream) {
      if (subscription == null) {
        return 0;
      }
      try {
        return subscription.poll(assembler, FRAGMENT_LIMIT);
      } catch (final AeronException error) {
        throw error;
      } catch (final Exception error) {
        LOGGER.error("{}接收失败", stream, error);
        return 0;
      }
    }

    @Override
    public void onClose() {
      for (final ExclusivePublication publication : publications.values()) {
        publication.close();
      }
      publications.clear();
      publicationLastUseNs.clear();
      for (final ExclusivePublication publication : broadcastPublications.values()) {
        publication.close();
      }
      broadcastPublications.clear();
      broadcastDestinations.clear();
      final Throwable error = new IllegalStateException("Aeron transport closed.");
      pending.forEach(task -> task.fail(error));
      pendingBroadcasts.forEach(task -> task.fail(error));
    }

    private int drainSendQueue() {
      int offered = 0;
      SendTask task;
      while ((task = sendQueue.poll()) != null) {
        pending.add(task);
      }
      final long nowNs = System.nanoTime();
      for (final Iterator<SendTask> it = pending.iterator(); it.hasNext(); ) {
        final SendTask current = it.next();
        if (nowNs >= current.deadlineNs) {
          it.remove();
          if (current.completion == null) {
            // 尽力而为任务无完成回调可通知, 超时丢弃必须留痕
            LOGGER.warn("尽力而为帧投递超时被丢弃(发布通道未连接或持续背压): {}", current.channelUri);
          }
          current.fail(new ConnectException("投递超时(发布通道未连接或持续背压): " + current.channelUri));
          continue;
        }
        final ExclusivePublication publication;
        try {
          publication = publication(current);
        } catch (final AeronException error) {
          // 客户端级死亡(ensureActive): 升级为代理线程异常触发自愈重建, 停留在 pending 的任务由 onClose 统一失败
          throw error;
        } catch (final Exception error) {
          it.remove();
          current.fail(error);
          continue;
        }
        if (publication == null) {
          continue;
        }
        final UnsafeBuffer wire;
        try {
          wire = wireFrame(current);
        } catch (final Exception error) {
          // 加密失败只失败该帧, 不允许杀死代理线程
          it.remove();
          current.fail(error);
          continue;
        }
        final long result;
        try {
          result = publication.offer(wire, 0, wire.capacity());
        } catch (final AeronException error) {
          // 客户端级死亡(ensureActive): 升级为代理线程异常触发自愈重建, 停留在 pending 的任务由 onClose 统一失败
          throw error;
        } catch (final Exception error) {
          // 单帧非法(如超长)只失败该帧, 不允许杀死代理线程
          it.remove();
          current.fail(error);
          continue;
        }
        if (result > 0) {
          it.remove();
          current.succeed();
          offered++;
        } else if (result == Publication.MAX_POSITION_EXCEEDED) {
          it.remove();
          current.fail(new ConnectException("发布通道位置耗尽: " + current.channelUri));
        }
        // 其余负值（未连接/背压/管理动作）保留待下轮重试
      }
      return offered;
    }

    private ExclusivePublication publication(final SendTask task) {
      ExclusivePublication publication = publications.get(task.channelUri);
      if (publication != null && !publication.isClosed()) {
        publicationLastUseNs.put(task.channelUri, System.nanoTime());
        return publication;
      }
      if (publication != null) {
        publication.close();
      }
      publication = aeron.addExclusivePublication(task.channelUri, task.streamId);
      // 按需重建与空闲驱逐同属常态循环, 不刷 INFO
      LOGGER.debug(
          "发布通道已创建: {} termLength={} maxMessageLength={}",
          task.channelUri,
          publication.termBufferLength(),
          publication.maxMessageLength());
      publications.put(task.channelUri, publication);
      publicationLastUseNs.put(task.channelUri, System.nanoTime());
      return publication;
    }

    private int drainBroadcasts() {
      int offered = 0;
      BroadcastTask task;
      while ((task = broadcastQueue.poll()) != null) {
        pendingBroadcasts.add(task);
      }
      final long nowNs = System.nanoTime();
      for (final Iterator<BroadcastTask> it = pendingBroadcasts.iterator(); it.hasNext(); ) {
        final BroadcastTask current = it.next();
        if (nowNs >= current.deadlineNs) {
          it.remove();
          if (current.completion == null) {
            // 尽力而为任务无完成回调可通知, 超时丢弃必须留痕
            LOGGER.warn("尽力而为广播投递超时被丢弃(目的地未连接或持续背压): {}", current.destinationUris);
          } else {
            // completion 无人消费（事件广播不持有 future），不节流会在断连态按广播频率刷 WARN
            warnBroadcastDropThrottled(current, nowNs);
          }
          current.fail(new ConnectException("广播投递超时(目的地未连接或持续背压): " + current.destinationUris));
          continue;
        }
        final ExclusivePublication publication;
        try {
          publication = broadcastPublication(current.streamId);
          ensureBroadcastDestinations(
              publication, current.streamId, current.destinationUris, nowNs);
        } catch (final AeronException error) {
          // 客户端级死亡(ensureActive): 升级为代理线程异常触发自愈重建, 停留在 pending 的任务由 onClose 统一失败
          throw error;
        } catch (final Exception error) {
          it.remove();
          current.fail(error);
          continue;
        }
        final UnsafeBuffer wire;
        try {
          wire = wireFrame(current);
        } catch (final Exception error) {
          it.remove();
          current.fail(error);
          continue;
        }
        final long result;
        try {
          result = publication.offer(wire, 0, wire.capacity());
        } catch (final AeronException error) {
          // 客户端级死亡(ensureActive): 升级为代理线程异常触发自愈重建, 停留在 pending 的任务由 onClose 统一失败
          throw error;
        } catch (final Exception error) {
          it.remove();
          current.fail(error);
          continue;
        }
        if (result > 0) {
          it.remove();
          current.succeed();
          offered++;
        } else if (result == Publication.MAX_POSITION_EXCEEDED) {
          it.remove();
          current.fail(new ConnectException("广播发布通道位置耗尽: stream=" + current.streamId));
        }
        // 其余负值（目的地尚在接入/背压/管理动作）保留待下轮重试
      }
      return offered;
    }

    /** MDC 手动控制模式的广播发布通道：每个流一条，目的地通过 asyncAddDestination 动态挂载。 */
    private ExclusivePublication broadcastPublication(final int streamId) {
      ExclusivePublication publication = broadcastPublications.get(streamId);
      if (publication != null && !publication.isClosed()) {
        return publication;
      }
      if (publication != null) {
        publication.close();
      }
      final int termLength =
          streamId == config.getStreamId()
              ? config.getTermBufferLength()
              : config.getUnicastTermBufferLength();
      // MDC 多目的地通道走组播流控族(DriverConductor 判定 isMultiDestination): fc=max 取最快接收者推进,
      // 慢接收者不阻塞广播(掉队由 NAK 重传在 term 窗口内自行追赶), 与事件广播的尽力而为语义一致
      final String uri =
          "aeron:udp?control-mode=manual"
              + "|term-length="
              + termLength
              + "|fc=max"
              + tuningParams();
      publication = aeron.addExclusivePublication(uri, streamId);
      LOGGER.info(
          "MDC 广播发布通道已创建: stream={} termLength={} maxMessageLength={}",
          streamId,
          publication.termBufferLength(),
          publication.maxMessageLength());
      broadcastPublications.put(streamId, publication);
      return publication;
    }

    private void ensureBroadcastDestinations(
        final ExclusivePublication publication,
        final int streamId,
        final Set<String> destinationUris,
        final long nowNs) {
      final HashMap<String, Long> destinations =
          broadcastDestinations.computeIfAbsent(streamId, ignored -> new HashMap<>());
      for (final String uri : destinationUris) {
        if (destinations.put(uri, nowNs) == null) {
          publication.asyncAddDestination(uri);
          LOGGER.debug("MDC 广播目的地已添加: {}", uri);
        }
      }
    }

    private void sweepIdleBroadcastDestinations(final long nowNs) {
      if (nowNs - lastDestinationSweepNs < BROADCAST_DESTINATION_SWEEP_NS
          || broadcastDestinations.isEmpty()) {
        return;
      }
      lastDestinationSweepNs = nowNs;
      broadcastDestinations.forEach(
          (streamId, destinations) -> {
            final ExclusivePublication publication = broadcastPublications.get(streamId);
            destinations
                .entrySet()
                .removeIf(
                    entry -> {
                      if (nowNs - entry.getValue() >= BROADCAST_DESTINATION_TTL_NS) {
                        if (publication != null) {
                          publication.asyncRemoveDestination(entry.getKey());
                        }
                        return true;
                      }
                      return false;
                    });
          });
    }

    /** 单播发布通道空闲驱逐：成员下线后其通道不再使用，按 TTL 回收（后续任务到来时按需重建） */
    private void sweepIdlePublications(final long nowNs) {
      if (nowNs - lastPublicationSweepNs < UNICAST_PUBLICATION_SWEEP_NS || publications.isEmpty()) {
        return;
      }
      lastPublicationSweepNs = nowNs;
      final Iterator<java.util.Map.Entry<String, ExclusivePublication>> it =
          publications.entrySet().iterator();
      while (it.hasNext()) {
        final java.util.Map.Entry<String, ExclusivePublication> entry = it.next();
        final long lastUseNs = publicationLastUseNs.getOrDefault(entry.getKey(), nowNs);
        if (nowNs - lastUseNs >= UNICAST_PUBLICATION_TTL_NS) {
          it.remove();
          publicationLastUseNs.remove(entry.getKey());
          entry.getValue().close();
          // 常态资源治理（空闲 TTL 回收 term buffer 内存, 任务到来按需重建）, 不刷 INFO
          LOGGER.debug("空闲单播发布通道已驱逐: {}", entry.getKey());
        }
      }
    }
  }
}
