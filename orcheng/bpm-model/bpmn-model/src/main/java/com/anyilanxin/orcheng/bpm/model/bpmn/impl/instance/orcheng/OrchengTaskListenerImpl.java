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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskListenerEventType;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengTaskListenerImpl extends BpmnModelElementInstanceImpl
    implements OrchengTaskListener {

  protected static Attribute<OrchengTaskListenerEventType> eventTypeAttribute;
  protected static Attribute<String> typeAttribute;
  protected static Attribute<String> retriesAttribute;

  public OrchengTaskListenerImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  @Override
  public OrchengTaskListenerEventType getEventType() {
    return eventTypeAttribute.getValue(this);
  }

  @Override
  public void setEventType(final OrchengTaskListenerEventType eventType) {
    eventTypeAttribute.setValue(this, eventType);
  }

  @Override
  public String getType() {
    return typeAttribute.getValue(this);
  }

  @Override
  public void setType(final String type) {
    typeAttribute.setValue(this, type);
  }

  @Override
  public String getRetries() {
    return retriesAttribute.getValue(this);
  }

  @Override
  public void setRetries(final String retries) {
    retriesAttribute.setValue(this, retries);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengTaskListener.class, OrchengConstants.ELEMENT_TASK_LISTENER)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengTaskListenerImpl::new);

    eventTypeAttribute =
        typeBuilder
            .enumAttribute(
                OrchengConstants.ATTRIBUTE_EVENT_TYPE, OrchengTaskListenerEventType.class)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    typeAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_TYPE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .required()
            .build();

    retriesAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_RETRIES)
            .defaultValue(OrchengTaskListener.DEFAULT_RETRIES)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    typeBuilder.build();
  }
}
