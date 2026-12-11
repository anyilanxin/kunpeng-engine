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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengAddition;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengAdditionImpl extends BpmnModelElementInstanceImpl implements OrchengAddition {

  private static Attribute<String> keyAttribute;
  private static Attribute<String> valueAttribute;

  public OrchengAdditionImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  @Override
  public String getKey() {
    return keyAttribute.getValue(this);
  }

  @Override
  public void setKey(final String key) {
    keyAttribute.setValue(this, key);
  }

  @Override
  public String getValue() {
    return valueAttribute.getValue(this);
  }

  @Override
  public void setValue(final String value) {
    valueAttribute.setValue(this, value);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengAddition.class, OrchengConstants.ELEMENT_ADDITION)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengAdditionImpl::new);

    keyAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_KEY)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    valueAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_VALUE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    typeBuilder.build();
  }
}
