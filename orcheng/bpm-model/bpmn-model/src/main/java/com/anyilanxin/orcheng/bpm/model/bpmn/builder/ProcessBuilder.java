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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.IntermediateCatchEvent;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.Process;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.StartEvent;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.SubProcess;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.bpmndi.BpmnShape;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.dc.Bounds;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengVersionTag;
import java.util.Collection;
import java.util.function.Consumer;

/**
 * @author Sebastian Menski
 */
public class ProcessBuilder extends AbstractProcessBuilder<ProcessBuilder>
    implements OrchengExecutionListenersBuilder<ProcessBuilder> {

  private final OrchengExecutionListenersBuilder<ProcessBuilder> orchengExecutionListenersBuilder;

  public ProcessBuilder(final BpmnModelInstance modelInstance, final Process process) {
    super(modelInstance, process, ProcessBuilder.class);
    orchengExecutionListenersBuilder = new OrchengExecutionListenersBuilderImpl<>(myself);
  }

  public StartEventBuilder startEvent() {
    return startEvent(null);
  }

  public StartEventBuilder startEvent(final String id) {
    final StartEvent start = createChild(StartEvent.class, id);
    final BpmnShape bpmnShape = createBpmnShape(start);
    setCoordinates(bpmnShape);
    return start.builder();
  }

  public EventSubProcessBuilder eventSubProcess() {
    return eventSubProcess(null);
  }

  public EventSubProcessBuilder eventSubProcess(final String id) {
    // Create a subprocess, triggered by an event, and add it to modelInstance
    final SubProcess subProcess = createChild(SubProcess.class, id);
    subProcess.setTriggeredByEvent(true);

    // Create Bpmn shape so subprocess will be drawn
    final BpmnShape targetBpmnShape = createBpmnShape(subProcess);
    // find the lowest shape in the process
    // place event sub process underneath
    setEventCoordinates(targetBpmnShape);

    resizeBpmnShape(targetBpmnShape);

    return new EventSubProcessBuilder(modelInstance, subProcess);
  }

  public ProcessBuilder eventSubProcess(
      final String id, final Consumer<EventSubProcessBuilder> consumer) {
    final EventSubProcessBuilder builder = eventSubProcess(id);
    consumer.accept(builder);
    return this;
  }

  public IntermediateCatchEventBuilder linkCatchEvent() {
    return linkCatchEvent(null);
  }

  public IntermediateCatchEventBuilder linkCatchEvent(final String id) {
    final IntermediateCatchEvent catchEvent = createChild(IntermediateCatchEvent.class, id);
    final BpmnShape bpmnShape = createBpmnShape(catchEvent);
    setEventCoordinates(bpmnShape);
    resizeBpmnShape(bpmnShape);
    return catchEvent.builder();
  }

  @Override
  protected void setCoordinates(final BpmnShape targetBpmnShape) {
    final Bounds bounds = targetBpmnShape.getBounds();
    bounds.setX(100);
    // Y coordinate is 36 lower than X. This is because the start event will have a height of 36.
    // This shape is already added to the model, so the getLowestHeight will add these 36 pixels.
    bounds.setY(64 + getLowestHeight());
  }

  protected void setEventCoordinates(final BpmnShape targetBpmnShape) {
    final Bounds targetBounds = targetBpmnShape.getBounds();
    final double yCoord = getLowestHeight() + 50.0;
    final double xCoord = 100.0;

    // move target
    targetBounds.setY(yCoord);
    targetBounds.setX(xCoord);
  }

  private double getLowestHeight() {
    double lowestheight = 0;

    // find the lowest element in the model
    final Collection<BpmnShape> allShapes = modelInstance.getModelElementsByType(BpmnShape.class);
    for (final BpmnShape shape : allShapes) {
      final Bounds bounds = shape.getBounds();
      final double bottom = bounds.getY() + bounds.getHeight();
      if (bottom > lowestheight) {
        lowestheight = bottom;
      }
    }
    return lowestheight;
  }

  @Override
  public ProcessBuilder orchengStartExecutionListener(final String type, final String retries) {
    return orchengExecutionListenersBuilder.orchengStartExecutionListener(type, retries);
  }

  @Override
  public ProcessBuilder orchengStartExecutionListener(final String type) {
    return orchengExecutionListenersBuilder.orchengStartExecutionListener(type);
  }

  @Override
  public ProcessBuilder orchengEndExecutionListener(final String type, final String retries) {
    return orchengExecutionListenersBuilder.orchengEndExecutionListener(type, retries);
  }

  @Override
  public ProcessBuilder orchengEndExecutionListener(final String type) {
    return orchengExecutionListenersBuilder.orchengEndExecutionListener(type);
  }

  @Override
  public ProcessBuilder orchengExecutionListener(
      final Consumer<ExecutionListenerBuilder> executionListenerBuilderConsumer) {
    return orchengExecutionListenersBuilder.orchengExecutionListener(
        executionListenerBuilderConsumer);
  }

  public ProcessBuilder versionTag(final String value) {
    addExtensionElement(OrchengVersionTag.class, versionTag -> versionTag.setValue(value));
    return this;
  }
}
