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
package com.anyilanxin.kunpeng.client;

import com.anyilanxin.kunpeng.protocol.common.LanguageConstant;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientCall.Listener;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;

/**
 * 请求语言头拦截器（channel 级）：{@link KunpengClientBuilderImpl#language} 设置后挂在 channel 上，本客户端发出的每个 gRPC
 * 调用自动附着 {@code x-kunpeng-language} 头（值=语言 tag），网关转写进命令元数据随日志流转——全部命令与未来命令零改动覆盖。
 *
 * <p>语言是构建期全局静态配置（非按调用解析），一次接线即够；与按命令发送线程解析的授权头（{@link AuthorizationHeaders}）互补。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
final class LanguageHeaderInterceptor implements ClientInterceptor {
  private static final Metadata.Key<String> LANGUAGE_HEADER =
      Metadata.Key.of(LanguageConstant.X_KUNPENG_LANGUAGE, Metadata.ASCII_STRING_MARSHALLER);

  private final String tag;

  LanguageHeaderInterceptor(final String tag) {
    this.tag = tag;
  }

  @Override
  public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(
      final MethodDescriptor<ReqT, RespT> method,
      final CallOptions callOptions,
      final Channel next) {
    return new ForwardingClientCall.SimpleForwardingClientCall<ReqT, RespT>(
        next.newCall(method, callOptions)) {
      @Override
      public void start(final Listener<RespT> responseListener, final Metadata headers) {
        headers.put(LANGUAGE_HEADER, tag);
        super.start(responseListener, headers);
      }
    };
  }
}
