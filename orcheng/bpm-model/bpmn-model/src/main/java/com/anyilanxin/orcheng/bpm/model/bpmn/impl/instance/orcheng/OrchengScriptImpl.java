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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengScript;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengScriptImpl extends BpmnModelElementInstanceImpl implements OrchengScript {

  private static Attribute<String> expressionAttribute;
  private static Attribute<String> resultVariableAttribute;

  public OrchengScriptImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengScript.class, OrchengConstants.ELEMENT_SCRIPT)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengScriptImpl::new);

    expressionAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_EXPRESSION)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    resultVariableAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_RESULT_VARIABLE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    typeBuilder.build();
  }

  @Override
  public String getExpression() {
    return expressionAttribute.getValue(this);
  }

  @Override
  public void setExpression(final String expression) {
    expressionAttribute.setValue(this, expression);
  }

  @Override
  public String getResultVariable() {
    return resultVariableAttribute.getValue(this);
  }

  @Override
  public void setResultVariable(final String resultVariable) {
    resultVariableAttribute.setValue(this, resultVariable);
  }
}
