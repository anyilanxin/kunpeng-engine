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
package com.anyilanxin.orcheng.gateway.grpc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anyilanxin.orcheng.protocol.common.LanguageType;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCall.Listener;
import io.grpc.ServerCallHandler;
import io.grpc.Status;
import io.grpc.Status.Code;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** 请求语言拦截器三态契约：有效头进 Context、非法头 INVALID_ARGUMENT 拒绝、缺头 UNSET。 */
class LanguageServerInterceptorTest {

  private final ServerCall<String, String> call = mock(ServerCall.class);
  private final ServerCallHandler<String, String> next = mock(ServerCallHandler.class);

  /** 拦截器经 Contexts.interceptCall 附着 Context 后调用 next.startCall——在此处读取语言 */
  private final AtomicReference<LanguageType> observed = new AtomicReference<>();

  private final ArgumentCaptor<Status> statusCaptor = ArgumentCaptor.forClass(Status.class);

  @BeforeEach
  void setUp() {
    when(next.startCall(any(), any()))
        .thenAnswer(
            invocation -> {
              observed.set(LanguageContext.current());
              @SuppressWarnings("unchecked")
              final Listener<String> listener = mock(Listener.class);
              return listener;
            });
  }

  @Test
  void shouldPutValidLanguageIntoContext() {
    final Metadata headers = new Metadata();
    headers.put(LanguageContext.LANGUAGE_HEADER, "zh-TW");

    new LanguageServerInterceptor().interceptCall(call, headers, next);

    assertEquals(LanguageType.ZH_TW, observed.get());
    verify(call, never()).close(any(Status.class), any(Metadata.class));
  }

  @Test
  void shouldRejectInvalidLanguageHeader() {
    final Metadata headers = new Metadata();
    headers.put(LanguageContext.LANGUAGE_HEADER, "fr-FR");

    new LanguageServerInterceptor().interceptCall(call, headers, next);

    assertNull(observed.get());
    verify(call).close(statusCaptor.capture(), any(Metadata.class));
    assertEquals(Code.INVALID_ARGUMENT, statusCaptor.getValue().getCode());
    verify(next, never()).startCall(any(), any());
  }

  @Test
  void shouldDefaultToUnsetWhenHeaderAbsent() {
    new LanguageServerInterceptor().interceptCall(call, new Metadata(), next);

    assertEquals(LanguageType.UNSET, observed.get());
    verify(call, never()).close(any(Status.class), any(Metadata.class));
  }
}
