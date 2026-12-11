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
package com.anyilanxin.orcheng.repository.admin;

import com.anyilanxin.orcheng.repository.admin.modules.admin.MutableAdminRepository;
import com.anyilanxin.orcheng.repository.admin.modules.business.MutableBusinessRepository;
import com.anyilanxin.orcheng.repository.admin.modules.delayed.MutableDelayedRepository;
import com.anyilanxin.orcheng.repository.admin.modules.key.MutableKeyRepository;
import com.anyilanxin.orcheng.repository.admin.modules.node.MutableNodeOrdinalRepository;
import com.anyilanxin.orcheng.repository.admin.modules.partition.MutablePartitionResourceRepository;
import com.anyilanxin.orcheng.repository.admin.modules.position.MutablePositionRepository;

/**
 * 管理面可写仓储接口：node/partition 等模块的写入能力聚合。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface AdminMutableRepository {

  MutableAdminRepository adminRepository();

  MutableBusinessRepository businessRepository();

  MutableDelayedRepository delayedRepository();

  MutableKeyRepository keyRepository();

  MutablePositionRepository positionRepository();

  MutableNodeOrdinalRepository nodeOrdinalRepository();

  MutablePartitionResourceRepository partitionResourceRepository();
}
