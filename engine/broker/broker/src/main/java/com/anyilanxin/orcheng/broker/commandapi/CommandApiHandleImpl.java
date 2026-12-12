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
package com.anyilanxin.orcheng.broker.commandapi;

import com.anyilanxin.orcheng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.orcheng.broker.BrokerLoggers;
import com.anyilanxin.orcheng.broker.client.business.TopicUtils;
import com.anyilanxin.orcheng.broker.client.business.commandapi.CommandApiHandle;
import com.anyilanxin.orcheng.broker.client.core.ApiRequestReader;
import com.anyilanxin.orcheng.broker.client.core.ApiRequestReaderImpl;
import com.anyilanxin.orcheng.broker.client.core.ApiResponseWriterImpl;
import com.anyilanxin.orcheng.broker.client.core.BrokerResponseCodes;
import com.anyilanxin.orcheng.broker.client.core.BrokerResponseWriter;
import com.anyilanxin.orcheng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.orcheng.cluster.cluster.messaging.MessagingService;
import com.anyilanxin.orcheng.eventlog.AppendEntry;
import com.anyilanxin.orcheng.eventlog.AppendResult;
import com.anyilanxin.orcheng.eventlog.AppendResult.RejectionReason;
import com.anyilanxin.orcheng.eventlog.EventLogWriter;
import com.anyilanxin.orcheng.eventlog.WriteContext;
import com.anyilanxin.orcheng.protocol.business.ValueLifeCycle;
import com.anyilanxin.orcheng.protocol.business.ValueType;
import com.anyilanxin.orcheng.protocol.business.impl.RecordMetadata;
import com.anyilanxin.orcheng.protocol.business.impl.eventlog.RecordAppendEntryFactory;
import com.anyilanxin.orcheng.protocol.business.impl.record.DefaultRecordValueMapper;
import com.anyilanxin.orcheng.protocol.business.record.RecordType;
import com.anyilanxin.orcheng.protocol.business.record.RecordValueMapper;
import com.anyilanxin.orcheng.protocol.business.record.commandapi.CommandApiValueLifeCycle;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.protocol.common.VersionInfo;
import com.anyilanxin.orcheng.utils.CloseableSilently;
import com.anyilanxin.orcheng.utils.VersionUtil;
import java.util.concurrent.CompletableFuture;
import java.util.function.LongSupplier;
import org.agrona.MutableDirectBuffer;
import org.agrona.collections.Hashing;
import org.agrona.collections.Int2ObjectHashMap;
import org.agrona.collections.IntHashSet;
import org.agrona.collections.Long2ObjectHashMap;
import org.agrona.concurrent.IdGenerator;
import org.agrona.concurrent.UnsafeBuffer;
import org.slf4j.Logger;

/**
 * 业务面命令 API 处理句柄默认实现：注册命令处理器并静默关闭。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class CommandApiHandleImpl implements CommandApiHandle, CloseableSilently {
  private static final String ERROR_MSG_MISSING_PARTITON_MAP =
      "Node already unsubscribed from partition %d, this can only happen when atomix does not cleanly remove its handlers.";

  private final MessagingService messagingService;
  private boolean isDiskSpaceAvailable = true;
  private final ConcurrencyControl actor;
  private final Int2ObjectHashMap<Long2ObjectHashMap<PartitionRequest>> partitionsRequestMap;
  // sink 滞后背压闸门（每分区一个；配置禁用或未创建时无条目=闸门不存在）
  private final Int2ObjectHashMap<SinkBackpressureGate> backpressureGates =
      new Int2ObjectHashMap<>();
  // leader 转移窗口中的分区：新命令一律回 NOT_LEADER。与处理器登记同生命周期，退位即清除
  private final IntHashSet leadershipTransferringPartitions = new IntHashSet();
  private final IdGenerator idGenerator;
  private static final Logger LOG = BrokerLoggers.CLUSTER_BUSINESS;
  private final RecordValueMapper valueMapper;
  // Parsed once at construction — VersionUtil.getVersion() is a stable string set at build time.
  private final VersionInfo brokerVersion;
  // Pooled per-call helpers — safe because handleRequest runs inside actor.run(...) (single
  // threaded), and the reader's data buffer is fully consumed by logStreamWriter.tryWrite before
  // the actor task returns.
  private final ApiRequestReaderImpl reusableRequestReader = new ApiRequestReaderImpl();
  private final UnsafeBuffer reusableRequestBuffer = new UnsafeBuffer(0, 0);
  // Pooled response-side helpers — safe for the same reason (sendResponse runs on the same actor).
  // Only the byte[] returned to the client future is allocated fresh per call.
  private final ApiResponseWriterImpl reusableResponseWriter = new ApiResponseWriterImpl();
  private final UnsafeBuffer reusableResponseDataBuffer = new UnsafeBuffer(0, 0);
  private byte[] reusableResponseDataBytes = new byte[0];

  public CommandApiHandleImpl(
      final MessagingService messagingService,
      final IdGenerator idGenerator,
      final ConcurrencyControl actor) {
    this.messagingService = messagingService;
    this.actor = actor;
    this.idGenerator = idGenerator;
    partitionsRequestMap = new Int2ObjectHashMap<>(2000, Hashing.DEFAULT_LOAD_FACTOR);
    valueMapper = DefaultRecordValueMapper.getInstance();
    brokerVersion = VersionInfo.parse(VersionUtil.getVersion());
  }

  @Override
  public void close() {
    // 先失败在途请求：注销处理器后响应无法送回，立即失败避免调用方悬挂到超时
    for (final int partitionId : partitionsRequestMap.keySet().toArray(new Integer[0])) {
      final var requestMap = partitionsRequestMap.get(partitionId);
      if (requestMap != null) {
        requestMap
            .values()
            .forEach(
                request ->
                    request
                        .responseFuture()
                        .completeExceptionally(
                            new IllegalStateException("Command API handle closed")));
      }
      removePartition(partitionId);
    }
  }

  private void removePartition(final int partitionId) {
    removeRequestHandlers(partitionId);
    backpressureGates.remove(partitionId);
    final var requestMap = partitionsRequestMap.remove(partitionId);
    if (requestMap != null) {
      requestMap.clear();
    }
  }

  /** 注销分区的命令处理器：该分区在本节点的任期到此为止。 */
  private void removeRequestHandlers(final int partitionId) {
    // 转移标记与处理器登记同生命周期：退位即清除，不会留给下一任期
    leadershipTransferringPartitions.remove(partitionId);
    final var topicName =
        TopicUtils.getTopicName(RecordType.COMMAND_API.value(), String.valueOf(partitionId));
    LOG.info("Unsubscribe from topic {}", topicName);
    messagingService.unregisterHandler(topicName);
  }

  private void addRequestHandlers(
      final RaftPartitionResources partitionResources, final EventLogWriter logStreamWriter) {
    final int partitionId = partitionResources.getPartitionId().id();
    final var topicName =
        TopicUtils.getTopicName(RecordType.COMMAND_API.value(), String.valueOf(partitionId));
    LOG.info("subscribe from topic {}", topicName);
    messagingService.registerHandler(
        topicName,
        (sender, request) -> handleRequest(request, partitionResources, logStreamWriter));
  }

  void registerHandlers(
      final RaftPartitionResources partitionResources,
      final EventLogWriter logStreamWriter,
      final SinkBackpressureGate backpressureGate) {
    actor.run(
        () -> {
          partitionsRequestMap.computeIfAbsent(
              partitionResources.getPartitionId().id(), _ -> new Long2ObjectHashMap<>());
          if (backpressureGate == null) {
            backpressureGates.remove(partitionResources.getPartitionId().id());
          } else {
            backpressureGates.put(partitionResources.getPartitionId().id(), backpressureGate);
          }
          addRequestHandlers(partitionResources, logStreamWriter);
        });
  }

  /** 绑定分区 sink 最低确认位 supplier（背压闸门信号源，repository 就绪后由 transition 装配） */
  void bindSinkPositionSupplier(final int partitionId, final LongSupplier lowestSinkPosition) {
    actor.run(
        () -> {
          final var gate = backpressureGates.get(partitionId);
          if (gate != null) {
            gate.bindSinkPositionSupplier(lowestSinkPosition);
          }
        });
  }

  private CompletableFuture<byte[]> handleRequest(
      final byte[] requestBytes,
      final RaftPartitionResources partitionResources,
      final EventLogWriter logStreamWriter) {
    final var completableFuture = new CompletableFuture<byte[]>();
    actor.run(
        () -> {
          if (!isDiskSpaceAvailable) {
            completableFuture.completeExceptionally(
                new RuntimeException("Broker is out of disk space"));
            return;
          }
          final long requestId = idGenerator.nextId();
          final var requestMap = partitionsRequestMap.get(partitionResources.getPartitionId().id());
          if (requestMap == null) {
            final var errorMsg =
                String.format(
                    ERROR_MSG_MISSING_PARTITON_MAP, partitionResources.getPartitionId().id());
            LOG.trace(errorMsg);
            completableFuture.completeExceptionally(new IllegalStateException(errorMsg));
            return;
          }

          // 统一响应格式解码
          reusableRequestBuffer.wrap(requestBytes);
          final ApiRequestReaderImpl requestReader = reusableRequestReader;
          requestReader.reset();
          requestReader.wrap(reusableRequestBuffer, 0, reusableRequestBuffer.capacity());

          final var partitionRequest =
              new PartitionRequest(
                  completableFuture, requestReader.requestType(), requestReader.valueType());
          // leader 转移窗口：命令既不进日志也不进请求表，直接回 NOT_LEADER（命令确定没有执行，网关会退避后重新寻址再发）
          if (leadershipTransferringPartitions.contains(partitionResources.getPartitionId().id())) {
            final BrokerResponseWriter<UnifiedRecordValue> response =
                newResponse(null, requestId, partitionResources.getPartitionId().id());
            response.setError(
                BrokerResponseCodes.NOT_LEADER,
                "Partition "
                    + partitionResources.getPartitionId().id()
                    + " is transferring leadership; resend the command to the new leader");
            completableFuture.complete(encodeResponse(partitionRequest, response));
            return;
          }

          requestMap.put(requestId, partitionRequest);

          // sink 滞后背压闸门：只拦业务面 USER_COMMAND 入口（本方法即唯一入口），超限立即回 code=2 失败应答
          final var backpressureGate =
              backpressureGates.get(partitionResources.getPartitionId().id());
          if (backpressureGate != null && !backpressureGate.tryAdmit()) {
            errorResponse(
                BrokerResponseCodes.SINK_BACKPRESSURE,
                "Rejected by sink backpressure gate: sink export backlog reached the configured"
                    + " threshold, retry after the backlog drains",
                partitionResources,
                requestId);
            return;
          }

          // 数据写入日志中
          writeCommand(partitionResources, requestId, logStreamWriter, requestReader);
        });
    return completableFuture;
  }

  private void writeCommand(
      final RaftPartitionResources partitionResources,
      final long requestId,
      final EventLogWriter logStreamWriter,
      final ApiRequestReader requestReader) {

    final AppendEntry appendEntry;
    // 面别编号 → 业务面枚举（与 BusinessBrokerPlane 物化侧同一翻译惯例）
    final ValueType valueType = ValueType.valueOf((short) requestReader.valueType());
    final short lifeCycleValue = (short) requestReader.lifeCycle();
    final ValueLifeCycle lifeCycle =
        ValueLifeCycle.UNKNOWN.value() == lifeCycleValue
            ? ValueLifeCycle.UNKNOWN
            : ValueLifeCycle.fromProtocolValue(valueType, lifeCycleValue);
    final RecordMetadata metadata = new RecordMetadata();
    metadata.requestId(requestId);
    metadata.valueType(valueType);
    metadata.valueLifeCycle(lifeCycle);
    metadata.recordType(RecordType.get((short) requestReader.requestType()));
    metadata.brokerVersion(brokerVersion);
    // 传输帧信封 → 日志信封：统一授权元数据转写，任何命令零改动携带
    if (requestReader.authorizationMetadata() != null) {
      metadata.authorizationMetadata(requestReader.authorizationMetadata());
    }
    // 传输帧信封 → 日志信封：请求语言转写（UNSET 原样携带，消费端走集群兜底语言）
    metadata.language(requestReader.language());
    final long key = requestReader.key();

    final UnifiedRecordValue recordValue = valueMapper.getValue(metadata.getLifeCycle());
    recordValue.wrap(requestReader.data());
    if (key != -1) {
      appendEntry = RecordAppendEntryFactory.of(key, metadata, recordValue);
    } else {
      appendEntry = RecordAppendEntryFactory.of(metadata, recordValue);
    }
    if (logStreamWriter.canAppend(WriteContext.USER_COMMAND, 1, appendEntry.getLength())) {
      final AppendResult result = logStreamWriter.tryAppend(WriteContext.USER_COMMAND, appendEntry);
      if (result instanceof final AppendResult.Rejected rejected) {
        if (rejected.reason() == RejectionReason.FROZEN) {
          // 分区冻结（数据手术窗口；转移窗口的命令在入口就以 NOT_LEADER 回绝，不会走到这里）：解冻后自动恢复的暂时性失败
          errorResponse(
              BrokerResponseCodes.PARTITION_FROZEN,
              "Partition is frozen; resend the command once the partition is resumed",
              partitionResources,
              requestId);
        } else {
          errorResponse(
              BrokerResponseCodes.APPEND_REJECTED,
              "Append of command to the event log was rejected by the log writer",
              partitionResources,
              requestId);
        }
      }
    } else {
      errorResponse(
          BrokerResponseCodes.APPEND_REJECTED,
          "Cannot append command to the event log: in-flight window is exhausted",
          partitionResources,
          requestId);
    }
  }

  /** 写入日志被拒（流控窗口耗尽/事件日志拒绝追加）时立即回失败应答： 走统一响应路径清理请求登记并让调用方拿到明确失败，而非悬挂至超时。 */
  void errorResponse(
      final int code,
      final String message,
      final RaftPartitionResources partitionResources,
      final long requestId) {
    final BrokerResponseWriter<UnifiedRecordValue> response =
        newResponse(null, requestId, partitionResources.getPartitionId().id());
    response.setError(code, message);
    sendResponse(response);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <Response extends UnifiedRecordValue> BrokerResponseWriter<Response> newResponse(
      final CommandApiValueLifeCycle lifeCycle, final long requestId, final int partitionId) {
    // null lifeCycle = 错误响应（无生命状态）：封装层落 UNKNOWN，与旧版 writer 的默认行为一致
    return new BrokerResponseWriter<>(
        requestId,
        partitionId,
        lifeCycle == null ? -1 : lifeCycle.getValueType().getValue(),
        lifeCycle == null ? ValueLifeCycle.UNKNOWN.value() : lifeCycle.value());
  }

  @Override
  public <Response extends UnifiedRecordValue> void sendResponse(
      final BrokerResponseWriter<Response> response) {
    actor.run(
        () -> {
          final int partitionId = response.getPartitionId();
          final long requestId = response.getRequestId();
          final var requestMap = partitionsRequestMap.get(partitionId);
          if (requestMap == null) {
            LOG.warn(
                "Node is no longer leader for partition {}, tried to respond on request with id {}",
                partitionId,
                requestId);
            return;
          }
          final var partitionRequest = requestMap.remove(requestId);
          if (partitionRequest != null) {
            if (LOG.isTraceEnabled()) {
              LOG.trace("Send response to request {}", requestId);
            }
            partitionRequest.responseFuture.complete(encodeResponse(partitionRequest, response));
          } else if (LOG.isTraceEnabled()) {
            LOG.trace("Wasn't able to send response to request {}", requestId);
          }
        });
  }

  /** 把应答编码成统一响应格式（actor 线程上调用：复用编码缓冲区）。应答面别回显请求的面别，调用方据此物化结果。 */
  private byte[] encodeResponse(
      final PartitionRequest partitionRequest,
      final BrokerResponseWriter<? extends UnifiedRecordValue> response) {
    // 统一响应
    final ApiResponseWriterImpl apiResponseWriter = reusableResponseWriter.reset();
    apiResponseWriter.requestType(partitionRequest.requestType);
    apiResponseWriter.valueType(partitionRequest.valueType);
    apiResponseWriter.lifeCycle(response.getLifeCycle());
    // 数据
    if (response.isSuccess()) {
      final UnifiedRecordValue value = response.getResponse();
      final int valueLength = value.getLength();
      if (reusableResponseDataBytes.length < valueLength) {
        reusableResponseDataBytes = new byte[valueLength];
      }
      reusableResponseDataBuffer.wrap(reusableResponseDataBytes, 0, valueLength);
      value.write(reusableResponseDataBuffer, 0);
      apiResponseWriter.data(reusableResponseDataBuffer);
      apiResponseWriter.success();
    } else {
      apiResponseWriter.fail(response.getCode(), response.getMessage());
    }
    // 统一请求格式编码 byte[]
    final MutableDirectBuffer responseDataBuffer =
        new UnsafeBuffer(new byte[apiResponseWriter.getLength()]);
    apiResponseWriter.write(responseDataBuffer, 0);
    return responseDataBuffer.byteArray();
  }

  /** 标记（或清除）分区处于 leader 转移窗口（actor 线程上调用）：窗口内该分区的新命令一律以 {@code NOT_LEADER} 回绝。 */
  void setLeadershipTransferring(final int partitionId, final boolean transferring) {
    if (transferring) {
      leadershipTransferringPartitions.add(partitionId);
    } else {
      leadershipTransferringPartitions.remove(partitionId);
    }
  }

  public void unregisterHandlers(final RaftPartitionResources partitionResources) {
    final int partitionId = partitionResources.getPartitionId().id();
    // 先终止在途请求再注销处理器：应答要经消息处理器送回调用方，顺序反了调用方会悬挂到超时
    failPendingRequests(partitionResources, partitionId);
    removeRequestHandlers(partitionId);
  }

  /**
   * 退位时终止该分区的全部在途请求：这些命令可能已被新 leader 执行，结果未知，立即失败而不是悬挂到调用方超时。 引擎迟到的应答会在 {@link #sendResponse}
   * 里找不到登记而被丢弃，先到的结果生效。
   */
  private void failPendingRequests(
      final RaftPartitionResources partitionResources, final int partitionId) {
    final var requestMap = partitionsRequestMap.get(partitionId);
    if (requestMap == null) {
      return;
    }
    // 先拷贝请求号：errorResponse 会逐个摘除登记，不能边遍历边删
    final Long[] pendingRequestIds = requestMap.keySet().toArray(new Long[0]);
    if (pendingRequestIds.length == 0) {
      return;
    }
    LOG.warn(
        "Failing {} pending request(s) of partition {}: this node is no longer their leader",
        pendingRequestIds.length,
        partitionId);
    for (final long requestId : pendingRequestIds) {
      errorResponse(
          BrokerResponseCodes.LEADER_STEPPED_DOWN,
          "Leader of partition "
              + partitionId
              + " changed before the command was answered; the command may have been applied",
          partitionResources,
          requestId);
    }
  }

  void onDiskSpaceNotAvailable() {
    isDiskSpaceAvailable = false;
    LOG.debug("Broker is out of disk space. All client requests will be rejected");
  }

  void onDiskSpaceAvailable() {
    isDiskSpaceAvailable = true;
  }

  record PartitionRequest(
      CompletableFuture<byte[]> responseFuture, int requestType, int valueType) {}
}
