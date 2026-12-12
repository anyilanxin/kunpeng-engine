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
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengInput;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengIoMapping;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengOutput;
import com.anyilanxin.orcheng.bpm.model.xml.ModelBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.impl.instance.ModelTypeInstanceContext;
import com.anyilanxin.orcheng.bpm.model.xml.type.ModelElementTypeBuilder;
import com.anyilanxin.orcheng.bpm.model.xml.type.child.ChildElementCollection;
import java.util.Collection;

public class OrchengIoMappingImpl extends BpmnModelElementInstanceImpl implements OrchengIoMapping {

  protected static ChildElementCollection<OrchengInput> inputCollection;
  protected static ChildElementCollection<OrchengOutput> outputCollection;

  public OrchengIoMappingImpl(final ModelTypeInstanceContext instanceContext) {
    super(instanceContext);
  }

  @Override
  public Collection<OrchengInput> getInputs() {
    return inputCollection.get(this);
  }

  @Override
  public Collection<OrchengOutput> getOutputs() {
    return outputCollection.get(this);
  }

  public static void registerType(final ModelBuilder modelBuilder) {
    final ModelElementTypeBuilder typeBuilder =
        modelBuilder
            .defineType(OrchengIoMapping.class, OrchengConstants.ELEMENT_IO_MAPPING)
            .namespaceUri(BpmnModelConstants.ORCHENG_NS)
            .instanceProvider(OrchengIoMappingImpl::new);

    inputCollection = typeBuilder.sequence().elementCollection(OrchengInput.class).build();
    outputCollection = typeBuilder.sequence().elementCollection(OrchengOutput.class).build();

    typeBuilder.build();
  }
}
