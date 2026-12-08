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
package com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresource.impl;

import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.PartitionResourceRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.PartitionResourceLifeCycle;
import com.anyilanxin.kunpeng.repository.admin.AdminRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.MutableResourceRepository;
import com.anyilanxin.kunpeng.repository.admin.modules.resource.applier.partitionresource.PartitionResourceApplier;

/**
 * 分区资源应用事件应用器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class PartitionResourceAppliedApplier implements PartitionResourceApplier {
  private final MutableResourceRepository repositoryResource;

  public PartitionResourceAppliedApplier(final AdminRepository repository) {
    repositoryResource = repository.resourceRepository();
  }

  @Override
  public PartitionResourceLifeCycle lifeCycle() {
    return PartitionResourceLifeCycle.APPLIED;
  }

  @Override
  public void applyState(final long key, final PartitionResourceRecord recordValue) {
    repositoryResource.applied(recordValue);
  }
}
