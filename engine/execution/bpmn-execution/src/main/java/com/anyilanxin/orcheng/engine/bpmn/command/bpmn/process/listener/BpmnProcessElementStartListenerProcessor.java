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
package com.anyilanxin.orcheng.engine.bpmn.command.bpmn.process.listener;

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListenerEventType;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnExecutionListener;
import com.anyilanxin.orcheng.bpm.parse.bpmn.element.BpmnProcess;
import com.anyilanxin.orcheng.engine.bpmn.LogEventWriter;
import com.anyilanxin.orcheng.engine.bpmn.command.bpmn.process.BpmnProcessElementListenerProcessor;
import com.anyilanxin.orcheng.protocol.business.impl.record.command.processinstance.ProcessInstanceRecord;
import com.anyilanxin.orcheng.protocol.business.record.command.processinstance.ProcessInstanceLifeCycle;
import com.anyilanxin.orcheng.protocol.business.record.command.processinstance.ProcessInstanceListenerType;
import java.util.List;

/**
 * 流程开始监听器处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class BpmnProcessElementStartListenerProcessor extends BpmnProcessElementListenerProcessor {

  public BpmnProcessElementStartListenerProcessor(final LogEventWriter writer) {
    super(writer);
  }

  @Override
  public ProcessInstanceListenerType getType() {
    return ProcessInstanceListenerType.START;
  }

  @Override
  public List<BpmnExecutionListener> getExecutionListeners(final BpmnProcess element) {
    return element.getExecutionListeners(OrchengExecutionListenerEventType.start);
  }

  @Override
  public void toCompleted(final ProcessInstanceRecord instanceRecord, final long requestId) {
    instanceRecord.setListenerType(ProcessInstanceListenerType.UNKNOW);
    instanceRecord.setListenerIndex(-1);
    writer.addCommand(
        instanceRecord.getProcessInstanceId(),
        ProcessInstanceLifeCycle.ACTIVATED,
        requestId,
        instanceRecord);
  }
}
