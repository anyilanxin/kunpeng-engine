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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ServiceTask;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

public class OrchengLinkedResourceTest extends BpmnModelElementInstanceTest {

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
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "resourceId", false, false),
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "versionTag", false, false),
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "resourceType", false, false),
                new AttributeAssumption(
                  BpmnModelConstants.ORCHENG_NS, "bindingType", false, false, OrchengBindingType.latest),
          new AttributeAssumption(BpmnModelConstants.ORCHENG_NS, "linkName", false, false));
    }

    @Test
    public void shouldReadValidBindingTypeFromXml() {
        // given
        final BpmnModelInstance modelInstance =
                Bpmn.createExecutableProcess()
                        .startEvent()
                        .serviceTask(
                                "task",
                          t -> t.orchengLinkedResources(l -> l.bindingType(OrchengBindingType.deployment)))
                        .done();
        final String modelXml = Bpmn.convertToString(modelInstance);

        // when
        final ServiceTask serviceTask =
                Bpmn.readModelFromStream(new ByteArrayInputStream(modelXml.getBytes()))
                        .getModelElementById("task");
      final OrchengLinkedResources linkedResource =
        serviceTask.getSingleExtensionElement(OrchengLinkedResources.class);

        // then
      final Optional<OrchengLinkedResource> first =
                linkedResource.getLinkedResources().stream().findFirst();
        assertThat(first).isPresent();
      assertThat(first.get().getBindingType()).isEqualTo(OrchengBindingType.deployment);
    }
}
