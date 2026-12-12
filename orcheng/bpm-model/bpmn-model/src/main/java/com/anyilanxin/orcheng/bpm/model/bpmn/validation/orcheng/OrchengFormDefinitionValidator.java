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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengFormDefinition;
import com.anyilanxin.orcheng.bpm.model.xml.validation.ModelElementValidator;
import com.anyilanxin.orcheng.bpm.model.xml.validation.ValidationResultCollector;

public class OrchengFormDefinitionValidator
    implements ModelElementValidator<OrchengFormDefinition> {

  private static final String ERROR_MESSAGE_ONE_NONEMPTY_ELEMENT =
      "Exactly one of the attributes '%s, %s' must be present and not blank%s";

  @Override
  public Class<OrchengFormDefinition> getElementType() {
    return OrchengFormDefinition.class;
  }

  @Override
  public void validate(
      final OrchengFormDefinition element,
      final ValidationResultCollector validationResultCollector) {
    final String formKey = element.getFormKey();
    final String formId = element.getFormId();
    final String externalReference = element.getExternalReference();

    // 引擎只有一种用户任务（orcheng:userTask 标记元素已拔除）：formId/formKey/externalReference 三者恰好一个非空
    final int nonBlankCount =
        (isBlank(formKey) ? 0 : 1)
            + (isBlank(formId) ? 0 : 1)
            + (isBlank(externalReference) ? 0 : 1);
    if (nonBlankCount != 1) {
      validationResultCollector.addError(
          0,
          String.format(
              ERROR_MESSAGE_ONE_NONEMPTY_ELEMENT,
              OrchengConstants.ATTRIBUTE_FORM_ID,
              OrchengConstants.ATTRIBUTE_FORM_KEY
                  + "/"
                  + OrchengConstants.ATTRIBUTE_EXTERNAL_REFERENCE,
              ""));
    }
  }

  private boolean isBlank(final String value) {
    return value == null || value.trim().isEmpty();
  }
}
