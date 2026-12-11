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
package com.anyilanxin.orcheng.engine.query;

/**
 * 分页响应通用面：分页 Vo 声明 nextCursor 组件即自动实现（record 组件协变覆盖 {@code Object} 返回）， 滚动分页客户端据此推进游标。
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
public interface PagedResult {

  /**
   * 下一页游标（与具体 Vo 的 cursor 组件同型：Long 或 String），null 表示翻尽。
   *
   * @return 游标值
   */
  Object nextCursor();
}
