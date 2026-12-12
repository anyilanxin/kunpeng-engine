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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengAddSign;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengAddSignImpl extends BpmnModelElementInstanceImpl implements OrchengAddSign {

  private static Attribute<Boolean> cascadeAttribute;
  private static Attribute<Integer> maxDepthAttribute;

  public OrchengAddSignImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final var typeBuilder =
        modelBuilder
            .defineType(OrchengAddSign.class, OrchengConstants.ELEMENT_ADD_SIGN)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengAddSignImpl::new);
    cascadeAttribute =
        typeBuilder
            .booleanAttribute(OrchengConstants.ATTRIBUTE_CASCADE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .defaultValue(Boolean.FALSE)
            .build();
    maxDepthAttribute =
        typeBuilder
            .integerAttribute(OrchengConstants.ATTRIBUTE_MAX_DEPTH)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .defaultValue(1)
            .build();
    typeBuilder.build();
  }

  @Override
  public Boolean getCascade() {
    return cascadeAttribute.getValue(this);
  }

  @Override
  public void setCascade(final Boolean cascade) {
    cascadeAttribute.setValue(this, cascade);
  }

  @Override
  public Integer getMaxDepth() {
    return maxDepthAttribute.getValue(this);
  }

  @Override
  public void setMaxDepth(final Integer maxDepth) {
    maxDepthAttribute.setValue(this, maxDepth);
  }
}
