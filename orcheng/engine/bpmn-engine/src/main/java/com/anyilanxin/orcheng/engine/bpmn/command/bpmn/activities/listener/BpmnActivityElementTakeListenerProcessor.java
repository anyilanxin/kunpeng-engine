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
package com.anyilanxin.orcheng.engine.bpmn.command.bpmn.activities.listener;

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListenerEventType;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnExecutionListener;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnSequenceFlow;
import com.anyilanxin.orcheng.engine.bpmn.LogEventWriter;
import com.anyilanxin.orcheng.engine.bpmn.command.bpmn.activities.ActivityContent;
import com.anyilanxin.orcheng.engine.bpmn.command.bpmn.activities.BpmnActivityElementListenerProcessor;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.activityinstance.ActivityInstanceRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.activityinstance.ActivityInstanceLifeCycle;
import com.anyilanxin.orcheng.protocol.business.record.command.activityinstance.ActivityInstanceListenerType;
import java.util.List;

/**
 * 活动流转（take）监听器处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BpmnActivityElementTakeListenerProcessor
    extends BpmnActivityElementListenerProcessor<BpmnSequenceFlow> {

  public BpmnActivityElementTakeListenerProcessor(final LogEventWriter writer) {
    super(writer);
  }

  @Override
  public ActivityInstanceListenerType getType() {
    return ActivityInstanceListenerType.TAKE;
  }

  @Override
  public List<BpmnExecutionListener> getExecutionListeners(final BpmnSequenceFlow element) {
    return element.getExecutionListeners(OrchengExecutionListenerEventType.take);
  }

  @Override
  public void toCompleted(final ActivityContent activityContext) {
    final ActivityInstanceRecord value = activityContext.getValue();
    value.setListenerType(ActivityInstanceListenerType.UNKNOW);
    value.setListenerIndex(-1);
    writer.addCommand(
        value.getActivityInstanceId(),
        ActivityInstanceLifeCycle.TAKEN,
        activityContext.getRequestId(),
        value);
  }
}
