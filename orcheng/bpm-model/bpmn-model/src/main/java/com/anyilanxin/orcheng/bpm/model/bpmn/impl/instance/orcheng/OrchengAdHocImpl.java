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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengAdHoc;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengAdHocImplementationType;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengAdHocImpl extends BpmnModelElementInstanceImpl implements OrchengAdHoc {

  private static Attribute<String> activeElementsCollectionAttribute;

  private static Attribute<String> implementationTypeAttribute;

  public OrchengAdHocImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengAdHoc.class, OrchengConstants.ELEMENT_AD_HOC)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengAdHocImpl::new);

    activeElementsCollectionAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_ACTIVE_ELEMENTS_COLLECTION)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    implementationTypeAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_IMPLEMENTATION_TYPE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    typeBuilder.build();
  }

  @Override
  public String getActiveElementsCollection() {
    return activeElementsCollectionAttribute.getValue(this);
  }

  @Override
  public void setActiveElementsCollection(final String activeElementsCollection) {
    activeElementsCollectionAttribute.setValue(this, activeElementsCollection);
  }

  @Override
  public OrchengAdHocImplementationType getImplementationType() {
    final String value = implementationTypeAttribute.getValue(this);
    return value == null ? null : OrchengAdHocImplementationType.valueOf(value);
  }

  @Override
  public void setImplementationType(final OrchengAdHocImplementationType implementationType) {
    implementationTypeAttribute.setValue(
        this, implementationType == null ? null : implementationType.name());
  }
}
