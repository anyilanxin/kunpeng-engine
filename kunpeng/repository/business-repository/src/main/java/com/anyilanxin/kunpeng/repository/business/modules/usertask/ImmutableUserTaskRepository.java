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
package com.anyilanxin.kunpeng.repository.business.modules.usertask;

import com.anyilanxin.kunpeng.protocol.business.impl.record.command.usertask.UserTaskRecord;
import com.anyilanxin.kunpeng.repository.business.ResourceDataSplit;
import java.util.List;
import java.util.function.BiFunction;

/**
 * 用户任务域只读仓储接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ImmutableUserTaskRepository extends ResourceDataSplit {

  UserTaskRecord getRecord(final long taskId);

  /** 查询原活动实例名下的全部加签任务（按关联前缀扫描，行存在才收录）。 */
  List<UserTaskRecord> getAddSignTasks(final long originActivityInstanceId);

  /**
   * 逆序遍历用户任务记录（任务 id 从大到小，即最新创建在前）。startAfterId 为分页游标（0 从最大 id 开始， 迭代从严格小于它的 id 起步）；callback 返回
   * false 时停止迭代。
   *
   * <p>注意：callback 接收的 Record 是仓储内部复用缓冲，跨迭代步会被覆写，callback 内应完成字段提取或自行 copy()。
   *
   * @param startAfterId 分页游标（上一页最后一条任务 id），0 表示从最大 id 开始
   * @param callback 逐条回调（参数：任务 id、任务记录；返回 false 停止迭代）
   */
  void whileRecordReverse(
      final long startAfterId, final BiFunction<Long, UserTaskRecord, Boolean> callback);
}
