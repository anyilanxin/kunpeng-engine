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
package com.anyilanxin.kunpeng.broker.business.raft.step.transition.rocksdb;

import com.anyilanxin.kunpeng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import com.anyilanxin.kunpeng.broker.business.raft.step.transition.BusinessTransitionContent;
import com.anyilanxin.kunpeng.cluster.business.step.transition.TransitionStep;
import com.anyilanxin.kunpeng.cluster.raft.snapshot.constructable.RaftSnapshotProvider;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.repository.business.BusinessRepositoryColumnFamilies;
import com.anyilanxin.kunpeng.repository.business.RocksdbBusinessRepositoryFactory;

/**
 * 业务面 RocksDB 分区迁移步骤。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class RocksdbPartitionTransitionStep
    implements TransitionStep<BusinessTransitionContent> {

  @Override
  public String getName() {
    return "Business Rocksdb Partition Transition";
  }

  @Override
  public ActorFuture<Void> onLeader(
      final BusinessTransitionContent context, final long currentTerm) {
    final ConcurrencyControl concurrencyControl = context.getConcurrencyControl();
    final ActorFuture<Void> future = concurrencyControl.createFuture();
    recoverDb(context, future);
    return future;
  }

  @Override
  public ActorFuture<Void> onFollower(
      final BusinessTransitionContent context, final long currentTerm) {
    final ConcurrencyControl concurrencyControl = context.getConcurrencyControl();
    final ActorFuture<Void> future = concurrencyControl.createFuture();
    recoverDb(context, future);
    return future;
  }

  @Override
  public ActorFuture<Void> onInactive(
      final BusinessTransitionContent context, final long currentTerm) {
    final RaftSnapshotProvider<KvStore<BusinessRepositoryColumnFamilies>> snapshotProvider =
        context.getSnapshotProvider();
    final ConcurrencyControl concurrencyControl = context.getConcurrencyControl();
    final ActorFuture<Void> future = concurrencyControl.createFuture();
    concurrencyControl.run(
        () -> {
          snapshotProvider.close();
          context.setRocksdb(null);
          context.setRepositoryFactory(null);
          future.complete(null);
        });
    return future;
  }

  private void recoverDb(
      final BusinessTransitionContent context, final ActorFuture<Void> transitionFuture) {
    final ActorFuture<KvStore<BusinessRepositoryColumnFamilies>> recoverFuture;
    if (context.getRocksdb() == null) {
      recoverFuture = context.getSnapshotProvider().recover();
      recoverFuture.onComplete(
          (db, error) -> {
            if (error != null) {
              transitionFuture.completeExceptionally(
                  new IllegalStateException("recover failed: " + error.getMessage()));
            } else {
              context.setRocksdb(db);
              final RocksdbBusinessRepositoryFactory repositoryFactory =
                  new RocksdbBusinessRepositoryFactory(
                      db,
                      context.getRaftPartitionResources(),
                      context.getBeanFactory(),
                      context.getMeterRegistry());
              context.setRepositoryFactory(repositoryFactory);
              // 拆分镜像拍摄要遍历业务仓库（数据手术窗口内库静止），provider 晚绑定仓库供应
              context
                  .getSnapshotProvider()
                  .setBusinessRepositorySupplier(repositoryFactory::create);
              transitionFuture.complete(null);
            }
          });
    } else {
      transitionFuture.complete(null);
    }
  }
}
