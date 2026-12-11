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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.Event;
import java.util.function.Consumer;

/**
 * @author Sebastian Menski
 */
public abstract class AbstractEventBuilder<B extends AbstractEventBuilder<B, E>, E extends Event>
    extends AbstractFlowNodeBuilder<B, E> implements OrchengExecutionListenersBuilder<B> {

  private final OrchengExecutionListenersBuilder<B> orchengExecutionListenersBuilder;

  protected AbstractEventBuilder(
      final BpmnModelInstance modelInstance, final E element, final Class<?> selfType) {
    super(modelInstance, element, selfType);
    orchengExecutionListenersBuilder = new OrchengExecutionListenersBuilderImpl<>(myself);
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
