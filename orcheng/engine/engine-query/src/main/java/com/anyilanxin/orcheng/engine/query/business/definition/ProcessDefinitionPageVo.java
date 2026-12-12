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

/**
 * 流程定义分页查询响应。
 *
 * @param rows 当页行（不含 BPMN XML 大字段）
 * @param nextCursor 末行定义 id，还有下一页时非空，否则 null
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessDefinitionPageVo(List<Row> rows, Long nextCursor) implements PagedResult {

  /**
   * 流程定义列表行。
   *
   * @param id 流程定义 id（分页 cursor 载体）
   * @param key 流程定义 key
   * @param name 流程定义名称
   * @param version 版本号
   * @param versionTag 版本标签（无标签为 null）
   * @param tenantId 租户
   * @param deploymentId 部署 id
   * @param historyTimeToTtl 历史数据保留天数（-1 永不清理）
   */
  public record Row(
      long id,
      String key,
      String name,
      int version,
      String versionTag,
      String tenantId,
      long deploymentId,
      int historyTimeToTtl) {}
}
