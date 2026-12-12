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
package com.anyilanxin.orcheng.protocol.business.record.command.distribute.serial;

import com.anyilanxin.orcheng.protocol.business.*;
import com.anyilanxin.orcheng.protocol.common.RecordValue;
import com.anyilanxin.orcheng.protocol.common.UnifiedRecordValue;
import java.util.List;

/**
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface DistributeSerialRecordValue extends RecordValue {
  long getDistributeId();

  DistributeSerialState getState();

  long getStartTime();

  long getEndTime();

  long getDuration();

  DistributeSerialLifeCycle getLifeCycle();

  List<Integer> getDistributeResourceId();

  int getCurrentDistributeResourceId();

  long getDistributeRecordId();

  UnifiedRecordValue getDistributeRecord();

  ValueType getDistributeRecordValueType();

  ValueLifeCycle getDistributeRecordLifeCycle();

  boolean needDistributeAckConfirm();

  ValueLifeCycle getDistributeRecordAckConfirmLifeCycle();

  UnifiedRecordValue getDistributeAckRecord();

  boolean distributeAckSuccess();

  boolean needDistributeCompleteConfirm();

  ValueLifeCycle getDistributeRecordCompleteConfirmLifeCycle();
}
