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
package com.anyilanxin.kunpeng.cluster.config.topology.cluster;

import com.anyilanxin.kunpeng.cluster.cluster.MemberId;
import com.anyilanxin.kunpeng.cluster.cluster.PartitionId;
import com.anyilanxin.kunpeng.cluster.config.topology.PartitionMemberInfo;
import com.anyilanxin.kunpeng.cluster.utils.net.Address;
import java.util.List;
import java.util.Map;
import org.agrona.collections.IntHashSet;

/**
 * 集群拓扑服务接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ClusterTopologyService {

  MemberId getPartitionLeader(PartitionId partitionId);

  List<PartitionMemberInfo> getPartitionMemberInfo(PartitionId partitionId);

  Map<PartitionId, List<PartitionMemberInfo>> getRaftGroup(String groupName);

  /** 全集群按成员维度的分区拓扑视图：member -> 其广播的分区状态列表 */
  Map<MemberId, List<PartitionMemberInfo>> getMemberPartitions();

  /** 拓扑版本号：任一视图变更（成员增删/元数据变化）后单调递增，供快照缓存方判定是否需要重建。 */
  long getTopologyVersion();

  /**
   * 查询分区 leader 的业务面通信地址（成员主机 + 其广播的业务端口）。
   *
   * @return 分区无 leader、成员离线或其业务端口尚未随元数据落定时返回 {@code null}
   */
  Address getPartitionBusinessAddress(PartitionId partitionId);

  /**
   * 一次读出分区当前 leader 的成员、任期与业务面地址，三者取自同一份视图。
   *
   * @return 分区没有 leader 时返回 {@code null}；有 leader 但业务端口尚未广播时地址为 {@code null}
   */
  PartitionLeaderInfo getPartitionLeaderInfo(PartitionId partitionId);

  /** 登记拓扑变化监听：视图每次重建（成员增删或元数据变化）后调用一次，运行在拓扑服务自己的线程上，监听方须自行切回自己的线程。 */
  void addTopologyChangeListener(Runnable listener);

  IntHashSet getActivityResourceIds();

  IntHashSet getActivityPartitionIds();

  PartitionId getPartitionByResourceId(final int resourceId);

  int getPartitionResourceId(PartitionId partitionId);

  /**
   * 分区冻结通告（建议层）：以分区 Leader 条目的冻结标记为准（FREEZE/RESUME 明细在 Leader 上执行并标记广播）。 仅供路由规避与 fail-fast；正确性由分区
   * writer 级冻结拒绝保证，错过收敛窗口无害。
   */
  boolean isPartitionFrozen(PartitionId partitionId);
}
