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
package com.anyilanxin.kunpeng.client.command.usertask.claim;

import com.anyilanxin.kunpeng.client.command.CommandWithTenantStep;
import com.anyilanxin.kunpeng.client.command.FinalCommandStep;

/**
 * 签收用户任务命令：签收人不随命令传递，由引擎从授权元数据操作人身份设置；候选人归属校验跟随引擎授权开关。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface ClaimUserTaskCommand
    extends CommandWithTenantStep<ClaimUserTaskCommand>,
        FinalCommandStep<ClaimUserTaskCommandResponse> {

  /**
   * Set the id of the user task to claim.
   *
   * @param userTaskId the id of the user task
   * @return the builder for this command
   */
  ClaimUserTaskCommand taskId(long userTaskId);
}
