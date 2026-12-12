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
package com.anyilanxin.orcheng.engine.query.business.definition;

import com.anyilanxin.orcheng.engine.query.PagedResult;
import java.util.List;
import java.util.Map;

/**
 * 流程元素分页查询响应（nextCursor 为 null 表示翻尽；元素来自解析树快照，无写路径）。
 *
 * @param rows 当前页元素行
 * @param nextCursor cursor：下一页起点（上一页最后一条元素 id，字典序），翻尽为 null
 * @author zxuanhong
 * @since 2026.12.0
 */
public record ProcessElementPageVo(List<Row> rows, String nextCursor) implements PagedResult {

  /**
   * 元素行（元素静态信息，含子流程内嵌套元素与边界事件）。
   *
   * @param elementId 元素 id（BPMN 模型内唯一）
   * @param name 元素名称
   * @param elementType 元素类型（BPMN 类型名）
   * @param documentation 元素文档说明
   * @param properties 扩展属性（orcheng:properties）
   */
  public record Row(
      String elementId,
      String name,
      String elementType,
      String documentation,
      Map<String, String> properties) {}
}
