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
package com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.variable.update;

import com.anyilanxin.orcheng.protocol.business.record.commandapi.record.variable.update.VariableUpdateResponseRecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import com.anyilanxin.orcheng.structpack.AutoDeclareProperties;

/**
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoDeclareProperties
public class VariableUpdateResponseRecord extends UnifiedRecordValue<VariableUpdateResponseRecord>
    implements VariableUpdateResponseRecordValue {

  public VariableUpdateResponseRecord() {
    super(0);
  }

  @Override
  protected VariableUpdateResponseRecord newRecord() {
    return new VariableUpdateResponseRecord();
  }
}
