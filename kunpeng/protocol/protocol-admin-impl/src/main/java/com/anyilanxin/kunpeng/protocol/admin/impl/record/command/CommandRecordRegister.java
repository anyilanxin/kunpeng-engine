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
package com.anyilanxin.kunpeng.protocol.admin.impl.record.command;

import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.admin.AdminDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessClusterMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.delayed.DelayedRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.PartitionResourceMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.PartitionResourceRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.RecordValueMapperRegister;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminClusterMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchPlanExecutionLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchPlanLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessClusterMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchPlanExecutionLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.delayed.DelayedLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.NodeOrdinalMetaLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.PartitionResourceLifeCycle;
import com.anyilanxin.kunpeng.protocol.admin.record.command.resource.PartitionResourceMetaLifeCycle;

/**
 * 管理协议命令 Record 注册器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class CommandRecordRegister {
  private CommandRecordRegister() {}

  @SuppressWarnings({"rawtypes", "unchecked"})
  public static void register(final RecordValueMapperRegister valueMapper) {
    valueMapper
        .register(AdminClusterMetaLifeCycle.NULL_VAL, AdminClusterMetaRecord::new)
        .register(
            AdminDispatchPlanExecutionLifeCycle.NULL_VAL, AdminDispatchPlanExecutionRecord::new)
        .register(AdminDispatchPlanLifeCycle.NULL_VAL, AdminDispatchPlanRecord::new)
        .register(BusinessClusterMetaLifeCycle.NULL_VAL, BusinessClusterMetaRecord::new)
        .register(
            BusinessDispatchPlanExecutionLifeCycle.NULL_VAL,
            BusinessDispatchPlanExecutionRecord::new)
        .register(BusinessDispatchPlanLifeCycle.NULL_VAL, BusinessDispatchPlanRecord::new)
        .register(DelayedLifeCycle.NULL_VAL, DelayedRecord::new)
        .register(NodeOrdinalLifeCycle.NULL_VAL, NodeOrdinalRecord::new)
        .register(NodeOrdinalMetaLifeCycle.NULL_VAL, NodeOrdinalMetaRecord::new)
        .register(PartitionResourceLifeCycle.NULL_VAL, PartitionResourceRecord::new)
        .register(PartitionResourceMetaLifeCycle.NULL_VAL, PartitionResourceMetaRecord::new);
  }
}
