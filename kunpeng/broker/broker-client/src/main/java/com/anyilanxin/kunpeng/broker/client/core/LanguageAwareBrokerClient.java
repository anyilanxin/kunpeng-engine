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
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.broker.client.core;

import com.anyilanxin.kunpeng.cluster.config.BrokerTopologyManager;
import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import com.anyilanxin.kunpeng.protocol.common.api.RequestRecordValue;
import com.anyilanxin.kunpeng.protocol.common.api.ResponseRecordValue;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * 请求语言盖章装饰器：网关各面（gRPC/REST）在各自 {@code BusinessCommandClient} 构造点包一层，发送前把当前请求语言（由 resolver
 * 在调用线程解析，gRPC 取 Context、REST 取请求线程 holder）盖进 {@link BrokerRequest}，随传输帧信封携带。
 *
 * <p>优先级：请求已显式设置语言（非 UNSET）不覆盖；resolver 返回 null/UNSET（非请求作用域或未携带头）不盖章——此时按 UNSET
 * 编码，消费端走集群兜底语言。内嵌形态下 gRPC 与 REST 面各包各的装饰器、共用同一底层实例，互不串扰。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class LanguageAwareBrokerClient implements BrokerClient {
  private final BrokerClient delegate;
  private final Supplier<LanguageType> languageResolver;

  public LanguageAwareBrokerClient(
      final BrokerClient delegate, final Supplier<LanguageType> languageResolver) {
    this.delegate = delegate;
    this.languageResolver = languageResolver;
  }

  @Override
  public void close() {
    delegate.close();
  }

  @Override
  public void subscribeJobAvailableNotification(
      final String topic, final Consumer<String> handler) {
    delegate.subscribeJobAvailableNotification(topic, handler);
  }

  @Override
  public BrokerTopologyManager getTopologyManager() {
    return delegate.getTopologyManager();
  }

  @Override
  public <Request extends RequestRecordValue, Response extends ResponseRecordValue>
      CompletableFuture<BrokerResponse<Response>> sendRequest(
          final BrokerRequest<Request> request) {
    stamp(request);
    return delegate.sendRequest(request);
  }

  @Override
  public <Request extends RequestRecordValue, Response extends ResponseRecordValue>
      CompletableFuture<BrokerResponse<Response>> sendRequest(
          final BrokerRequest<Request> request, final Duration requestTimeout) {
    stamp(request);
    return delegate.sendRequest(request, requestTimeout);
  }

  @Override
  public <Request extends RequestRecordValue, Response extends ResponseRecordValue>
      CompletableFuture<BrokerResponse<Response>> sendRequestWithRetry(
          final BrokerRequest<Request> request) {
    stamp(request);
    return delegate.sendRequestWithRetry(request);
  }

  @Override
  public <Request extends RequestRecordValue, Response extends ResponseRecordValue>
      CompletableFuture<BrokerResponse<Response>> sendRequestWithRetry(
          final BrokerRequest<Request> request, final Duration requestTimeout) {
    stamp(request);
    return delegate.sendRequestWithRetry(request, requestTimeout);
  }

  private void stamp(final BrokerRequest<?> request) {
    if (request.language() != LanguageType.UNSET) {
      return;
    }
    final LanguageType current = languageResolver.get();
    if (current != null && current != LanguageType.UNSET) {
      request.setLanguage(current);
    }
  }
}
