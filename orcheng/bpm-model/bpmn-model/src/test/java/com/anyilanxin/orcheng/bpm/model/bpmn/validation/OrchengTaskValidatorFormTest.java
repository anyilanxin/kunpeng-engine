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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengFormDefinition;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengUserTaskForm;
import org.junit.runners.Parameterized.Parameters;

import java.util.Arrays;

import static com.anyilanxin.orcheng.bpm.model.bpmn.validation.ExpectedValidationResult.expect;
import static java.util.Collections.EMPTY_LIST;
import static java.util.Collections.singletonList;

public class OrchengTaskValidatorFormTest extends AbstractOrchengValidationTest {

  @Parameters(name = "{index}: {1}")
  public static Object[][] parameters() {
    return new Object[][] {
      /////////////////////////////////////////////////////////////////////////////////////////////
      //////////////////////////////// Job-based user tasks ///////////////////////////////////////
      /////////////////////////////////////////////////////////////////////////////////////////////
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("")
          .orchengFormKey("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("")
          .orchengFormKey("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
          .orchengFormKey("form-key")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("form-key")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
          .orchengFormKey("form-key")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId(" ")
          .orchengFormKey("form-key")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
          .orchengFormKey(" ")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId(" ")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
          .orchengExternalFormReference(" ")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey(" ")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("form-key")
          .orchengExternalFormReference(" ")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengExternalFormReference(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengExternalFormReference("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTaskForm("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengUserTaskForm.class,
                "User task form text content has to be present and not empty"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormId("form-id")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengFormKey("form-key")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, formKey' must be present and not blank"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId")
                        .getElement()
                    .getSingleExtensionElement(OrchengFormDefinition.class)
                    .setAttributeValue(OrchengConstants.ATTRIBUTE_BINDING_TYPE, "foo"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'bindingType' must be one of: deployment, latest, versionTag"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId").orchengFormBindingType(OrchengBindingType.versionTag))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.versionTag)
                    .orchengFormVersionTag(""))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.versionTag)
                    .orchengFormVersionTag(" "))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.deployment)
                    .orchengFormVersionTag("v1.0"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.latest)
                    .orchengFormVersionTag("v1.0"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
      },
      /////////////////////////////////////////////////////////////////////////////////////////////
      ////////////////////////////////// Native user tasks ////////////////////////////////////////
      /////////////////////////////////////////////////////////////////////////////////////////////
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("")
          .orchengFormKey("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("")
          .orchengFormKey("")
          .orchengExternalFormReference("")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("form-id")
          .orchengFormKey("form-key")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("form-id")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey("form-key")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("form-id")
          .orchengFormKey("form-key")
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengExternalFormReference(" ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengExternalFormReference("  ")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengUserTaskForm("")
            .endEvent()
            .done(),
        Arrays.asList(
            expect(
              OrchengUserTaskForm.class,
                "User task form text content has to be present and not empty"),
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormId("form-id")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengFormKey("form-key")
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Exactly one of the attributes 'formId, externalReference' must be present and not blank for native user tasks"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask("task")
          .orchengUserTask()
          .orchengExternalFormReference("reference")
            .endEvent()
            .done(),
        EMPTY_LIST
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                        .getElement()
                    .getSingleExtensionElement(OrchengFormDefinition.class)
                    .setAttributeValue(OrchengConstants.ATTRIBUTE_BINDING_TYPE, "foo"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'bindingType' must be one of: deployment, latest, versionTag"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.versionTag))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.versionTag)
                    .orchengFormVersionTag(""))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.versionTag)
                    .orchengFormVersionTag(" "))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' must be present and not empty if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.deployment)
                    .orchengFormVersionTag("v1.0"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
      },
      {
        Bpmn.createExecutableProcess("process")
            .startEvent()
            .userTask(
                "task",
                task ->
                  task.orchengUserTask()
                    .orchengFormId("formId")
                    .orchengFormBindingType(OrchengBindingType.latest)
                    .orchengFormVersionTag("v1.0"))
            .endEvent()
            .done(),
        singletonList(
            expect(
              OrchengFormDefinition.class,
                "Attribute 'versionTag' may only be used if 'bindingType' is 'versionTag'"))
      },
    };
  }
}
