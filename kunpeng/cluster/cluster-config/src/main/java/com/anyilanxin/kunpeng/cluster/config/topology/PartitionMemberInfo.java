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
package com.anyilanxin.kunpeng.cluster.config.topology;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

/**
 * 分区成员信息：分区在各成员上的角色与健康描述（可序列化）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Getter
@Setter
@ToString
public class PartitionMemberInfo implements Serializable {
  @Serial private static final long serialVersionUID = 1788311783333L;
  private MemberId MemberId;
  private PartitionHealth health = PartitionHealth.UNKNOWN;
  private PartitionRole role = PartitionRole.UNKNOWN;
  private PartitionId partitionId;
  private int resourceId;
  private Set<Integer> proxiedResourceIds;

  /** 数据手术冻结通告（建议层）：true=分区冻结中，命令路由与探测应规避；权威判定在分区 writer 级拒绝 */
  private boolean frozen;

  /** 与 Raft 任期保持一致的 long 类型 */
  private long term;

  /** 身份 = 成员×分区：仅按 partitionId 判等会让分区维度视图 Set 塌缩为单成员状态（首个加入者胜出） */
  @Override
  public boolean equals(final Object o) {
    if (!(o instanceof final PartitionMemberInfo that)) {
      return false;
    }
    return Objects.equals(partitionId, that.partitionId) && Objects.equals(MemberId, that.MemberId);
  }

  @Override
  public int hashCode() {
    return Objects.hash(partitionId, MemberId);
  }
}
