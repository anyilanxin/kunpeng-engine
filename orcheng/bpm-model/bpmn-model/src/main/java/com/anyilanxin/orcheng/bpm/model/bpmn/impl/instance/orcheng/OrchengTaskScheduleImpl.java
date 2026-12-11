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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengTaskSchedule;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.attribute.Attribute;

public class OrchengTaskScheduleImpl extends BpmnModelElementInstanceImpl
    implements OrchengTaskSchedule {

  private static Attribute<String> dueDateAttribute;
  private static Attribute<String> followUpDateAttribute;

  public OrchengTaskScheduleImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengTaskSchedule.class, OrchengConstants.ELEMENT_SCHEDULE_DEFINITION)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengTaskScheduleImpl::new);

    dueDateAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_DUE_DATE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    followUpDateAttribute =
        typeBuilder
            .stringAttribute(OrchengConstants.ATTRIBUTE_FOLLOW_UP_DATE)
            .namespace(BpmnModelConstants.ORCHENG_NS)
            .build();

    typeBuilder.build();
  }

  @Override
  public String getDueDate() {
    return dueDateAttribute.getValue(this);
  }

  @Override
  public void setDueDate(final String dueDate) {
    dueDateAttribute.setValue(this, dueDate);
  }

  @Override
  public String getFollowUpDate() {
    return followUpDateAttribute.getValue(this);
  }

  @Override
  public void setFollowUpDate(final String followUpDate) {
    followUpDateAttribute.setValue(this, followUpDate);
  }
}
