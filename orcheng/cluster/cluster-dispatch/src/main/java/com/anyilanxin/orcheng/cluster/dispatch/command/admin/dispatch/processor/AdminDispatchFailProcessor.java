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
package com.anyilanxin.orcheng.cluster.dispatch.command.admin.dispatch.processor;

import com.anyilanxin.orcheng.cluster.dispatch.ClusterDispatchLoggers;
import com.anyilanxin.orcheng.cluster.dispatch.DispatchEventBroadcaster;
import com.anyilanxin.orcheng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.orcheng.cluster.dispatch.command.admin.dispatch.AbstractAdminDispatchProcessor;
import com.anyilanxin.orcheng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.admin.AdminDispatchPlanRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.DispatchPlanState;
import com.anyilanxin.orcheng.protocol.admin.record.command.admin.AdminDispatchPlanLifeCycle;
import org.slf4j.Logger;

/**
 * 管理面调度计划失败命令处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class AdminDispatchFailProcessor extends AbstractAdminDispatchProcessor {
  protected final LogEventWriter writer;
  public static final Logger LOGGER = ClusterDispatchLoggers.CLUSTER_DISPATCH;

  public AdminDispatchFailProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
  }

  @Override
  public void processRecord(final AdminLogRecord<AdminDispatchPlanRecord> record) {
    final AdminDispatchPlanRecord value = record.getValue();
    LOGGER.info("\n\n------->管理面调度计划失败，停止推进<-------\n{}\n", value);
    // 计划标记失败并清理（applier 复用 updateDispatchPlan）；未执行明细保持 WAIT，等待后续人工重试
    value.setDispatchState(DispatchPlanState.FAILED);
    writer.addEvent(
        value.getDispatchPlanId(), AdminDispatchPlanLifeCycle.FAILED, record.getRequestId(), value);
    writer.announceDispatch(DispatchEventBroadcaster.ADMIN, value.getDispatchPlanId());
  }

  @Override
  public AdminDispatchPlanLifeCycle valueLifeCycle() {
    return AdminDispatchPlanLifeCycle.FAILING;
  }
}
