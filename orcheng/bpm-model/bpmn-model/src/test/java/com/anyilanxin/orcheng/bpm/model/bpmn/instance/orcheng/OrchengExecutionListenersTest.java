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
import com.anyilanxin.orcheng.bpm.model.bpmn.impl.BpmnModelConstants;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.BpmnModelElementInstanceTest;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.ExtensionElements;
import com.anyilanxin.orcheng.bpm.model.xml.instance.ModelElementInstance;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

public class OrchengExecutionListenersTest extends BpmnModelElementInstanceTest {

    @Override
    public TypeAssumption getTypeAssumption() {
      return new TypeAssumption(BpmnModelConstants.ORCHENG_NS, false);
    }

    @Override
    public Collection<ChildElementAssumption> getChildElementAssumptions() {
        return Arrays.asList(
          new ChildElementAssumption(BpmnModelConstants.ORCHENG_NS, OrchengExecutionListener.class));
    }

    @Override
    public Collection<AttributeAssumption> getAttributesAssumptions() {
        return Collections.emptyList();
    }

    @Test
    public void shouldReadExecutionListenerElements() {
        // given
        modelInstance =
                Bpmn.readModelFromStream(
                  OrchengExecutionListenersTest.class.getResourceAsStream(
                    "OrchengExecutionListenersTest.bpmn"));

        final ModelElementInstance serviceTask = modelInstance.getModelElementById("service_task");

        // when
      final Collection<OrchengExecutionListener> executionListeners =
                getExecutionListeners(serviceTask);

        // then
        assertThat(executionListeners)
                .extracting("eventType", "type", "retries")
                .containsExactly(
                  tuple(OrchengExecutionListenerEventType.start, "task_start_el_1", "4"),
                  tuple(OrchengExecutionListenerEventType.start, "task_start_el_2", "8"),
                  tuple(OrchengExecutionListenerEventType.end, "task_end_el_1", "5"),
                        tuple(
                          OrchengExecutionListenerEventType.end,
                                "task_end_el_2",
                          OrchengExecutionListener.DEFAULT_RETRIES));
    }

  private Collection<OrchengExecutionListener> getExecutionListeners(
            final ModelElementInstance elementInstance) {
        return elementInstance
                .getUniqueChildElementByType(ExtensionElements.class)
          .getUniqueChildElementByType(OrchengExecutionListeners.class)
          .getChildElementsByType(OrchengExecutionListener.class);
    }
}
