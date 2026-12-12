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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.*;
import com.anyilanxin.orcheng.bpm.model.xml.instance.ModelElementInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

class UserTaskBuilderTest {

    @Test
    void testUserTaskAssigneeCanBeSet() {
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengAssignee("user1"))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengAssignmentDefinition.class))
                .hasSize(1)
                .extracting(OrchengAssignmentDefinition::getAssignee)
                .containsExactly("user1");
    }

    @Test
    void testUserTaskCandidateGroupsCanBeSet() {
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengCandidateGroups("role1"))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengAssignmentDefinition.class))
                .hasSize(1)
                .extracting(OrchengAssignmentDefinition::getCandidateGroups)
                .containsExactly("role1");
    }

    @Test
    void testUserTaskCandidateUsersCanBeSet() {
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengCandidateUsers("user1"))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengAssignmentDefinition.class))
                .hasSize(1)
                .extracting(OrchengAssignmentDefinition::getCandidateUsers)
                .containsExactly("user1");
    }

    @Test
    void shouldSetDueDateOnUserTask() {
        final String dueDate = "2023-02-24T14:29:00Z";
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengDueDate(dueDate))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengTaskSchedule.class))
                .hasSize(1)
                .extracting(OrchengTaskSchedule::getDueDate)
                .containsExactly(dueDate);
    }

    @Test
    void shouldSetFollowUpDateOnUserTask() {
        final String followUpDate = "2023-02-24T14:29:00Z";
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengFollowUpDate(followUpDate))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengTaskSchedule.class))
                .hasSize(1)
                .extracting(OrchengTaskSchedule::getFollowUpDate)
                .containsExactly(followUpDate);
    }

    @Test
    void shouldSetAllExistingUserTaskProperties() {
        final String dueDate = "2023-02-24T14:29:00Z";
        final String followUpDate = "2023-02-24T14:29:00Z";
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask(
                                "userTask1",
                                b ->
                                        b.orchengAssignee("user1")
                                                .orchengCandidateGroups("role1")
                                                .orchengCandidateUsers("user2"))
                        .orchengDueDate(dueDate)
                        .orchengFollowUpDate(followUpDate)
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengAssignmentDefinition.class))
                .hasSize(1)
                .extracting(
                        OrchengAssignmentDefinition::getAssignee,
                        OrchengAssignmentDefinition::getCandidateGroups,
                        OrchengAssignmentDefinition::getCandidateUsers)
                .containsExactly(tuple("user1", "role1", "user2"));
        assertThat(extensionElements.getChildElementsByType(OrchengTaskSchedule.class))
                .hasSize(1)
                .extracting(OrchengTaskSchedule::getDueDate, OrchengTaskSchedule::getFollowUpDate)
                .containsExactly(tuple(dueDate, followUpDate));
    }

    @Test
    void testUserTaskFormIdNotNull() {
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1")
                        .orchengUserTaskForm("{}")
                        .endEvent()
                        .done();

        final Collection<OrchengUserTaskForm> orchengUserTaskForms =
                instance.getModelElementsByType(OrchengUserTaskForm.class);

        assertThat(orchengUserTaskForms).hasSize(1);
        final OrchengUserTaskForm orchengUserTaskForm = orchengUserTaskForms.iterator().next();
        assertThat(orchengUserTaskForm.getId()).isNotEmpty();
    }

    @Test
    void shouldApplyPriorityDefinitionViaOrchengUserTask() {
        // orcheng:userTask 标记元素已拔除（引擎只有一种用户任务）：orchengUserTask() 仅保留缺省优先级定义装配
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1")
                        .orchengUserTask()
                        .orchengUserTask()
                        .endEvent()
                        .done();

        final Collection<OrchengPriorityDefinition> priorities =
                instance.getModelElementsByType(OrchengPriorityDefinition.class);

        assertThat(priorities).hasSize(1);
    }

    @Test
    void shouldSetAllExistingUserTaskPropertiesForOrchengUserTask() {
        final String dueDate = "2023-02-24T14:29:00Z";
        final String followUpDate = "2023-02-24T14:29:00Z";
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask(
                                "userTask1",
                                b ->
                                        b.orchengAssignee("user1")
                                                .orchengCandidateGroups("role1")
                                                .orchengCandidateUsers("user2"))
                        .orchengDueDate(dueDate)
                        .orchengFollowUpDate(followUpDate)
                        .orchengUserTask()
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengAssignmentDefinition.class))
                .hasSize(1)
                .extracting(
                        OrchengAssignmentDefinition::getAssignee,
                        OrchengAssignmentDefinition::getCandidateGroups,
                        OrchengAssignmentDefinition::getCandidateUsers)
                .containsExactly(tuple("user1", "role1", "user2"));
        assertThat(extensionElements.getChildElementsByType(OrchengTaskSchedule.class))
                .hasSize(1)
                .extracting(OrchengTaskSchedule::getDueDate, OrchengTaskSchedule::getFollowUpDate)
                .containsExactly(tuple(dueDate, followUpDate));
    }

    @ParameterizedTest
    @EnumSource(OrchengBindingType.class)
    void shouldSetFormBindingType(final OrchengBindingType bindingType) {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1")
                        .orchengFormBindingType(bindingType)
                        .endEvent()
                        .done();

        // then
        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengFormDefinition.class))
                .hasSize(1)
                .extracting(OrchengFormDefinition::getBindingType)
                .containsExactly(bindingType);
    }

    @Test
    void shouldSetFormVersionTag() {
        // when
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask")
                        .orchengFormVersionTag("v1")
                        .endEvent()
                        .done();

        // then
        final ModelElementInstance userTask = instance.getModelElementById("userTask");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengFormDefinition.class))
                .hasSize(1)
                .extracting(OrchengFormDefinition::getVersionTag)
                .containsExactly("v1");
    }

    @Test
    void shouldSetPriorityOnOrchengUserTask() {
        final String priority = "20";
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", task -> task.orchengUserTask().orchengTaskPriority(priority))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengPriorityDefinition.class))
                .hasSize(1)
                .extracting(OrchengPriorityDefinition::getPriority)
                .containsExactly(priority);
    }

    @Test
    void shouldSetDefaultPriorityOnOrchengUserTask() {
        final BpmnModelInstance instance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask("userTask1", AbstractUserTaskBuilder::orchengUserTask)
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = instance.getModelElementById("userTask1");
        final ExtensionElements extensionElements =
                (ExtensionElements) userTask.getUniqueChildElementByType(ExtensionElements.class);
        assertThat(extensionElements.getChildElementsByType(OrchengPriorityDefinition.class))
                .hasSize(1)
                .extracting(OrchengPriorityDefinition::getPriority)
                .containsExactly(OrchengPriorityDefinition.DEFAULT_LITERAL_PRIORITY);
    }
}
