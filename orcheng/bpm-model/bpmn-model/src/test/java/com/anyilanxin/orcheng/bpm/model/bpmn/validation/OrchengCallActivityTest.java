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
import com.anyilanxin.orcheng.bpm.model.bpmn.impl.OrchengConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengCalledElement;
import org.junit.runners.Parameterized.Parameters;

import static com.anyilanxin.orcheng.bpm.model.bpmn.validation.ExpectedValidationResult.expect;
import static java.util.Collections.singletonList;

public class OrchengCallActivityTest extends AbstractOrchengValidationTest {

    @Parameters(name = "{index}: {1}")
    public static Object[][] parameters() {
        return new Object[][]{
                {
                        Bpmn.createExecutableProcess("process").startEvent().callActivity("call").done(),
                        singletonList(
                          expect("call", "Must have exactly one 'orcheng:calledElement' extension element"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                          .callActivity("call", c -> c.orchengProcessId(null))
                                .endEvent()
                                .done(),
                        singletonList(
                          expect(OrchengCalledElement.class, "Attribute 'processId' must be present and not empty"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                        "call",
                                        c ->
                                          c.orchengProcessId("x")
                                                        .getElement()
                                            .getSingleExtensionElement(OrchengCalledElement.class)
                                            .setAttributeValue(OrchengConstants.ATTRIBUTE_BINDING_TYPE, "foo"))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'bindingType' must be one of: deployment, latest, versionTag"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                  "call", c -> c.orchengProcessId("x").orchengBindingType(OrchengBindingType.versionTag))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                        "call",
                                        c ->
                                          c.orchengProcessId("x")
                                            .orchengBindingType(OrchengBindingType.versionTag)
                                            .orchengVersionTag(""))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                        "call",
                                        c ->
                                          c.orchengProcessId("x")
                                            .orchengBindingType(OrchengBindingType.versionTag)
                                            .orchengVersionTag(" "))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                        "call",
                                        c ->
                                          c.orchengProcessId("x")
                                            .orchengBindingType(OrchengBindingType.deployment)
                                            .orchengVersionTag("v1.0"))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                                .callActivity(
                                        "call",
                                        c ->
                                          c.orchengProcessId("x")
                                            .orchengBindingType(OrchengBindingType.latest)
                                            .orchengVersionTag("v1.0"))
                                .endEvent()
                                .done(),
                        singletonList(
                                expect(
                                  OrchengCalledElement.class,
                                        "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                          .callActivity("call", c -> c.orchengProcessId("x"))
                                .endEvent()
                                .done(),
                        valid()
                },
                {
                        Bpmn.createExecutableProcess("process")
                                .startEvent()
                          .callActivity("call", c -> c.orchengProcessIdExpression("y"))
                                .endEvent()
                                .done(),
                        valid()
                },
        };
    }
}
