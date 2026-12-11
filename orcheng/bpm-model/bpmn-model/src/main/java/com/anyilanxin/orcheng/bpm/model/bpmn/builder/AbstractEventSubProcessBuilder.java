/*
 * Copyright © 2017 camunda services GmbH (info@camunda.com)
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.anyilanxin.orcheng.bpm.model.bpmn.builder;

import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.StartEvent;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.SubProcess;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.bpmndi.BpmnShape;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.dc.Bounds;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengInput;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengIoMapping;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengOutput;
import java.util.function.Consumer;

public class AbstractEventSubProcessBuilder<B extends AbstractEventSubProcessBuilder<B>>
    extends AbstractFlowElementBuilder<B, SubProcess>
    implements OrchengVariablesMappingBuilder<B>, OrchengExecutionListenersBuilder<B> {

  private final OrchengExecutionListenersBuilder<B> orchengExecutionListenersBuilder;

  protected AbstractEventSubProcessBuilder(
      final BpmnModelInstance modelInstance, final SubProcess element, final Class<?> selfType) {
    super(modelInstance, element, selfType);
    orchengExecutionListenersBuilder = new OrchengExecutionListenersBuilderImpl<>(myself);
  }

  public StartEventBuilder startEvent() {
    return startEvent(null);
  }

  public StartEventBuilder startEvent(final String id) {
    final StartEvent start = createChild(StartEvent.class, id);

    final BpmnShape startShape = createBpmnShape(start);
    final BpmnShape subProcessShape = findBpmnShape(getElement());

    if (subProcessShape != null) {
      final Bounds subProcessBounds = subProcessShape.getBounds();
      final Bounds startBounds = startShape.getBounds();

      final double subProcessX = subProcessBounds.getX();
      final double subProcessY = subProcessBounds.getY();
      final double subProcessHeight = subProcessBounds.getHeight();
      final double startHeight = startBounds.getHeight();

      startBounds.setX(subProcessX + SPACE);
      startBounds.setY(subProcessY + subProcessHeight / 2 - startHeight / 2);
    }

    return start.builder();
  }

  public StartEventBuilder startEvent(final String id, final Consumer<StartEventBuilder> consumer) {
    final StartEventBuilder builder = startEvent(id);
    consumer.accept(builder);
    return builder;
  }

  @Override
  public B orchengInputExpression(final String sourceExpression, final String target) {
    final String expression = asOrchengExpression(sourceExpression);
    return orchengInput(expression, target);
  }

  @Override
  public B orchengOutputExpression(final String sourceExpression, final String target) {
    final String expression = asOrchengExpression(sourceExpression);
    return orchengOutput(expression, target);
  }

  @Override
  public B orchengInput(final String source, final String target) {
    final OrchengIoMapping ioMapping = getCreateSingleExtensionElement(OrchengIoMapping.class);
    final OrchengInput input = createChild(ioMapping, OrchengInput.class);
    input.setSource(source);
    input.setTarget(target);

    return myself;
  }

  @Override
  public B orchengOutput(final String source, final String target) {
    final OrchengIoMapping ioMapping = getCreateSingleExtensionElement(OrchengIoMapping.class);
    final OrchengOutput input = createChild(ioMapping, OrchengOutput.class);
    input.setSource(source);
    input.setTarget(target);

    return myself;
  }

  @Override
  public B orchengStartExecutionListener(final String type, final String retries) {
    return orchengExecutionListenersBuilder.orchengStartExecutionListener(type, retries);
  }

  @Override
  public B orchengStartExecutionListener(final String type) {
    return orchengExecutionListenersBuilder.orchengStartExecutionListener(type);
  }

  @Override
  public B orchengEndExecutionListener(final String type, final String retries) {
    return orchengExecutionListenersBuilder.orchengEndExecutionListener(type, retries);
  }

  @Override
  public B orchengEndExecutionListener(final String type) {
    return orchengExecutionListenersBuilder.orchengEndExecutionListener(type);
  }

  @Override
  public B orchengExecutionListener(
      final Consumer<ExecutionListenerBuilder> executionListenerBuilderConsumer) {
    return orchengExecutionListenersBuilder.orchengExecutionListener(
        executionListenerBuilderConsumer);
  }
}
