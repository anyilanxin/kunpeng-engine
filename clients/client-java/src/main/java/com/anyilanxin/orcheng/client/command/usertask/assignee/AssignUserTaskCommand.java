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
package com.anyilanxin.orcheng.client.command.usertask.assignee;

import com.anyilanxin.orcheng.client.command.CommandWithTenantStep;
import com.anyilanxin.orcheng.client.command.FinalCommandStep;

/**
 * 改派用户任务命令（管理员动作）：新审批人随命令传递，引擎仅改 assignee；授权开启时操作人须命中 admin 白名单。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface AssignUserTaskCommand
    extends CommandWithTenantStep<AssignUserTaskCommand>,
        FinalCommandStep<AssignUserTaskCommandResponse> {

  /**
   * Set the id of the user task to reassign.
   *
   * @param userTaskId the id of the user task
   * @return the builder for this command
   */
  AssignUserTaskCommand taskId(long userTaskId);

  /**
   * Set the new assignee of the user task.
   *
   * @param assignee the new assignee user id
   * @return the builder for this command
   */
  AssignUserTaskCommand assignee(String assignee);
}
