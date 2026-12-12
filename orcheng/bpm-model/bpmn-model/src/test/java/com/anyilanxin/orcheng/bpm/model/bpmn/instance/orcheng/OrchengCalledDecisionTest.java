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
package com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng;

import com.anyilanxin.orcheng.bpm.model.bpmn.Bpmn;
import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.impl.BpmnModelConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.BpmnModelElementInstanceTest;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.BusinessRuleTask;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

public class OrchengCalledDecisionTest extends BpmnModelElementInstanceTest {

    @Override
    public TypeAssumption getTypeAssumption() {
      return new TypeAssumption(BpmnModelConstants.ORCHENG_NS, false);
    }

    @Override
    public Collection<ChildElementAssumption> getChildElementAssumptions() {
        return Collections.emptyList();
    }

    @Override
    public Collection<AttributeAssumption> getAttributesAssumptions() {
        return Arrays.asList(
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "decisionId", false, true),
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "resultVariable", false, true),
                new AttributeAssumption(
                  BpmnModelConstants.ORCHENG_NS, "bindingType", false, false, OrchengBindingType.latest),
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "versionTag", false, false));
    }

    @Test
    public void shouldReadValidBindingTypeFromXml() {
        // given
        final BpmnModelInstance modelInstance =
                Bpmn.createExecutableProcess()
                        .startEvent()
                  .businessRuleTask("task", task -> task.orchengBindingType(OrchengBindingType.deployment))
                        .done();
        final String modelXml = Bpmn.convertToString(modelInstance);

        // when
        final BusinessRuleTask businessRuleTask =
                Bpmn.readModelFromStream(new ByteArrayInputStream(modelXml.getBytes()))
                        .getModelElementById("task");
      final OrchengCalledDecision calledDecision =
        businessRuleTask.getSingleExtensionElement(OrchengCalledDecision.class);

        // then
      assertThat(calledDecision.getBindingType()).isEqualTo(OrchengBindingType.deployment);
    }

    @Test
    public void shouldThrowExceptionForInvalidBindingTypeInXml() {
        // given
        final BpmnModelInstance modelInstance =
                Bpmn.createExecutableProcess()
                        .startEvent()
                  .businessRuleTask("task", task -> task.orchengBindingType(OrchengBindingType.deployment))
                        .done();
        final String modelXml =
                Bpmn.convertToString(modelInstance)
                        .replace("bindingType=\"deployment\"", "bindingType=\"foo\"");

        // when
        final BusinessRuleTask businessRuleTask =
                Bpmn.readModelFromStream(new ByteArrayInputStream(modelXml.getBytes()))
                        .getModelElementById("task");
      final OrchengCalledDecision calledDecision =
        businessRuleTask.getSingleExtensionElement(OrchengCalledDecision.class);

        // then
        assertThatThrownBy(calledDecision::getBindingType)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                  "No enum constant com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengBindingType.foo");
    }
}
