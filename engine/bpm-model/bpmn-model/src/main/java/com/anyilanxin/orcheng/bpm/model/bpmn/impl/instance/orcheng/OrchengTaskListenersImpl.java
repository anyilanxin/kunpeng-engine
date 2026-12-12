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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListener;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListeners;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.child.ChildElementCollection;
import java.util.Collection;

public class OrchengTaskListenersImpl extends BpmnModelElementInstanceImpl
    implements OrchengTaskListeners {

  protected static ChildElementCollection<OrchengTaskListener> taskListenersCollection;

  public OrchengTaskListenersImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  @Override
  public Collection<OrchengTaskListener> getTaskListeners() {
    return taskListenersCollection.get(this);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengTaskListeners.class, OrchengConstants.ELEMENT_TASK_LISTENERS)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengTaskListenersImpl::new);

    taskListenersCollection =
        typeBuilder.sequence().elementCollection(OrchengTaskListener.class).build();

    typeBuilder.build();
  }
}
