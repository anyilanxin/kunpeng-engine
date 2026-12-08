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
package com.anyilanxin.kunpeng.repository.admin.modules.resource.applier;

import com.anyilanxin.kunpeng.repository.admin.AdminRegisterRepositoryAppliers;
import com.anyilanxin.kunpeng.repository.admin.AdminRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.nodeordinal.impl.NodeOrdinalAppliedApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.nodeordinalmeta.impl.NodeOrdinalMetaCreatedApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.nodeordinalmeta.impl.NodeOrdinalMetaUpdatedApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresource.impl.PartitionResourceAppliedApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresource.impl.PartitionResourceTransferredApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresource.impl.PartitionResourceTransferredRemoveApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresourcemeta.impl.PartitionResourceMetaCreatedApplier;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresourcemeta.impl.PartitionResourceMetaUpdatedApplier;

/**
 * resource 域应用器注册器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class RepositoryResourceApplierRegister {

  public static void register(
      final AdminRegisterRepositoryAppliers appliers, final AdminRepository repository) {
    appliers
        .register(new NodeOrdinalAppliedApplier(repository))
        .register(new NodeOrdinalMetaCreatedApplier(repository))
        .register(new NodeOrdinalMetaUpdatedApplier(repository))
        .register(new PartitionResourceAppliedApplier(repository))
        .register(new PartitionResourceTransferredApplier(repository))
        .register(new PartitionResourceTransferredRemoveApplier(repository))
        .register(new PartitionResourceMetaCreatedApplier(repository))
        .register(new PartitionResourceMetaUpdatedApplier(repository));
  }
}
