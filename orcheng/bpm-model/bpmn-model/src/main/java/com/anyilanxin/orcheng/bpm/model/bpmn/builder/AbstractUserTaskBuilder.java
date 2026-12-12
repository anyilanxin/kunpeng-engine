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

import static com.anyilanxin.orcheng.bpm.model.bpmn.impl.OrchengConstants.USER_TASK_FORM_KEY_BPMN_LOCATION;
import static com.anyilanxin.orcheng.bpm.model.bpmn.impl.OrchengConstants.USER_TASK_FORM_KEY_ORCHENG_FORMS_FORMAT;

import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.UserTask;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.*;
import java.util.function.Consumer;

/**
 * @author Sebastian Menski
 */
public abstract class AbstractUserTaskBuilder<B extends AbstractUserTaskBuilder<B>>
    extends AbstractTaskBuilder<B, UserTask> implements OrchengUserTaskPropertiesBuilder<B> {

  protected AbstractUserTaskBuilder(
      final BpmnModelInstance modelInstance, final UserTask element, final Class<?> selfType) {
    super(modelInstance, element, selfType);
  }

  /**
   * Sets the implementation of the build user task.
   *
   * @param implementation the implementation to set
   * @return the builder object
   */
  public B implementation(final String implementation) {
    element.setImplementation(implementation);
    return myself;
  }

  @Override
  public B orchengFormKey(final String format, final String location, final String id) {
    return orchengFormKey(String.format("%s:%s:%s", format, location, id));
  }

  @Override
  public B orchengFormKey(final String formKey) {
    final OrchengFormDefinition formDefinition =
        getCreateSingleExtensionElement(OrchengFormDefinition.class);
    formDefinition.setFormKey(formKey);
    return myself;
  }

  @Override
  public B orchengUserTaskForm(final String userTaskForm) {
    final OrchengUserTaskForm orchengUserTaskForm = createOrchengUserTaskForm();
    orchengUserTaskForm.setTextContent(userTaskForm);
    return orchengFormKey(
        USER_TASK_FORM_KEY_ORCHENG_FORMS_FORMAT,
        USER_TASK_FORM_KEY_BPMN_LOCATION,
        orchengUserTaskForm.getId());
  }

  @Override
  public B orchengUserTaskForm(final String id, final String userTaskForm) {
    final OrchengUserTaskForm orchengUserTaskForm = createOrchengUserTaskForm();
    orchengUserTaskForm.setId(id);
    orchengUserTaskForm.setTextContent(userTaskForm);
    return orchengFormKey(
        USER_TASK_FORM_KEY_ORCHENG_FORMS_FORMAT, USER_TASK_FORM_KEY_BPMN_LOCATION, id);
  }

  @Override
  public B orchengAssignee(final String assignee) {
    final OrchengAssignmentDefinition assignment =
        myself.getCreateSingleExtensionElement(OrchengAssignmentDefinition.class);
    assignment.setAssignee(assignee);
    return myself;
  }

  @Override
  public B orchengAssigneeExpression(final String expression) {
    return orchengAssignee(asOrchengExpression(expression));
  }

  @Override
  public B orchengCandidateGroups(final String candidateGroups) {
    final OrchengAssignmentDefinition assignment =
        myself.getCreateSingleExtensionElement(OrchengAssignmentDefinition.class);
    assignment.setCandidateGroups(candidateGroups);
    return myself;
  }

  @Override
  public B orchengCandidateGroupsExpression(final String expression) {
    return orchengCandidateGroups(asOrchengExpression(expression));
  }

  @Override
  public B orchengCandidateUsers(final String candidateUsers) {
    final OrchengAssignmentDefinition assignment =
        myself.getCreateSingleExtensionElement(OrchengAssignmentDefinition.class);
    assignment.setCandidateUsers(candidateUsers);
    return myself;
  }

  @Override
  public B orchengCandidateUsersExpression(final String expression) {
    return orchengCandidateUsers(asOrchengExpression(expression));
  }

  @Override
  public B orchengDueDate(final String dueDate) {
    final OrchengTaskSchedule taskSchedule =
        myself.getCreateSingleExtensionElement(OrchengTaskSchedule.class);
    taskSchedule.setDueDate(dueDate);
    return myself;
  }

  @Override
  public B orchengDueDateExpression(final String expression) {
    return orchengDueDate(asOrchengExpression(expression));
  }

  @Override
  public B orchengFollowUpDate(final String followUpDate) {
    final OrchengTaskSchedule taskSchedule =
        myself.getCreateSingleExtensionElement(OrchengTaskSchedule.class);
    taskSchedule.setFollowUpDate(followUpDate);
    return myself;
  }

  @Override
  public B orchengFollowUpDateExpression(final String expression) {
    return orchengFollowUpDate(asOrchengExpression(expression));
  }

  @Override
  public B orchengFormId(final String formId) {
    final OrchengFormDefinition formDefinition =
        getCreateSingleExtensionElement(OrchengFormDefinition.class);
    formDefinition.setFormId(formId);
    return myself;
  }

  @Override
  public B orchengUserTask() {
    getCreateSingleExtensionElement(OrchengPriorityDefinition.class);
    return myself;
  }

  @Override
  public B orchengExternalFormReference(final String externalFormReference) {
    final OrchengFormDefinition formDefinition =
        getCreateSingleExtensionElement(OrchengFormDefinition.class);
    formDefinition.setExternalReference(externalFormReference);
    return myself;
  }

  @Override
  public B orchengExternalFormReferenceExpression(final String expression) {
    return orchengExternalFormReference(asOrchengExpression(expression));
  }

  @Override
  public B orchengFormBindingType(final OrchengBindingType bindingType) {
    final OrchengFormDefinition formDefinition =
        getCreateSingleExtensionElement(OrchengFormDefinition.class);
    formDefinition.setBindingType(bindingType);
    return myself;
  }

  @Override
  public B orchengFormVersionTag(final String versionTag) {
    final OrchengFormDefinition formDefinition =
        getCreateSingleExtensionElement(OrchengFormDefinition.class);
    formDefinition.setVersionTag(versionTag);
    return myself;
  }

  @Override
  public B orchengTaskPriority(final String priority) {
    final OrchengPriorityDefinition priorityDefinition =
        myself.getCreateSingleExtensionElement(OrchengPriorityDefinition.class);
    priorityDefinition.setPriority(priority);
    return myself;
  }

  @Override
  public B orchengTaskPriorityExpression(final String expression) {
    return orchengTaskPriority(asOrchengExpression(expression));
  }

  public B orchengTaskListener(final Consumer<TaskListenerBuilder> taskListenerBuilderConsumer) {
    final OrchengTaskListener listener = createTaskListenerElement();
    listener.setRetries(OrchengTaskListener.DEFAULT_RETRIES);

    final TaskListenerBuilder builder = new TaskListenerBuilder(listener, myself);
    taskListenerBuilderConsumer.accept(builder);
    return myself;
  }

  private OrchengTaskListener createTaskListenerElement() {
    final OrchengTaskListeners taskListeners =
        myself.getCreateSingleExtensionElement(OrchengTaskListeners.class);
    return myself.createChild(taskListeners, OrchengTaskListener.class);
  }
}
