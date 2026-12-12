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

import static com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListener.DEFAULT_RETRIES;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

public class OrchengTaskListenersTest extends BpmnModelElementInstanceTest {

    @Override
    public TypeAssumption getTypeAssumption() {
      return new TypeAssumption(BpmnModelConstants.ORCHENG_NS, false);
    }

    @Override
    public Collection<ChildElementAssumption> getChildElementAssumptions() {
        return Arrays.asList(
          new ChildElementAssumption(BpmnModelConstants.ORCHENG_NS, OrchengTaskListener.class));
    }

    @Override
    public Collection<AttributeAssumption> getAttributesAssumptions() {
        return Collections.emptyList();
    }

    @Test
    public void shouldReadTaskListenerElements() {
        // given
        modelInstance =
                Bpmn.createExecutableProcess("process")
                        .startEvent()
                        .userTask(
                                "my_user_task",
                                t ->
                                  t.orchengUserTask()
                                    .orchengTaskListener(l -> l.creating().type("create_listener").retries("2"))
                                    .orchengTaskListener(l -> l.updating().type("update_listener"))
                                    .orchengTaskListener(
                                                        l -> l.updating().type("update_listener_2").retries("33"))
                                    .orchengTaskListener(
                                                        l -> l.assigning().type("assignment_listener").retries("4"))
                                    .orchengTaskListener(
                                                        l -> l.completing().type("complete_listener").retries("5"))
                                    .orchengTaskListener(l -> l.canceling().type("cancel_listener").retries("6")))
                        .endEvent()
                        .done();

        final ModelElementInstance userTask = modelInstance.getModelElementById("my_user_task");

        // when
      final Collection<OrchengTaskListener> taskListeners = getTaskListeners(userTask);

        // then
        assertThat(taskListeners)
                .extracting("eventType", "type", "retries")
                .containsExactly(
                  tuple(OrchengTaskListenerEventType.creating, "create_listener", "2"),
                  tuple(OrchengTaskListenerEventType.updating, "update_listener", DEFAULT_RETRIES),
                  tuple(OrchengTaskListenerEventType.updating, "update_listener_2", "33"),
                  tuple(OrchengTaskListenerEventType.assigning, "assignment_listener", "4"),
                  tuple(OrchengTaskListenerEventType.completing, "complete_listener", "5"),
                  tuple(OrchengTaskListenerEventType.canceling, "cancel_listener", "6"));
    }

  private Collection<OrchengTaskListener> getTaskListeners(
            final ModelElementInstance elementInstance) {
        return elementInstance
                .getUniqueChildElementByType(ExtensionElements.class)
          .getUniqueChildElementByType(OrchengTaskListeners.class)
          .getChildElementsByType(OrchengTaskListener.class);
    }
}
