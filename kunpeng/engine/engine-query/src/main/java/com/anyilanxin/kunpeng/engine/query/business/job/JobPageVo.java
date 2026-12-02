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
package com.anyilanxin.kunpeng.engine.query.business.job;

import java.util.List;

/**
 * job 分页查询响应。
 *
 * @param rows 当页行
 * @param nextCursor 末行 job id，还有下一页时非空，否则 null
 * @author zxuanhong
 * @since 2026.9.0
 */
public record JobPageVo(List<Row> rows, Long nextCursor) {

  /**
   * job 列表行。
   *
   * @param id job id（分页 cursor 载体）
   * @param jobType 任务类型
   * @param state job 状态（枚举名）
   * @param retries 剩余重试次数
   * @param dueDate 截止时间（epoch 毫秒，无截止为 0）
   * @param lockExpireTime 锁定过期时间（epoch 秒，未锁定为 0）
   * @param lockOwner 锁定 worker（未锁定为 null）
   * @param processInstanceId 流程实例 id
   * @param activityDefinitionKey 活动定义 key
   * @param startTime 创建时间（epoch 毫秒）
   * @param deniedReason 拒绝原因（无拒绝为 null）
   * @param tenantId 租户
   */
  public record Row(
      long id,
      String jobType,
      String state,
      int retries,
      long dueDate,
      int lockExpireTime,
      String lockOwner,
      long processInstanceId,
      String activityDefinitionKey,
      long startTime,
      String deniedReason,
      String tenantId) {}
}
