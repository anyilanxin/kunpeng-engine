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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengFormDefinition;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengFormDefinitionImpl extends BpmnModelElementInstanceImpl
    implements OrchengFormDefinition {

  protected static Attribute<String> formKeyAttribute;
  protected static Attribute<String> formIdAttribute;
  protected static Attribute<String> externalReferenceAttribute;
  private static Attribute<OrchengBindingType> bindingTypeAttribute;
  private static Attribute<String> versionTagAttribute;

  public OrchengFormDefinitionImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  @Override
  public String getFormKey() {
    return formKeyAttribute.getValue(this);
  }

  @Override
  public void setFormKey(final String formKey) {
    formKeyAttribute.setValue(this, formKey);
  }

  @Override
  public String getFormId() {
    return formIdAttribute.getValue(this);
  }

  @Override
  public void setFormId(final String formId) {
    formIdAttribute.setValue(this, formId);
  }

  @Override
  public String getExternalReference() {
    return externalReferenceAttribute.getValue(this);
  }

  @Override
  public void setExternalReference(final String externalReference) {
    externalReferenceAttribute.setValue(this, externalReference);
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

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengFormDefinition.class, OrchengConstants.ELEMENT_FORM_DEFINITION)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengFormDefinitionImpl::new);

    formKeyAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_FORM_KEY)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    formIdAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_FORM_ID)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    externalReferenceAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_EXTERNAL_REFERENCE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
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
}
