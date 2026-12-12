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

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListener;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListenerEventType;

public class TaskListenerBuilder {

  private final OrchengTaskListener element;
  private final AbstractBaseElementBuilder<?, ?> elementBuilder;

  protected TaskListenerBuilder(
      final OrchengTaskListener element, final AbstractBaseElementBuilder<?, ?> elementBuilder) {
    this.element = element;
    this.elementBuilder = elementBuilder;
  }

  public TaskListenerBuilder eventType(final OrchengTaskListenerEventType eventType) {
    element.setEventType(eventType);
    return this;
  }

  public TaskListenerBuilder creating() {
    return eventType(OrchengTaskListenerEventType.creating);
  }

  public TaskListenerBuilder updating() {
    return eventType(OrchengTaskListenerEventType.updating);
  }

  public TaskListenerBuilder assigning() {
    return eventType(OrchengTaskListenerEventType.assigning);
  }

  public TaskListenerBuilder completing() {
    return eventType(OrchengTaskListenerEventType.completing);
  }

  public TaskListenerBuilder canceling() {
    return eventType(OrchengTaskListenerEventType.canceling);
  }

  public TaskListenerBuilder type(final String type) {
    element.setType(type);
    return this;
  }

  public TaskListenerBuilder typeExpression(final String typeExpression) {
    return type(elementBuilder.asOrchengExpression(typeExpression));
  }

  public TaskListenerBuilder retries(final String retries) {
    element.setRetries(retries);
    return this;
  }

  public TaskListenerBuilder retriesExpression(final String retriesExpression) {
    return retries(elementBuilder.asOrchengExpression(retriesExpression));
  }
}
