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
package com.anyilanxin.orcheng.repository.business.modules.job;

import com.anyilanxin.orcheng.protocol.business.impl.record.command.job.JobRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.job.JobKindType;
import com.anyilanxin.orcheng.repository.business.ResourceDataSplit;
import com.anyilanxin.orcheng.repository.business.modules.job.record.DeadlineIndex;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import org.agrona.DirectBuffer;

/**
 * job 域只读仓储接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ImmutableJobRepository extends ResourceDataSplit {
  Optional<JobRecord> query(long key);

  JobRecord getRecord(long key);

  JobRecord getRecord(JobKindType kindType, long correlationId);

  void processJobBatch(
      final DirectBuffer type,
      final List<String> tenantIds,
      final BiFunction<Long, JobRecord, Boolean> callback);

  /**
   * 按 deadline 升序遍历已激活且到期时间不晚于 {@code deadlineUpperBound} 的 job。
   *
   * @param deadlineUpperBound 到期上界（UNIX epoch ms，含）
   * @param startAt 断点续扫起点（含），null 从头开始
   * @param visitor 访问器，返回 false 停止本轮遍历（稍后可从断点续扫）
   * @return 本轮最后访问到的条目；全部遍历完成返回 null
   */
  DeadlineIndex forEachTimedOutEntry(
      final long deadlineUpperBound,
      final DeadlineIndex startAt,
      final BiFunction<Long, JobRecord, Boolean> visitor);

  /**
   * 逆序遍历全部 job 记录（job id 从大到小，即最新创建在前）。startAfterId 为分页游标（0 从最大 id 开始， 迭代从严格小于它的 id 起步）；callback 返回
   * false 时停止迭代。
   *
   * <p>注意：callback 接收的 Record 是仓储内部复用缓冲，跨迭代步会被覆写，callback 内应完成字段提取或自行 copy()。
   *
   * @param startAfterId 分页游标（上一页最后一条 job id），0 表示从最大 id 开始
   * @param callback 逐条回调（参数：job id、job 记录；返回 false 停止迭代）
   */
  void whileRecordReverse(
      final long startAfterId, final BiFunction<Long, JobRecord, Boolean> callback);
}
