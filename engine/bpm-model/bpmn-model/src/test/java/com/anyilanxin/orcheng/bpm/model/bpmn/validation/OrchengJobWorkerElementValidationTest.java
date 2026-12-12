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
package com.anyilanxin.orcheng.bpm.model.bpmn.validation;

import com.anyilanxin.orcheng.bpm.model.bpmn.Bpmn;
import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.AbstractFlowNodeBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.AbstractThrowEventBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.OrchengJobWorkerElementBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.StartEventBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.Consumer;
import java.util.stream.Stream;

import static com.anyilanxin.orcheng.bpm.model.bpmn.validation.ExpectedValidationResult.expect;

public class OrchengJobWorkerElementValidationTest {

    @ParameterizedTest
    @MethodSource("jobWorkerElementBuilderProvider")
    @DisplayName("element with static job type and retries")
    void validStaticJobTypeAndRetries(final BpmnElementBuilder elementBuilder) {

        final BpmnModelInstance process =
                processWithJobWorkerElement(
                  elementBuilder, element -> element.orchengJobType("service").orchengJobRetries("5"));

        ProcessValidationUtil.assertThatProcessIsValid(process);
    }

    @ParameterizedTest
    @MethodSource("jobWorkerElementBuilderProvider")
    @DisplayName("element with job type and retries expression")
    void validJobTypeAndRetriesExpression(final BpmnElementBuilder elementBuilder) {

        final BpmnModelInstance process =
                processWithJobWorkerElement(
                        elementBuilder,
                        element ->
                                element
                                  .orchengJobTypeExpression("serviceType")
                                  .orchengJobRetriesExpression("jobRetries"));

        ProcessValidationUtil.assertThatProcessIsValid(process);
    }

    @ParameterizedTest
    @MethodSource("jobWorkerElementBuilderProvider")
    @DisplayName("element without job type or publish message")
    void missingJobTypeOrPublishMessage(final BpmnElementBuilder elementBuilder) {
        String message =
          "Must have either one 'orcheng:publishMessage' or one 'orcheng:taskDefinition' extension element";
        if ("serviceTask".equals(elementBuilder.getElementType())) {
          message = "Must have exactly one 'orcheng:taskDefinition' extension element";
        }
        final BpmnModelInstance process = processWithJobWorkerElement(elementBuilder, element -> {
        });

        ProcessValidationUtil.assertThatProcessHasViolations(process, expect("task", message));
    }

    @ParameterizedTest
    @MethodSource("jobWorkerElementBuilderProvider")
    @DisplayName("element with empty job type")
    void emptyJobType(final BpmnElementBuilder elementBuilder) {

        final BpmnModelInstance process =
          processWithJobWorkerElement(elementBuilder, element -> element.orchengJobType(""));

        ProcessValidationUtil.assertThatProcessHasViolations(
                process,
          expect(OrchengTaskDefinition.class, "Attribute 'type' must be present and not empty"));
    }

    private BpmnModelInstance processWithJobWorkerElement(
            final BpmnElementBuilder elementBuilder,
            final Consumer<OrchengJobWorkerElementBuilder<?>> elementModifier) {

        final StartEventBuilder processBuilder = Bpmn.createExecutableProcess("process").startEvent();
        final AbstractFlowNodeBuilder<?, ?> jobWorkerElementBuilder =
                elementBuilder.build(processBuilder).id("task");

      elementModifier.accept((OrchengJobWorkerElementBuilder<?>) jobWorkerElementBuilder);

        return jobWorkerElementBuilder.done();
    }

    private static Stream<BpmnElementBuilder> jobWorkerElementBuilderProvider() {
        return Stream.of(
                BpmnElementBuilder.of("serviceTask", AbstractFlowNodeBuilder::serviceTask),
                BpmnElementBuilder.of("sendTask", AbstractFlowNodeBuilder::sendTask),
                BpmnElementBuilder.of(
                        "message end event",
                        process ->
                                process.endEvent("message", AbstractThrowEventBuilder::messageEventDefinition)),
                BpmnElementBuilder.of(
                        "intermediate message throw event",
                        process ->
                                process.intermediateThrowEvent(
                                        "message", AbstractThrowEventBuilder::messageEventDefinition)));
    }
}
