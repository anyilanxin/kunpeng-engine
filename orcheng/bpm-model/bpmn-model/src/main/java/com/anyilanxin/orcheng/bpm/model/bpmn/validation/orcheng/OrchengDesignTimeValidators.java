/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Software distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.orcheng.bpm.model.bpmn.validation.orcheng;

import com.anyilanxin.orcheng.bpm.model.bpmn.impl.OrchengConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.CallActivity;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ServiceTask;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.*;
import com.anyilanxin.orcheng.bpm.model.xml.validation.ModelElementValidator;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class OrchengDesignTimeValidators {

  public static final Collection<ModelElementValidator<?>> VALIDATORS;

  static {
    final List<ModelElementValidator<?>> validators = new ArrayList<>();
    validators.add(new ActivityValidator());
    validators.add(new AdHocSubProcessValidator());
    validators.add(new BoundaryEventValidator());
    validators.add(new BusinessRuleTaskValidator());
    validators.add(
        ExtensionElementsValidator.verifyThat(CallActivity.class)
            .hasSingleExtensionElement(
                OrchengCalledElement.class, OrchengConstants.ELEMENT_CALLED_ELEMENT));
    validators.add(new DefinitionsValidator());
    validators.add(new EndEventValidator());
    validators.add(new EventDefinitionValidator());
    validators.add(new GatewayValidator());
    validators.add(new EventBasedGatewayValidator());
    validators.add(new ErrorEventDefinitionValidator());
    validators.add(new ExclusiveGatewayValidator());
    validators.add(new InclusiveGatewayValidator());
    validators.add(new FlowElementValidator());
    validators.add(new FlowNodeValidator());
    validators.add(new MultiInstanceLoopCharacteristicsValidator());
    validators.add(new IntermediateCatchEventValidator());
    validators.add(new MessageEventDefinitionValidator());
    validators.add(new MessageThrowEventValidator());
    validators.add(new MessageValidator());
    //    validators.add(
    //        ExtensionElementsValidator.verifyThat(MultiInstanceLoopCharacteristics.class)
    //            .hasSingleExtensionElement(
    //                OrchengLoopCharacteristics.class,
    // OrchengConstants.ELEMENT_LOOP_CHARACTERISTICS));
    validators.add(new ProcessValidator());
    validators.add(new ScriptTaskValidator());
    validators.add(new SequenceFlowValidator());
    validators.add(
        ExtensionElementsValidator.verifyThat(ServiceTask.class)
            .hasSingleExtensionElement(
                OrchengTaskDefinition.class, OrchengConstants.ELEMENT_TASK_DEFINITION));
    validators.add(new ReceiveTaskValidator());
    validators.add(new StartEventValidator());
    validators.add(new SubProcessValidator());
    validators.add(new TimerEventDefinitionValidator());
    validators.add(
        OrchengElementValidator.verifyThat(OrchengCalledElement.class)
            .hasNonEmptyAttribute(
                OrchengCalledElement::getProcessId, OrchengConstants.ATTRIBUTE_PROCESS_ID));
    validators.add(new OrchengLoopCharacteristicsValidator());
    validators.add(
        OrchengElementValidator.verifyThat(OrchengTaskDefinition.class)
            .hasNonEmptyAttribute(OrchengTaskDefinition::getType, OrchengConstants.ATTRIBUTE_TYPE)
            .hasNonEmptyAttribute(
                OrchengTaskDefinition::getRetries, OrchengConstants.ATTRIBUTE_RETRIES));
    validators.add(
        OrchengElementValidator.verifyThat(OrchengExecutionListener.class)
            .hasNonEmptyEnumAttribute(
                OrchengExecutionListener::getEventType, OrchengConstants.ATTRIBUTE_EVENT_TYPE)
            .hasNonEmptyAttribute(
                OrchengExecutionListener::getType, OrchengConstants.ATTRIBUTE_TYPE)
            .hasNonEmptyAttribute(
                OrchengExecutionListener::getRetries, OrchengConstants.ATTRIBUTE_RETRIES));
    validators.add(new ExecutionListenersValidator());
    validators.add(
        OrchengElementValidator.verifyThat(OrchengTaskListener.class)
            .hasNonEmptyEnumAttribute(
                OrchengTaskListener::getEventType, OrchengConstants.ATTRIBUTE_EVENT_TYPE)
            .hasNonEmptyAttribute(OrchengTaskListener::getType, OrchengConstants.ATTRIBUTE_TYPE)
            .hasNonEmptyAttribute(
                OrchengTaskListener::getRetries, OrchengConstants.ATTRIBUTE_RETRIES));
    validators.add(
        OrchengElementValidator.verifyThat(OrchengSubscription.class)
            .hasNonEmptyAttribute(
                OrchengSubscription::getCorrelationKey,
                OrchengConstants.ATTRIBUTE_CORRELATION_KEY));
    validators.add(new OrchengFormDefinitionValidator());
    validators.add(new OrchengUserTaskFormValidator());
    validators.add(
        OrchengElementValidator.verifyThat(OrchengCalledDecision.class)
            .hasNonEmptyAttribute(
                OrchengCalledDecision::getDecisionId, OrchengConstants.ATTRIBUTE_DECISION_ID)
            .hasNonEmptyAttribute(
                OrchengCalledDecision::getResultVariable,
                OrchengConstants.ATTRIBUTE_RESULT_VARIABLE));
    validators.add(
        OrchengElementValidator.verifyThat(OrchengScript.class)
            .hasNonEmptyAttribute(
                OrchengScript::getExpression, OrchengConstants.ATTRIBUTE_EXPRESSION)
            .hasNonEmptyAttribute(
                OrchengScript::getResultVariable, OrchengConstants.ATTRIBUTE_RESULT_VARIABLE));
    validators.add(
        OrchengElementValidator.verifyThat(OrchengLinkedResource.class)
            .hasNonEmptyAttribute(
                OrchengLinkedResource::getResourceId, OrchengConstants.ATTRIBUTE_RESOURCE_ID)
            .hasNonEmptyEnumAttribute(
                OrchengLinkedResource::getBindingType, OrchengConstants.ATTRIBUTE_BINDING_TYPE)
            .hasNonEmptyAttribute(
                OrchengLinkedResource::getResourceType, OrchengConstants.ATTRIBUTE_RESOURCE_TYPE));
    validators.add(new SignalEventDefinitionValidator());
    validators.add(new SignalValidator());
    validators.add(new LinkEventDefinitionValidator());
    validators.add(new EscalationEventDefinitionValidator());
    validators.add(new EscalationValidator());
    validators.add(new SendTaskValidator());
    validators.add(
        OrchengElementValidator.verifyThat(OrchengPublishMessage.class)
            .hasNonEmptyAttribute(
                OrchengPublishMessage::getCorrelationKey,
                OrchengConstants.ATTRIBUTE_CORRELATION_KEY));
    validators.add(new IntermediateThrowEventValidator());
    validators.add(new CompensationTaskValidator());
    validators.add(new CompensationEventDefinitionValidator());
    validators.add(new OrchengBindingTypeValidator<>(OrchengCalledDecision.class));
    validators.add(new OrchengBindingTypeValidator<>(OrchengCalledElement.class));
    validators.add(new OrchengBindingTypeValidator<>(OrchengFormDefinition.class));
    validators.add(
        OrchengElementValidator.verifyThat(OrchengPriorityDefinition.class)
            .hasNonEmptyAttribute(
                OrchengPriorityDefinition::getPriority, OrchengConstants.ATTRIBUTE_PRIORITY));

    VALIDATORS = Collections.unmodifiableList(validators);
  }

  private OrchengDesignTimeValidators() {}
}
