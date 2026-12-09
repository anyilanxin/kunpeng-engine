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
package com.anyilanxin.kunpeng.repository.admin;

import com.anyilanxin.kunpeng.cluster.business.step.RaftPartitionResources;
import com.anyilanxin.kunpeng.kvstore.KvStore;
import com.anyilanxin.kunpeng.kvstore.TransactionContext;
import com.anyilanxin.kunpeng.repository.admin.modules.admin.AdminRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.admin.MutableAdminRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.business.BusinessRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.business.MutableBusinessRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.delayed.DelayedRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.delayed.MutableDelayedRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.key.KeyRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.key.MutableKeyRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.node.MutableNodeOrdinalRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.node.NodeOrdinalRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.partition.MutablePartitionResourceRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.partition.PartitionResourceRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.position.MutablePositionRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.position.PositionRepository;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * RocksDB 管理面仓储实现。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
final class RocksdbAdminRepository
    implements com.anyilanxin.kunpeng.repository.admin.AdminRepository {
  private final TransactionContext transaction;
  private final MutableAdminRepository repositoryAdmin;
  private final MutableBusinessRepository repositoryBusiness;
  private final MutableKeyRepository repositoryKey;
  private final MutablePositionRepository repositoryPosition;
  private final MutableDelayedRepository repositoryDelayed;
  private final MutableNodeOrdinalRepository repositoryNodeOrdinal;
  private final MutablePartitionResourceRepository repositoryPartitionResource;
  private final AdminRepositoryAppliers appliers;
  private final RaftPartitionResources partitionResources;

  public RocksdbAdminRepository(
      final RaftPartitionResources partitionResources,
      final KvStore<AdminRepositoryColumnFamilies> db,
      final MeterRegistry meterRegistry) {
    this(partitionResources, db, db.createTransactionContext(), meterRegistry);
  }

  public RocksdbAdminRepository(
      final RaftPartitionResources partitionResources,
      final KvStore<AdminRepositoryColumnFamilies> db,
      final TransactionContext transaction,
      final MeterRegistry meterRegistry) {
    this.partitionResources = partitionResources;
    this.transaction = transaction;
    repositoryAdmin = new AdminRepository(db, transaction);
    repositoryBusiness = new BusinessRepository(db, transaction);
    repositoryKey = new KeyRepository(db, transaction);
    repositoryPosition = new PositionRepository(db, transaction);
    repositoryDelayed = new DelayedRepository(db, transaction);
    repositoryNodeOrdinal = new NodeOrdinalRepository(db, transaction);
    repositoryPartitionResource = new PartitionResourceRepository(db, transaction);
    appliers = new RocksdbAdminRepositoryApplierAdmin(this);
  }

  @Override
  public TransactionContext getContext() {
    return transaction;
  }

  @Override
  public AdminRepositoryAppliers getAppliers() {
    return appliers;
  }

  @Override
  public MutableAdminRepository adminRepository() {
    return repositoryAdmin;
  }

  @Override
  public MutableBusinessRepository businessRepository() {
    return repositoryBusiness;
  }

  @Override
  public MutableDelayedRepository delayedRepository() {
    return repositoryDelayed;
  }

  @Override
  public MutableKeyRepository keyRepository() {
    return repositoryKey;
  }

  @Override
  public MutablePositionRepository positionRepository() {
    return repositoryPosition;
  }

  @Override
  public MutableNodeOrdinalRepository nodeOrdinalRepository() {
    return repositoryNodeOrdinal;
  }

  @Override
  public MutablePartitionResourceRepository partitionResourceRepository() {
    return repositoryPartitionResource;
  }
}
