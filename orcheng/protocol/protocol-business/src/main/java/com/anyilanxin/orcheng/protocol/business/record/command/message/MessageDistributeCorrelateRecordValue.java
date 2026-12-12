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
package com.anyilanxin.orcheng.protocol.business.record.command.message;

import com.anyilanxin.orcheng.protocol.common.RecordValueWithVariables;
import com.anyilanxin.orcheng.protocol.common.TenantOwned;
import com.anyilanxin.orcheng.structpack.JsonSerializable;

/**
 * Represents a message correlation subscription event or command.
 *
 * <p>See {@link MessageSubscriptionIntent} for intents.
 */
public interface MessageDistributeCorrelateRecordValue
    extends TenantOwned, RecordValueWithVariables, JsonSerializable {

  long getDistributeMessageSubscriptionId();

  String getMessageName();

  String getCorrelationKey();

  MessageSubscriptionRecordValue getSubscriptionRecord();
}
