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
package com.anyilanxin.kunpeng.gateway.rest.core;

import com.anyilanxin.kunpeng.protocol.common.LanguageConstant;
import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * 请求语言 WebFilter：提取 {@code x-kunpeng-language} 请求头解析成 {@link LanguageType} 写入 {@link
 * RequestLanguageHolder}（请求结束 doFinally 清除），供 {@code LanguageAwareBrokerClient} 在同一请求线程上盖章进 broker
 * 请求。
 *
 * <p>头值非法（不在已知 tag 取值域）直接以 400 拒绝该请求（响亮失败，不静默兜底）；缺头写入 UNSET。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Component
public final class LanguageWebFilter implements WebFilter {

  @Override
  public Mono<Void> filter(final ServerWebExchange exchange, final WebFilterChain chain) {
    final String tag =
        exchange.getRequest().getHeaders().getFirst(LanguageConstant.X_KUNPENG_LANGUAGE);
    final LanguageType language;
    if (tag == null || tag.isBlank()) {
      language = LanguageType.UNSET;
    } else {
      try {
        language = LanguageType.fromTag(tag);
      } catch (final IllegalArgumentException e) {
        exchange.getResponse().setStatusCode(HttpStatus.BAD_REQUEST);
        return Mono.empty();
      }
    }
    RequestLanguageHolder.set(language);
    try {
      // Netty 事件循环与 channel 线程亲和：终态信号回到本请求线程，doFinally 即本线程清除
      return chain.filter(exchange).doFinally(ignored -> RequestLanguageHolder.clear());
    } catch (final RuntimeException e) {
      RequestLanguageHolder.clear();
      throw e;
    }
  }
}
