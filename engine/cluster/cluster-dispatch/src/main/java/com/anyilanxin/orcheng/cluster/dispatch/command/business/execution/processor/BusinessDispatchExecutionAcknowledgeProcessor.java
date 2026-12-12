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
package com.anyilanxin.orcheng.cluster.dispatch.command.business.execution.processor;

import static com.anyilanxin.orcheng.protocol.admin.impl.record.command.common.ExecutionRecordSerialize.decode;

import com.anyilanxin.orcheng.cluster.dispatch.ClusterDispatchLoggers;
import com.anyilanxin.orcheng.cluster.dispatch.DispatchEventBroadcaster;
import com.anyilanxin.orcheng.cluster.dispatch.LogEventWriter;
import com.anyilanxin.orcheng.cluster.dispatch.command.business.execution.AbstractBusinessDispatchExecutionProcessor;
import com.anyilanxin.orcheng.protocol.admin.impl.eventlog.AdminLogRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanExecutionRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.business.BusinessDispatchPlanRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionLeaveResourceTransferRecord;
import com.anyilanxin.orcheng.protocol.admin.impl.record.command.partition.PartitionResourceRecord;
import com.anyilanxin.orcheng.protocol.admin.record.command.DispatchExecutionState;
import com.anyilanxin.orcheng.protocol.admin.record.command.PartitionExecutionType;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchPlanExecutionLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.business.BusinessDispatchPlanLifeCycle;
import com.anyilanxin.orcheng.protocol.admin.record.command.partition.PartitionResourceLifeCycle;
import com.anyilanxin.orcheng.repository.admin.AdminImmutableRepository;
import com.anyilanxin.orcheng.repository.admin.modules.business.ImmutableBusinessRepository;
import com.anyilanxin.orcheng.structpack.value.IntegerValue;
import org.slf4j.Logger;

/**
 * 业务面执行明细 ACK 命令处理器。
 *
 * <p>串行推进铁律：只有终态 ack（SUCCEED/FAILED）才推进状态机；进行中 ack（WAIT 态探针/续期）不置终态不推进； 失败明细回退 WAIT 经 FAILED 事件回插
 * ORDER 索引，链头停在重试执行上直至终态，杜绝后继越过未完成的执行（数据手术的 FREEZE/RESUME 顺序依赖此保证）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BusinessDispatchExecutionAcknowledgeProcessor
    extends AbstractBusinessDispatchExecutionProcessor {
  protected final LogEventWriter writer;
  private final ImmutableBusinessRepository repositoryBusiness;
  public static final Logger LOGGER = ClusterDispatchLoggers.CLUSTER_DISPATCH;
  private final PartitionLeaveResourceTransferRecord transferRecord;

  public BusinessDispatchExecutionAcknowledgeProcessor(final LogEventWriter writer) {
    super(writer);
    this.writer = writer;
    final AdminImmutableRepository repository = writer.getRepository();
    repositoryBusiness = repository.businessRepository();
    transferRecord = new PartitionLeaveResourceTransferRecord();
  }

  @Override
  public void processRecord(final AdminLogRecord<BusinessDispatchPlanExecutionRecord> record) {
    final BusinessDispatchPlanExecutionRecord value = record.getValue();
    // 幂等：明细已到达终态说明是重复 ack（成员重启重放调度后会再次 ack），直接跳过
    final BusinessDispatchPlanExecutionRecord stored =
        repositoryBusiness.getDispatchPlanExecution(
            value.getDispatchPlanId(), value.getDispatchPlanExecutionId());
    if (stored == null) {
      LOGGER.warn(
          "收到未知执行明细 ack，跳过。plan id:{}，execution id:{}",
          value.getDispatchPlanId(),
          value.getDispatchPlanExecutionId());
      return;
    }
    if (stored.getDispatchExecutionState() == DispatchExecutionState.SUCCEED
        || stored.getDispatchExecutionState() == DispatchExecutionState.FAILED) {
      LOGGER.info(
          "执行明细已到达终态，跳过重复 ack。plan id:{}，execution id:{}，state:{}",
          value.getDispatchPlanId(),
          value.getDispatchPlanExecutionId(),
          stored.getDispatchExecutionState());
      return;
    }
    if (value.getDispatchExecutionState() != DispatchExecutionState.SUCCEED
        && value.getDispatchExecutionState() != DispatchExecutionState.FAILED) {
      // 进行中 ack（冻结排干探针/数据传输在飞续期）：不置终态、不推进状态机，携带剩余量时附着进度
      if (value.getDispatchRemaining() >= 0) {
        LOGGER.info(
            "\n\n----->收到进度续期<-----\nplan id:{}，execution id:{}，remaining:{}\n",
            value.getDispatchPlanId(),
            value.getDispatchPlanExecutionId(),
            value.getDispatchRemaining());
        writer.addEvent(
            value.getDispatchPlanExecutionId(),
            BusinessDispatchPlanExecutionLifeCycle.PROGRESSING,
            record.getRequestId(),
            value);
      } else {
        // 冻结（不排干）在途探针无剩余量可附着：仅观测，等执行端终态 ack
        LOGGER.info(
            "\n\n----->收到进行中 ack（无剩余量），跳过<-----\nplan id:{}，execution id:{}\n",
            value.getDispatchPlanId(),
            value.getDispatchPlanExecutionId());
      }
      return;
    }
    value.setDispatchEndTime(writer.millis());
    if (value.getDispatchExecutionState() == DispatchExecutionState.FAILED) {
      // 成员执行失败不终止计划：明细回退 WAIT 经 FAILED 事件回插串行链头（链路停在重试执行上直至终态），
      // 并注册延迟重试任务，到期由 DelayedTriggerProcessor 重新下发
      LOGGER.info("\n\n----->收到失败 ack，安排延迟重试<-----\n{}\n", value);
      value.setDispatchExecutionState(DispatchExecutionState.WAIT);
      writer.addEvent(
          value.getDispatchPlanExecutionId(),
          BusinessDispatchPlanExecutionLifeCycle.FAILED,
          record.getRequestId(),
          value);
      writer.announceDispatch(DispatchEventBroadcaster.BUSINESS, value.getDispatchPlanId());
      scheduleExecutionRetry(record.getRequestId(), value);
      return;
    }
    LOGGER.info("\n\n----->收到 ack<-----\n{}\n", value);
    writer.addEvent(
        value.getDispatchPlanExecutionId(),
        BusinessDispatchPlanExecutionLifeCycle.SUCCEED,
        record.getRequestId(),
        value);
    writer.announceDispatch(DispatchEventBroadcaster.BUSINESS, value.getDispatchPlanId());
    if (value.getExecutionType() == PartitionExecutionType.LEAVE_SOURCE_TRANSFER) {
      // 修改元数据
      final byte[] planData = stored.getPlanData();
      transferRecord.reset();
      decode(planData, transferRecord);
      LOGGER.info("\n\n----->执行元数据迁移<-----\n{}\n", transferRecord);
      final PartitionResourceRecord resourceRecord = new PartitionResourceRecord();
      resourceRecord.setPartitionId(transferRecord.getPartitionId());
      resourceRecord.setPartitionGroup(transferRecord.getPartitionGroup());
      resourceRecord.setSourcePartitionGroup(transferRecord.getSourcePartitionGroup());
      resourceRecord.setSourcePartitionId(transferRecord.getSourcePartitionId());
      for (final IntegerValue proxiedResourceId : transferRecord.proxiedResourceIds()) {
        resourceRecord.proxiedResourceIds().add().setValue(proxiedResourceId.getValue());
      }
      writer.addCommand(
          -1, PartitionResourceLifeCycle.TRANSFERRING_ADD, record.getRequestId(), resourceRecord);
    }
    final BusinessDispatchPlanExecutionRecord nextDispatchPlanExecution =
        repositoryBusiness.getNextDispatchPlanExecution(value.getDispatchPlanId());
    if (nextDispatchPlanExecution == null) {
      LOGGER.info("\n\n------->调度执行完成<-------\n");
      final BusinessDispatchPlanRecord dispatchPlan =
          repositoryBusiness.getDispatchPlan(value.getDispatchPlanId());
      writer.addCommand(
          dispatchPlan.getDispatchPlanId(),
          BusinessDispatchPlanLifeCycle.COMPLETING,
          record.getRequestId(),
          dispatchPlan);
    } else {
      writer.addCommand(
          nextDispatchPlanExecution.getDispatchPlanExecutionId(),
          BusinessDispatchPlanExecutionLifeCycle.EXECUTING,
          record.getRequestId(),
          nextDispatchPlanExecution);
    }
  }

  @Override
  public BusinessDispatchPlanExecutionLifeCycle valueLifeCycle() {
    return BusinessDispatchPlanExecutionLifeCycle.ACKNOWLEDGE;
  }
}
