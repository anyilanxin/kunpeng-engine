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
package com.anyilanxin.kunpeng.engine.query;

/**
 * 分页查询页大小契约：0 取默认（请求方可缺省），负数或超上限抛 {@link IllegalArgumentException}（信封回包 400，禁兜底）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class QueryLimits {

  /** 页大小缺省值 */
  public static final int DEFAULT_LIMIT = 50;

  /** 页大小上限 */
  public static final int MAX_LIMIT = 200;

  private QueryLimits() {}

  /** 页大小归一：0 → 默认；&lt;0 或 &gt; 上限抛 IllegalArgumentException */
  public static int normalize(final int limit) {
    if (limit < 0) {
      throw new IllegalArgumentException("limit 非法: " + limit);
    }
    if (limit > MAX_LIMIT) {
      throw new IllegalArgumentException("limit 超上限 " + MAX_LIMIT + ": " + limit);
    }
    return limit == 0 ? DEFAULT_LIMIT : limit;
  }
}
