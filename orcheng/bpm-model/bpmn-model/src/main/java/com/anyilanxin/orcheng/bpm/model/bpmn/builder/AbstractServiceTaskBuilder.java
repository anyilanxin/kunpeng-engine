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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ServiceTask;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengLinkedResource;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengLinkedResources;
import java.util.function.Consumer;

/**
 * @author Sebastian Menski
 */
public abstract class AbstractServiceTaskBuilder<B extends AbstractServiceTaskBuilder<B>>
    extends AbstractJobWorkerTaskBuilder<B, ServiceTask> {

  protected AbstractServiceTaskBuilder(
      final BpmnModelInstance modelInstance, final ServiceTask element, final Class<?> selfType) {
    super(modelInstance, element, selfType);
  }

  /**
   * Sets the implementation of the build service task.
   *
   * @param implementation the implementation to set
   * @return the builder object
   */
  public B implementation(final String implementation) {
    element.setImplementation(implementation);
    return myself;
  }

  public B orchengLinkedResources(
      final Consumer<LinkedResourceBuilder> linkedResourceBuilderConsumer) {
    final OrchengLinkedResource linkedResource = createLinkedResourceElement();
    linkedResource.setBindingType(OrchengBindingType.latest);

    final LinkedResourceBuilder builder = new LinkedResourceBuilder(linkedResource, myself);
    linkedResourceBuilderConsumer.accept(builder);
    return myself;
  }

  private OrchengLinkedResource createLinkedResourceElement() {
    final OrchengLinkedResources linkedResources =
        myself.getCreateSingleExtensionElement(OrchengLinkedResources.class);
    return myself.createChild(linkedResources, OrchengLinkedResource.class);
  }
}
