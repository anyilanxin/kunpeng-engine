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
package com.anyilanxin.kunpeng.gateway.grpc;

import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;

/**
 * 请求语言拦截器：把 {@code x-kunpeng-language} 请求头解析成 {@link LanguageType} 放进调用 {@link Context}。
 *
 * <p>头值非法（不在已知 tag 取值域）以 INVALID_ARGUMENT 直接拒绝该调用（响亮失败，不静默兜底）；缺头为 UNSET。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class LanguageServerInterceptor implements ServerInterceptor {

  @Override
  public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
      final ServerCall<ReqT, RespT> call,
      final Metadata headers,
      final ServerCallHandler<ReqT, RespT> next) {
    final String tag = headers.get(LanguageContext.LANGUAGE_HEADER);
    final LanguageType language;
    if (tag == null || tag.isBlank()) {
      language = LanguageType.UNSET;
    } else {
      try {
        language = LanguageType.fromTag(tag);
      } catch (final IllegalArgumentException e) {
        call.close(Status.INVALID_ARGUMENT.withDescription(e.getMessage()), new Metadata());
        return new ServerCall.Listener<>() {};
      }
    }
    final Context context = Context.current().withValue(LanguageContext.LANGUAGE, language);
    return Contexts.interceptCall(context, call, headers, next);
  }
}
