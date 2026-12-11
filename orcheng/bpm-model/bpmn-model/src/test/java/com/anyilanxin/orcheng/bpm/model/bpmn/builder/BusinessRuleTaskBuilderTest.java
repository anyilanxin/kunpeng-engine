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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengCalledDecision;
import com.anyilanxin.orcheng.bpm.model.xml.instance.ModelElementInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

public class BusinessRuleTaskBuilderTest {

    @Test
    void shouldSetDecisionId() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask("task", task -> task.orchengCalledDecisionId("decision-id-1"))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getDecisionId)
                .containsExactly("decision-id-1");
    }

    @Test
    void shouldSetDecisionIdExpression() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask(
                                "task", task -> task.orchengCalledDecisionIdExpression("decisionIdExpr"))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getDecisionId)
                .containsExactly("=decisionIdExpr");
    }

    @Test
    void shouldSetResultVariable() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask("task", task -> task.orchengResultVariable("result"))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getResultVariable)
                .containsExactly("result");
    }

    @Test
    void shouldSetDecisionIdAndResultVariable() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask(
                                "task",
                                task -> task.orchengCalledDecisionId("decision-id-1").orchengResultVariable("result"))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getDecisionId, OrchengCalledDecision::getResultVariable)
                .containsExactly(tuple("decision-id-1", "result"));
    }

    @ParameterizedTest
    @EnumSource(OrchengBindingType.class)
    void shouldSetBindingType(final OrchengBindingType bindingType) {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask("task", task -> task.orchengBindingType(bindingType))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getBindingType)
                .containsExactly(bindingType);
    }

    @Test
    void shouldSetVersionTag() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .businessRuleTask("task", task -> task.orchengVersionTag("v1"))
                        .done();

        // then
        final ModelElementInstance businessRuleTask = instance.getModelElementById("task");
        final ExtensionElements extensionElements =
                (ExtensionElements) businessRuleTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengCalledDecision.class))
                .hasSize(1)
                .extracting(OrchengCalledDecision::getVersionTag)
                .containsExactly("v1");
    }
}
