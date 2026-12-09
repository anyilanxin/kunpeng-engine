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
package com.anyilanxin.kunpeng.cluster.raft.snapshot;

import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import java.nio.file.Path;
import java.util.Optional;

/**
 * 快照存储：Raft 快照的创建、加载与持久化管理接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface SnapshotStore {

  Optional<PersistedSnapshot> getLatestSnapshot();

  ActorFuture<Boolean> addSnapshotListener(final PersistedSnapshotListener listener);

  ActorFuture<Boolean> removeSnapshotListener(final PersistedSnapshotListener listener);

  long getCurrentSnapshotIndex();

  /** 镜像保留个数上限（保留最新 N 个）。 */
  int getMaxSnapshotCount();

  ActorFuture<Void> delete();

  Path getPath();
}
