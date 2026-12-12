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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.CallActivity;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengCalledElement;

/**
 * @author Sebastian Menski
 */
public class AbstractCallActivityBuilder<B extends AbstractCallActivityBuilder<B>>
    extends AbstractActivityBuilder<B, CallActivity> {

  protected AbstractCallActivityBuilder(
      final BpmnModelInstance modelInstance, final CallActivity element, final Class<?> selfType) {
    super(modelInstance, element, selfType);
  }

  /**
   * Sets the called element
   *
   * @param calledElement the process to call
   * @return the builder object
   */
  public B calledElement(final String calledElement) {
    element.setCalledElement(calledElement);
    return myself;
  }

  public B orchengProcessId(final String processId) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setProcessId(processId);
    return myself;
  }

  public B orchengProcessIdExpression(final String processIdExpression) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setProcessId(asOrchengExpression(processIdExpression));
    return myself;
  }

  public B orchengPropagateAllChildVariables(final boolean propagateAllChildVariables) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setPropagateAllChildVariablesEnabled(propagateAllChildVariables);
    return myself;
  }

  public B orchengPropagateAllParentVariables(final boolean propagateAllParentVariables) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setPropagateAllParentVariablesEnabled(propagateAllParentVariables);
    return myself;
  }

  public B orchengBindingType(final OrchengBindingType bindingType) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setBindingType(bindingType);
    return myself;
  }

  public B orchengVersionTag(final String versionTag) {
    final OrchengCalledElement calledElement =
        getCreateSingleExtensionElement(OrchengCalledElement.class);
    calledElement.setVersionTag(versionTag);
    return myself;
  }
}
