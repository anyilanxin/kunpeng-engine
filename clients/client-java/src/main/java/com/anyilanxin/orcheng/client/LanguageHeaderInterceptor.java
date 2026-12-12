/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Software distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.orcheng.client;

import com.anyilanxin.orcheng.protocol.common.LanguageConstant;
import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientCall.Listener;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;

/**
 * 请求语言头拦截器（channel 级）：{@link OrchengClientBuilderImpl#language} 设置后挂在 channel 上，本客户端发出的每个 gRPC
 * 调用自动附着 {@code x-orcheng-language} 头（值=语言 tag），网关转写进命令元数据随日志流转——全部命令与未来命令零改动覆盖。
 *
 * <p>语言是构建期全局静态配置（非按调用解析），一次接线即够；与按命令发送线程解析的授权头（{@link AuthorizationHeaders}）互补。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
final class LanguageHeaderInterceptor implements ClientInterceptor {
  private static final Metadata.Key<String> LANGUAGE_HEADER =
      Metadata.Key.of(LanguageConstant.X_ORCHENG_LANGUAGE, Metadata.ASCII_STRING_MARSHALLER);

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
