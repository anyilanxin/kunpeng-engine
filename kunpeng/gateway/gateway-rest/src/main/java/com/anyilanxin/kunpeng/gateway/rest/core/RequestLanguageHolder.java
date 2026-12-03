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

import com.anyilanxin.kunpeng.protocol.common.LanguageType;

/**
 * REST 请求语言线程持有器：{@link LanguageWebFilter} 在请求处理前解析头写入、处理结束（finally）清除， {@code
 * LanguageAwareBrokerClient} 装饰器经 {@code current()} 在同一请求线程上读取。
 *
 * <p><b>线程亲和约束（显式登记）</b>：REST 服务构造命令必须保持在请求线程上同步执行（现状全部如此：控制器方法 → service 构造请求 → typed client →
 * broker 提交 同线程完成）。未来在请求语言消费点之前引入异步边界时，语言将 退化为 UNSET 走集群兜底语言——新增异步边界须同步评估本约束。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class RequestLanguageHolder {
  private static final ThreadLocal<LanguageType> CURRENT = new ThreadLocal<>();

  private RequestLanguageHolder() {}

  /** 请求线程写入（filter 专用）；null 视为 UNSET */
  static void set(final LanguageType language) {
    CURRENT.set(language == null ? LanguageType.UNSET : language);
  }

  /** 请求线程清除（filter finally 专用，防线程复用串值） */
  static void clear() {
    CURRENT.remove();
  }

  /**
   * @return 当前请求线程的请求语言；非请求作用域或未携带头时为 {@link LanguageType#UNSET}
   */
  public static LanguageType current() {
    final LanguageType value = CURRENT.get();
    return value == null ? LanguageType.UNSET : value;
  }
}
