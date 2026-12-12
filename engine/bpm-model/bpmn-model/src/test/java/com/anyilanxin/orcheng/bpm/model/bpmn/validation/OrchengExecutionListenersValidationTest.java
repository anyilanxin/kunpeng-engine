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
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.AbstractTaskBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.StartEventBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListener;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengExecutionListeners;
import com.anyilanxin.orcheng.bpm.model.xml.impl.util.ReflectUtil;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.function.Function;
import java.util.stream.Stream;

import static com.anyilanxin.orcheng.bpm.model.bpmn.validation.ExpectedValidationResult.expect;

public class OrchengExecutionListenersValidationTest {
    private static final String PROCESS_ID = "process";
    private static final String SERVICE_TASK_TYPE = "service_task_job";
    private static final String START_EL_TYPE = "start_execution_listener_job";
    private static final String END_EL_TYPE = "end_execution_listener_job";

    @Test
    @DisplayName("element with ExecutionListeners defined without job `type`")
    void testJobTypeNotDefined() {
        // given
        final BpmnModelInstance process =
                Bpmn.createExecutableProcess(PROCESS_ID)
                        .startEvent()
                        .serviceTask(
                                "task",
                                task ->
                                  task.orchengJobType(SERVICE_TASK_TYPE)
                                    .orchengJobRetries("6")
                                    .orchengStartExecutionListener(null /*job type not defined*/))
                        .endEvent()
                        .done();

        // when/then
        ProcessValidationUtil.assertThatProcessHasViolations(
                process,
          expect(OrchengExecutionListener.class, "Attribute 'type' must be present and not empty"));
    }

    @Test
    @DisplayName("element with ExecutionListeners defined without `eventType`")
    void testEventTypeNotDefined() {
        // given
        final BpmnModelInstance process =
                Bpmn.readModelFromStream(
                        ReflectUtil.getResourceAsStream(
                          "com/anyilanxin/orcheng/bpm/model/bpmn/validation/OrchengExecutionListenersValidationTest.testEventTypeNotDefined.bpmn"));

        // when/then
        ProcessValidationUtil.assertThatProcessHasViolations(
          process, expect(OrchengExecutionListener.class, "Attribute 'eventType' must be present"));
    }

    static Stream<Arguments> taskElementProvider() {
        return Stream.of(
                Arguments.of("task", setup(AbstractFlowNodeBuilder::task)),
          Arguments.of("serviceTask", setup(b -> b.serviceTask().orchengJobType(SERVICE_TASK_TYPE))),
          Arguments.of("scriptTask", setup(b -> b.scriptTask().orchengJobType("script_task_job"))),
                Arguments.of(
                        "businessRuleTask",
                  setup(b -> b.businessRuleTask().orchengJobType("business_rule_task_job"))),
                Arguments.of("manualTask", setup(AbstractFlowNodeBuilder::manualTask)),
          Arguments.of("sendTask", setup(b -> b.sendTask().orchengJobType("send_task_job"))),
                Arguments.of(
                        "receiveTask",
                        setup(
                                b ->
                                        b.receiveTask()
                                          .message(mb -> mb.name("message").orchengCorrelationKeyExpression("foo")))),
          Arguments.of("userTask", setup(b -> b.userTask().orchengFormKey("formKey"))));
    }

    private static Function<AbstractFlowNodeBuilder<?, ?>, AbstractTaskBuilder<?, ?>> setup(
            final Function<AbstractFlowNodeBuilder<?, ?>, AbstractTaskBuilder<?, ?>> taskConfigurer) {
        return taskConfigurer;
    }

    @ParameterizedTest(
            name = "validate that ''{0}'' can be configured with execution listeners and pass validation")
    @MethodSource("taskElementProvider")
    void validateExecutionListenersSupportedByTaskElements(
            final String elementType,
            final Function<StartEventBuilder, AbstractTaskBuilder<?, ?>> taskConfigurer) {

        final BpmnModelInstance process =
                taskConfigurer
                        .apply(Bpmn.createExecutableProcess(PROCESS_ID).startEvent())
                        .id(elementType)
                  .orchengStartExecutionListener(START_EL_TYPE)
                  .orchengEndExecutionListener(END_EL_TYPE)
                        .endEvent()
                        .done();

        // when/then
        ProcessValidationUtil.assertThatProcessIsValid(process);
    }

    @Test
    @DisplayName("validate execution listeners are supported only for specified BPMN elements")
    void validateExecutionListenersSupportedOnlyForSpecifiedElements() {
        // given
        final BpmnModelInstance process =
                Bpmn.readModelFromStream(
                        ReflectUtil.getResourceAsStream(
                          "com/anyilanxin/orcheng/bpm/model/bpmn/validation/OrchengExecutionListenersValidationTest.testElementThatNotSupportExecutionListeners.bpmn"));

        // when/then
        ProcessValidationUtil.assertThatProcessHasViolations(
                process,
                expect(
                  OrchengExecutionListeners.class,
                        "Execution listeners are not supported for the 'sequenceFlow' element. "
                                + "Currently, only [process, subProcess, callActivity, adHocSubProcess, task, sendTask, serviceTask, "
                                + "scriptTask, userTask, receiveTask, businessRuleTask, manualTask, startEvent, "
                                + "intermediateThrowEvent, intermediateCatchEvent, boundaryEvent, endEvent, "
                                + "exclusiveGateway, inclusiveGateway, parallelGateway, eventBasedGateway] "
                                + "elements can have execution listeners."));
    }

    @Test
    @DisplayName(
            "element with ExecutionListeners defined with the same `type` but different `eventType`")
    void testExecutionListenersTheSameJobTypeButDifferentEventType() {
        // given
        final BpmnModelInstance process =
                Bpmn.createExecutableProcess(PROCESS_ID)
                        .startEvent()
                        .serviceTask(
                                "task",
                                task ->
                                  task.orchengJobType(SERVICE_TASK_TYPE)
                                    .orchengStartExecutionListener("type_A")
                                    .orchengEndExecutionListener("type_A"))
                        .done();

        // when/then
        ProcessValidationUtil.assertThatProcessIsValid(process);
    }

    @Test
    @DisplayName("element with ExecutionListeners defined with the same `eventType` and `type`")
    void testExecutionListenersWithTheSameEventTypeAndJobType() {
        // given
        final BpmnModelInstance process =
                Bpmn.createExecutableProcess(PROCESS_ID)
                        .startEvent()
                        .serviceTask(
                                "task",
                                task ->
                                  task.orchengJobType(SERVICE_TASK_TYPE)
                                    .orchengJobRetries("6")
                                    .orchengStartExecutionListener("type_A")
                                    .orchengStartExecutionListener("type_A")
                                    .orchengEndExecutionListener("type_A")
                                    .orchengEndExecutionListener("type_b") // unique
                                    .orchengEndExecutionListener("type_B")
                                    .orchengEndExecutionListener("type_B")
                                    .orchengEndExecutionListener("type_B")
                                    .orchengEndExecutionListener(null)
                                    .orchengEndExecutionListener(null))
                        .done();

        // when/then
        ProcessValidationUtil.assertThatProcessHasViolations(
                process,
                expect(
                  OrchengExecutionListeners.class,
                        "Found '3' duplicates based on eventType[end] and type[type_B], these combinations should be unique."),
                expect(
                  OrchengExecutionListeners.class,
                        "Found '2' duplicates based on eventType[end] and type[null], these combinations should be unique."),
                expect(
                  OrchengExecutionListeners.class,
                        "Found '2' duplicates based on eventType[start] and type[type_A], these combinations should be unique."),
          expect(OrchengExecutionListener.class, "Attribute 'type' must be present and not empty"));
    }
}
