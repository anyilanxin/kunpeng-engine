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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.BusinessRuleTask;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ExtensionElements;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengCalledDecision;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskDefinition;
import com.anyilanxin.orcheng.bpm.model.xml.validation.ModelElementValidator;
import com.anyilanxin.orcheng.bpm.model.xml.validation.ValidationResultCollector;
import java.util.Collection;

public final class BusinessRuleTaskValidator implements ModelElementValidator<BusinessRuleTask> {

  @Override
  public Class<BusinessRuleTask> getElementType() {
    return BusinessRuleTask.class;
  }

  @Override
  public void validate(
      final BusinessRuleTask element, final ValidationResultCollector validationResultCollector) {
    IdentifiableBpmnElementValidator.validate(element, validationResultCollector);

    if (!hasExactlyOneExtension(element)) {
      validationResultCollector.addError(
          0,
          String.format(
              "Must have either one 'orcheng:%s' or one 'orcheng:%s' extension element",
              OrchengConstants.ELEMENT_CALLED_DECISION, OrchengConstants.ELEMENT_TASK_DEFINITION));
    }
  }

  private boolean hasExactlyOneExtension(final BusinessRuleTask element) {
    final ExtensionElements extensionElements = element.getExtensionElements();

    if (extensionElements == null) {
      return false;
    }

    final Collection<OrchengCalledDecision> calledDecisionExtensions =
        extensionElements.getChildElementsByType(OrchengCalledDecision.class);
    final Collection<OrchengTaskDefinition> taskDefinitionExtensions =
        extensionElements.getChildElementsByType(OrchengTaskDefinition.class);

    return calledDecisionExtensions.size() == 1 && taskDefinitionExtensions.isEmpty()
        || calledDecisionExtensions.isEmpty() && taskDefinitionExtensions.size() == 1;
  }
}
