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
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.cluster.raft.snapshot.constructable;

import com.anyilanxin.kunpeng.actor.runtime.CloseableSilently;
import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import com.anyilanxin.kunpeng.cluster.raft.partition.RaftPartition;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.PersistedSnapshot;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.SnapshotStore;
import java.nio.file.Path;
import java.util.Map;

/**
 * raft 常规镜像内容拍摄/合并 SPI：具体"拍什么、怎么拍、怎么合并"由业务系统实现，在 {@link ConstructableSnapshotStore} 构造时传入——一个 store
 * 对应一种拍法。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface RaftSnapshotProvider<T> extends CloseableSilently {

  /**
   * 拍摄镜像内容：把任意数量的内容文件写入 {@code snapshotDirectory}。
   *
   * <p>目录由镜像模块创建与管理，业务只写文件、不建/删目录；抛出异常即本次拍摄失败， 临时目录会被清理。
   *
   * @param snapshotDirectory 本次拍摄的临时目录
   * @return 业务信息键值清单（随镜像持久化到 snapshot.metadata；可为空/null； key/value 均不得包含 '=' 与换行，值取 {@code
   *     String.valueOf}）
   */
  Map<String, Object> takeSnapshot(Path snapshotDirectory);

  /**
   * 合并镜像：把接收到的跨分区传输镜像内容合并进本分区业务状态。
   *
   * <p>分区迁移时由对端推送/拉取、本分区接收完成后触发；合并发生在两阶段镜像安装之间——开始合并对应安装开始（业务消费者已关闭），合并完成对应安装完成（业务可恢复）。应实现为幂等或
   * 崩溃安全：合并中途失败后对端会整体重传。
   *
   * @param received 接收完成的传输镜像
   * @return 合并完成 future；异常完成即本次合并失败
   */
  ActorFuture<Void> mergeSnapshot(PersistedSnapshot received);

  void setPartitionDirectory(Path partitionDirectory);

  Path getPartitionDirectory();

  void setRaftPartition(RaftPartition partition);

  void setRuntimeDirectory(Path runtimeDirectory);

  Path getRuntimeDirectory();

  void setSnapshotStore(SnapshotStore snapshotStore);

  SnapshotStore getSnapshotStore();

  ActorFuture<T> recover();

  /**
   * 读取压缩下限 position（asqn 语义）。
   *
   * <p>拍摄常规镜像时，快照 index 会被钳制到不高于该位置对应的日志条目（经 {@code seekToAsqn} 换算）， 从而保证日志压缩永远不越过业务尚未消费完的位置（如 sink
   * 的最低已确认位置）——否则截断后 sink 恢复点在日志中已不存在，未导出数据永久丢失。 数据源应为可同步读取的持久化状态（如 repository 落库值）， 调用方位于快照
   * actor，不得跨 actor 异步取。
   *
   * <p>三态语义：无此类消费者（如管理面分区）返回 {@link Long#MAX_VALUE}，不阻塞压缩；有消费者且正常确认时 钳到其最低位置；有消费者但从不确认时压缩边界原地停住
   * （保数据优先，磁盘持续膨胀由运维介入解除）。 钳制只作用于快照边界推导，镜像内容始终拍摄当前全量状态。
   *
   * @return 压缩下限 position；无业务约束时 {@link Long#MAX_VALUE}
   */
  default long getCompactionFloorPosition() {
    return Long.MAX_VALUE;
  }
}
