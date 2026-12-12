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

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * 查询处理器注册表（查询类型 → 处理器）：构造期一次性注入，运行期只读；重复类型注册直接抛（装配错误响亮失败）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class QueryProcessors {

  private final Map<String, QueryProcessor<?>> processorsByType = new HashMap<>();

  public QueryProcessors(final Collection<? extends QueryProcessor<?>> processors) {
    for (final QueryProcessor<?> processor : processors) {
      final QueryProcessor<?> previous = processorsByType.putIfAbsent(processor.type(), processor);
      if (previous != null) {
        throw new IllegalStateException(
            "查询类型重复注册: " + processor.type() + " → " + previous.getClass().getName());
      }
    }
  }

  /** 按类型名取处理器，未注册返回 null（回包 404） */
  public QueryProcessor<?> processorOf(final String type) {
    return processorsByType.get(type);
  }
}
