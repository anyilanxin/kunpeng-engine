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

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengInput;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengIoMapping;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengOutput;

public class OrchengVariableMappingBuilderImpl<B extends AbstractBaseElementBuilder<?, ?>>
    implements OrchengVariablesMappingBuilder<B> {

  private final B elementBuilder;

  public OrchengVariableMappingBuilderImpl(final B elementBuilder) {
    this.elementBuilder = elementBuilder;
  }

  @Override
  public B orchengInputExpression(final String sourceExpression, final String target) {
    final String expression = elementBuilder.asOrchengExpression(sourceExpression);
    return orchengInput(expression, target);
  }

  @Override
  public B orchengOutputExpression(final String sourceExpression, final String target) {
    final String expression = elementBuilder.asOrchengExpression(sourceExpression);
    return orchengOutput(expression, target);
  }

  @Override
  public B orchengInput(final String source, final String target) {
    final OrchengIoMapping ioMapping =
        elementBuilder.getCreateSingleExtensionElement(OrchengIoMapping.class);
    final OrchengInput input = elementBuilder.createChild(ioMapping, OrchengInput.class);
    input.setSource(source);
    input.setTarget(target);

    return elementBuilder;
  }

  @Override
  public B orchengOutput(final String source, final String target) {
    final OrchengIoMapping ioMapping =
        elementBuilder.getCreateSingleExtensionElement(OrchengIoMapping.class);
    final OrchengOutput input = elementBuilder.createChild(ioMapping, OrchengOutput.class);
    input.setSource(source);
    input.setTarget(target);

    return elementBuilder;
  }
}
