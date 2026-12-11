/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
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
package com.anyilanxin.orcheng.client.command.usertask.unclaim;

import com.anyilanxin.orcheng.client.command.CommandWithTenantStep;
import com.anyilanxin.orcheng.client.command.FinalCommandStep;

/**
 * 取消签收用户任务命令：仅清空签收人（任务回到候选池）；授权开启时操作人须为当前签收人（admin 白名单旁路）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface UnclaimUserTaskCommand
    extends CommandWithTenantStep<UnclaimUserTaskCommand>,
        FinalCommandStep<UnclaimUserTaskCommandResponse> {

  /**
   * Set the id of the user task to unclaim.
   *
   * @param userTaskId the id of the user task
   * @return the builder for this command
   */
  UnclaimUserTaskCommand taskId(long userTaskId);
}
