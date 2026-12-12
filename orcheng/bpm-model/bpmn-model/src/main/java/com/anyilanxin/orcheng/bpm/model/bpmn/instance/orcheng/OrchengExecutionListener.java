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

import com.anyilanxin.orcheng.bpm.model.bpmn.instance.BpmnModelElementInstance;

public interface OrchengExecutionListener extends BpmnModelElementInstance {

  String DEFAULT_RETRIES = "3";

  OrchengExecutionListenerEventType getEventType();

  void setEventType(OrchengExecutionListenerEventType eventType);

  String getType();

  void setType(String type);

  String getRetries();

  void setRetries(String retries);
}
