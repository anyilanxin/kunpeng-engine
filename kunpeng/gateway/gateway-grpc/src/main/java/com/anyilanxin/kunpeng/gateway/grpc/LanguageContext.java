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

import com.anyilanxin.kunpeng.protocol.common.LanguageConstant;
import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import io.grpc.Context;
import io.grpc.Metadata;

/**
 * 请求语言上下文：{@link LanguageServerInterceptor} 把 {@code x-kunpeng-language} 请求头解析成 {@link
 * LanguageType} 写入 gRPC {@link Context}，网关侧经 {@code LanguageAwareBrokerClient} 盖进 broker
 * 请求随传输帧信封携带。
 *
 * <p>头取值须为精确 tag（{@link LanguageType#tag()}）；缺头为 {@link LanguageType#UNSET}（消费端走集群兜底语言）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class LanguageContext {
  /** 请求语言头（客户端 SDK/REST/webapp 四方同名同值） */
  public static final Metadata.Key<String> LANGUAGE_HEADER =
      Metadata.Key.of(LanguageConstant.X_KUNPENG_LANGUAGE, Metadata.ASCII_STRING_MARSHALLER);

  static final Context.Key<LanguageType> LANGUAGE = Context.key("gateway-request-language");

  private LanguageContext() {}

  /**
   * @return 当前调用的请求语言；不在 gRPC 调用作用域或未携带头时为 {@link LanguageType#UNSET}
   */
  public static LanguageType current() {
    final LanguageType value = LANGUAGE.get();
    return value == null ? LanguageType.UNSET : value;
  }
}
