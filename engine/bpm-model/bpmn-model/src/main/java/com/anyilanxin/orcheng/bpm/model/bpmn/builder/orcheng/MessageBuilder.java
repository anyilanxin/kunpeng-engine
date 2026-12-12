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
package com.anyilanxin.orcheng.bpm.model.bpmn.builder.orcheng;

import com.anyilanxin.orcheng.bpm.model.bpmn.BpmnModelInstance;
import com.anyilanxin.orcheng.bpm.model.bpmn.builder.AbstractBaseElementBuilder;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.Message;
import com.anyilanxin.orcheng.bpm.model.bpmn.instance.orcheng.OrchengSubscription;

public class MessageBuilder extends AbstractBaseElementBuilder<MessageBuilder, Message> {

  public MessageBuilder(final BpmnModelInstance modelInstance, final Message element) {
    super(modelInstance, element, MessageBuilder.class);
  }

  public MessageBuilder name(final String name) {
    element.setName(name);
    return this;
  }

  public MessageBuilder nameExpression(final String nameExpression) {
    return name(asOrchengExpression(nameExpression));
  }

  public MessageBuilder orchengCorrelationKey(final String correlationKey) {
    final OrchengSubscription subscription =
        getCreateSingleExtensionElement(OrchengSubscription.class);
    subscription.setCorrelationKey(correlationKey);
    return this;
  }

  public MessageBuilder orchengCorrelationKeyExpression(final String correlationKeyExpression) {
    return orchengCorrelationKey(asOrchengExpression(correlationKeyExpression));
  }
}
