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

import com.anyilanxin.orcheng.bpm.model.bpmn.Bpmn;
import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ExtensionElements;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListener;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListeners;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskDefinition;
import com.anyilanxin.orcheng.bpm.model.xml.instance.ModelElementInstance;
import org.junit.jupiter.api.Test;

import java.util.Collection;

import static com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListenerEventType.end;
import static com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListenerEventType.start;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

public class ServiceTaskBuilderTest {

    @Test
    void shouldSetServiceTaskPropertiesAsExpression() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .serviceTask(
                                "task",
                                task ->
                                        task.orchengJobTypeExpression("expressionType")
                                                .orchengJobRetriesExpression("expressionRetries"))
                        .done();

        // then
        final ModelElementInstance serviceTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) serviceTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengTaskDefinition.class))
                .hasSize(1)
                .extracting(OrchengTaskDefinition::getType, OrchengTaskDefinition::getRetries)
                .containsExactly(tuple("=expressionType", "=expressionRetries"));
    }

    @Test
    void shouldDefineExecutionListenersForServiceTask() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .serviceTask(
                                "task",
                                task ->
                                        task.orchengJobType("service_task_type")
                                                .orchengJobRetries("6")
                                                .orchengStartExecutionListener("el_start_type_1")
                                                .orchengStartExecutionListener("el_start_type_2", "2")
                                                .orchengEndExecutionListener("el_end_type_1", "5")
                                                .orchengEndExecutionListener("el_end_type_2"))
                        .done();

        // then
        final ModelElementInstance serviceTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) serviceTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengTaskDefinition.class))
                .hasSize(1)
                .extracting(OrchengTaskDefinition::getType, OrchengTaskDefinition::getRetries)
                .containsExactly(tuple("service_task_type", "6"));
        assertThat(getExecutionListeners(serviceTask))
                .hasSize(4)
                .extracting(
                        OrchengExecutionListener::getEventType,
                        OrchengExecutionListener::getType,
                        OrchengExecutionListener::getRetries)
                .containsExactly(
                        tuple(start, "el_start_type_1", OrchengExecutionListener.DEFAULT_RETRIES),
                        tuple(start, "el_start_type_2", "2"),
                        tuple(end, "el_end_type_1", "5"),
                        tuple(end, "el_end_type_2", OrchengExecutionListener.DEFAULT_RETRIES));
    }

    private Collection<OrchengExecutionListener> getExecutionListeners(
            final ModelElementInstance elementInstance) {
        return elementInstance
                .getUniqueChildElementByType(ExtensionElements.class)
                .getUniqueChildElementByType(OrchengExecutionListeners.class)
                .getChildElementsByType(OrchengExecutionListener.class);
    }
}
