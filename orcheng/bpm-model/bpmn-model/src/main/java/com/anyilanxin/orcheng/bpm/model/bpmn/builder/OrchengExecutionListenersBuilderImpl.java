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

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListener;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListenerEventType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListeners;
import java.util.function.Consumer;

public class OrchengExecutionListenersBuilderImpl<B extends AbstractBaseElementBuilder<?, ?>>
    implements OrchengExecutionListenersBuilder<B> {

  private final B elementBuilder;

  public OrchengExecutionListenersBuilderImpl(final B elementBuilder) {
    this.elementBuilder = elementBuilder;
  }

  @Override
  public B orchengStartExecutionListener(final String type, final String retries) {
    final OrchengExecutionListener listener = createOrchengExecutionListener();
    listener.setEventType(OrchengExecutionListenerEventType.start);
    listener.setType(type);
    listener.setRetries(retries);

    return elementBuilder;
  }

  @Override
  public B orchengStartExecutionListener(final String type) {
    return orchengStartExecutionListener(type, OrchengExecutionListener.DEFAULT_RETRIES);
  }

  @Override
  public B orchengEndExecutionListener(final String type, final String retries) {
    final OrchengExecutionListener listener = createOrchengExecutionListener();
    listener.setEventType(OrchengExecutionListenerEventType.end);
    listener.setType(type);
    listener.setRetries(retries);

    return elementBuilder;
  }

  @Override
  public B orchengEndExecutionListener(final String type) {
    return orchengEndExecutionListener(type, OrchengExecutionListener.DEFAULT_RETRIES);
  }

  @Override
  public B orchengExecutionListener(
      final Consumer<ExecutionListenerBuilder> executionListenerBuilderConsumer) {
    final OrchengExecutionListener listener = createOrchengExecutionListener();
    final ExecutionListenerBuilder builder = new ExecutionListenerBuilder(listener, elementBuilder);

    executionListenerBuilderConsumer.accept(builder);

    return elementBuilder;
  }

  private OrchengExecutionListener createOrchengExecutionListener() {
    final OrchengExecutionListeners executionListeners =
        elementBuilder.getCreateSingleExtensionElement(OrchengExecutionListeners.class);
    return elementBuilder.createChild(executionListeners, OrchengExecutionListener.class);
  }
}
