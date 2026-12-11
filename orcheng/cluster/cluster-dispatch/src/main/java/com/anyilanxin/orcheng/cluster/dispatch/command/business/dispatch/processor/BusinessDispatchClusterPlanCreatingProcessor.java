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
package com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.processor;

import static com.anyilanxin.orcheng.protocol.admin.AdminConstant.DISPATCH_PLAN_TIME;
import static com.anyilanxin.orcheng.structpack.util.BufferUtil.copyInto;

import com.anyilanxin.orcheng.cluster.cluster.ClusterMembershipService;
import com.anyilanxin.orcheng.cluster.cluster.MemberId;
import com.anyilanxin.orcheng.cluster.dispatch.ClusterDispatchLoggers;
import com.anyilanxin.orcheng.cluster.dispatch.DispatchEventBroadcaster;
import com.anyilanxin.orcheng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.AbstractBusinessDispatchProcessor;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.dispatch.planner.BusinessDispatchPlanMaker;
import com.anyilanxin.orcheng.cluster.dispatch.command.delayed.DelayedDelayChecker;
import com.anyilanxin.orcheng.configuration.ZoneType;
import com.anyilanxin.orcheng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessClusterMetaRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.delayed.DelayedRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.commandapi.business.dispatch.BusinessChangeResponseRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.DispatchPlanState;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionType;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchType;
import com.anyilanxin.orcheng.protocol.admin.record.command.delayed.DelayedLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.delayed.DelayedType;
import com.anyilanxin.orcheng.protocol.admin.record.commandapi.business.BusinessDispatchApiValueLifeCycle;
import java.util.Set;
import org.slf4j.Logger;

/**
 * 业务面调度计划创建中命令处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessDispatchClusterPlanCreatingProcessor
    extends AbstractBusinessDispatchProcessor {
  protected final LogEventWriter writer;
  private final DelayedRecord delayedRecord = new DelayedRecord();
  private final ClusterMembershipService membershipService;
  private final DelayedDelayChecker delayChecker;
  public static final Logger LOGGER = ClusterDispatchLoggers.CLUSTER_DISPATCH;
  private final BusinessDispatchPlanMaker planGenerator;

  public BusinessDispatchClusterPlanCreatingProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
    membershipService = writer.getMembershipService();
    delayChecker = writer.getDelayChecker();
    planGenerator = new BusinessDispatchPlanMaker(writer);
  }

  @Override
  public void processRecord(final AdminLogRecord<BusinessDispatchPlanRecord> record) {
    final BusinessDispatchPlanRecord value = record.getValue();
    final Set<MemberId> memberIds = membershipService.getMemberIds(ZoneType.BROKER.getType());
    if (value.getExpectReplicationFactor() > memberIds.size()) {
      LOGGER.info(
          "\n----当前业务端需要集群成员不足，需要进行延迟调度-----期望成员数:{},实际成员数：{}\n",
          value.getExpectReplicationFactor(),
          memberIds.size());
      delayedRecord.reset();
      delayedRecord
          .setDelayedId(writer.nextKey())
          .setDelayedType(DelayedType.BUSINESS_PLAN)
          .setDispatchPlanId(value.getDispatchPlanId())
          .setDueDate(writer.millis() + DISPATCH_PLAN_TIME)
          .setPartitionType(PartitionType.BUSINESS);

      writer.addEvent(
          delayedRecord.getDelayedId(),
          DelayedLifeCycle.CREATED,
          record.getRequestId(),
          delayedRecord);

      value.setDispatchState(DispatchPlanState.PLAN_DELAYED);
      writer.addEvent(
          value.getDispatchPlanId(),
          BusinessDispatchPlanLifeCycle.PLAN_DELAYED,
          record.getRequestId(),
          value);
      writer.announceDispatch(DispatchEventBroadcaster.BUSINESS, value.getDispatchPlanId());
      delayChecker.schedule(delayedRecord.getDueDate());
      writer.adErrorResponse(record.getRequestId(), -1, "集群成员不足，调度进入延迟等待，成员满足后自动生成计划");
      return;
    }
    // 满足条件，进行计划制定（结果直接补全到 value 的 meta 与 executionPlan）
    planGenerator.createPlan(value, memberIds);
    value.setDispatchState(DispatchPlanState.PLAN_SUCCEED);
    writer.addEvent(
        value.getDispatchPlanId(),
        BusinessDispatchPlanLifeCycle.PLAN_CREATED,
        record.getRequestId(),
        value);
    writer.announceDispatch(DispatchEventBroadcaster.BUSINESS, value.getDispatchPlanId());
    // 计划生成即响应：请求方拿到生成的计划与集群元数据，不再挂到客户端超时
    respondPlanCreated(record.getRequestId(), value);
    if (value.isApplyPlan()) {
      writer.addCommand(
          value.getDispatchPlanId(),
          BusinessDispatchPlanLifeCycle.EXECUTING,
          record.getRequestId(),
          value);
    }
  }

  /** 计划生成即响应：按计划类型映射响应生命周期，携带生成的计划与集群元数据 */
  void respondPlanCreated(final long requestId, final BusinessDispatchPlanRecord value) {
    final BusinessChangeResponseRecord response = new BusinessChangeResponseRecord();
    copyInto(value, response.getDispatchPlan());
    final BusinessClusterMetaRecord clusterMeta =
        writer.getRepository().businessRepository().getClusterMeta();
    if (clusterMeta != null) {
      copyInto(clusterMeta, response.getClusterMeta());
    }
    writer.adResponse(responseLifeCycle(value.getDispatchPlanType()), requestId, response);
  }

  private static BusinessDispatchApiValueLifeCycle responseLifeCycle(
      final BusinessDispatchType dispatchPlanType) {
    return switch (dispatchPlanType) {
      case CLUSTER_BALANCE -> BusinessDispatchApiValueLifeCycle.CLUSTER_BALANCE_RESPONSE;
      case CHANGE_PARTITION -> BusinessDispatchApiValueLifeCycle.CHANGE_PARTITION_RESPONSE;
      case CHANGE_REPLICATION -> BusinessDispatchApiValueLifeCycle.CHANGE_REPLICATION_RESPONSE;
    };
  }

  @Override
  public BusinessDispatchPlanLifeCycle valueLifeCycle() {
    return BusinessDispatchPlanLifeCycle.PLAN_CREATING;
  }
}
