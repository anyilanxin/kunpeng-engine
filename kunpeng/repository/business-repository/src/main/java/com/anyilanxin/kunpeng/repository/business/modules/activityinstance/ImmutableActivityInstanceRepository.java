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
package com.anyilanxin.kunpeng.repository.business.modules.activityinstance;

import com.anyilanxin.kunpeng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.kunpeng.repository.business.ResourceDataSplit;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/**
 * 活动实例域只读仓储接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ImmutableActivityInstanceRepository extends ResourceDataSplit {
  ActivityInstanceRecord getRecord(final long key);

  List<Long> getChildRecord(
      final long parentKey, final int maxNum, Predicate<ActivityInstanceRecord> supplier);

  boolean haveChildRecord(final long parentKey);

  boolean getProcessInstanceChildCount(final long processInstanceId);

  List<Long> getActivityByProcessInstanceIdAndActivityDefinitionKey(
      final long processInstanceId, final String activityDefinitionKey);

  /**
   * 列举流程实例的全部活动实例 id（实例子索引前缀扫描）。
   *
   * @param processInstanceId 流程实例 id
   * @return 活动实例 id 列表（已删除的行不在索引中）
   */
  List<Long> getActivityByProcessInstanceId(final long processInstanceId);

  /**
   * 按流程定义 + 活动定义 key 升序滚动扫描活动实例（活跃定义索引列族前缀扫描，起点为严格后继，续扫无重漏）。
   *
   * @param processDefinitionId 流程定义 id
   * @param activityDefinitionKey 活动定义 key（元素 id）
   * @param afterActivityInstanceId cursor：上一页最后一条活动实例 id，0 表示从头扫
   * @param callback 每命中一条回调（活动实例 id、记录），返回 false 停止扫描
   */
  void whileActivityInstance(
      final long processDefinitionId,
      final String activityDefinitionKey,
      final long afterActivityInstanceId,
      final BiFunction<Long, ActivityInstanceRecord, Boolean> callback);
}
