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
package com.anyilanxin.kunpeng.client.command.usertask.delegateuser;

import com.anyilanxin.kunpeng.client.command.CommandWithTenantStep;
import com.anyilanxin.kunpeng.client.command.FinalCommandStep;

/**
 * 设置用户任务代办人命令（代为办理，不是委托）：代办人随命令传递，引擎只改任务上的代办人、不改审批人；未接入授权体系时供业务后端直接指定。 授权开启时操作人须为审批人本人或命中 admin
 * 白名单。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface SetUserTaskDelegateCommand
    extends CommandWithTenantStep<SetUserTaskDelegateCommand>,
        FinalCommandStep<SetUserTaskDelegateCommandResponse> {

  /**
   * Set the id of the user task.
   *
   * @param userTaskId the id of the user task
   * @return the builder for this command
   */
  SetUserTaskDelegateCommand taskId(long userTaskId);

  /**
   * Set the delegate user of the user task, the user acting on behalf of the assignee. An empty
   * string clears the delegate.
   *
   * @param delegateUserId the delegate user id
   * @return the builder for this command
   */
  SetUserTaskDelegateCommand delegateUserId(String delegateUserId);
}
