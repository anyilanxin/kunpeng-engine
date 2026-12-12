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
package com.anyilanxin.orcheng.bpm.model.bpmn.impl.instance.orcheng;

import com.anyilanxin.orcheng.bpm.model.bpmn.impl.BpmnModelConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.impl.OrchengConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.impl.instance.BpmnModelElementInstanceImpl;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengCalledDecision;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengCalledDecisionImpl extends BpmnModelElementInstanceImpl
    implements OrchengCalledDecision {

  private static Attribute<String> decisionIdAttribute;
  private static Attribute<String> resultVariableAttribute;
  private static Attribute<OrchengBindingType> bindingTypeAttribute;
  private static Attribute<String> versionTagAttribute;

  public OrchengCalledDecisionImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengCalledDecision.class, OrchengConstants.ELEMENT_CALLED_DECISION)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengCalledDecisionImpl::new);

    decisionIdAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_DECISION_ID)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    resultVariableAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_RESULT_VARIABLE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    bindingTypeAttribute =
        typeBuilder
            .enumAttribute(OrchengConstants.ATTRIBUTE_BINDING_TYPE, OrchengBindingType.class)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .defaultValue(OrchengBindingType.latest)
            .build();

    versionTagAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_VERSION_TAG)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    typeBuilder.build();
  }

  @Override
  public String getDecisionId() {
    return decisionIdAttribute.getValue(this);
  }

  @Override
  public void setDecisionId(final String decisionId) {
    decisionIdAttribute.setValue(this, decisionId);
  }

  @Override
  public String getResultVariable() {
    return resultVariableAttribute.getValue(this);
  }

  @Override
  public void setResultVariable(final String resultVariable) {
    resultVariableAttribute.setValue(this, resultVariable);
  }

  @Override
  public OrchengBindingType getBindingType() {
    return bindingTypeAttribute.getValue(this);
  }

  @Override
  public void setBindingType(final OrchengBindingType bindingType) {
    bindingTypeAttribute.setValue(this, bindingType);
  }

  @Override
  public String getVersionTag() {
    return versionTagAttribute.getValue(this);
  }

  @Override
  public void setVersionTag(final String versionTag) {
    versionTagAttribute.setValue(this, versionTag);
  }
}
