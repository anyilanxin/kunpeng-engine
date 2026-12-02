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
package com.anyilanxin.kunpeng.engine.query.business.instance;

import java.util.List;

/**
 * 流程实例分页查询响应。
 *
 * @param rows 当页行
 * @param nextCursor 末行实例 id，还有下一页时非空，否则 null
 * @author zxuanhong
 * @since 2026.9.0
 */
public record ProcessInstancePageVo(List<Row> rows, Long nextCursor) {

  /**
   * 流程实例列表行。
   *
   * @param id 流程实例 id（分页 cursor 载体）
   * @param definitionKey 流程定义 key
   * @param definitionName 流程定义名称
   * @param state 实例状态（枚举名，运行中范围含中间态；完结范围为 COMPLETED/CANCELED/TERMINATED）
   * @param startTime 开始时间（epoch 毫秒）
   * @param endTime 结束时间（epoch 毫秒，未结束为 0）
   * @param businessKey 业务键（无业务键为 null）
   * @param startUser 发起人（无发起人为 null）
   * @param tenantId 租户
   */
  public record Row(
      long id,
      String definitionKey,
      String definitionName,
      String state,
      long startTime,
      long endTime,
      String businessKey,
      String startUser,
      String tenantId) {}
}
