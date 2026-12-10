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
package com.anyilanxin.kunpeng.client.command.expression;

import com.anyilanxin.kunpeng.client.command.CommandWithVariables;
import com.anyilanxin.kunpeng.client.command.FinalCommandStep;

/**
 * 表达式评估命令：在引擎侧解析并求值表达式，返回评估结果。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface EvaluateExpressionCommand
    extends FinalCommandStep<EvaluateExpressionCommandResponse>,
        CommandWithVariables<EvaluateExpressionCommand> {

  /**
   * 设置待评估的表达式。
   *
   * @param expression 表达式文本
   * @return the builder for this command. Call {@link #send()} to complete the command and send it
   *     to the broker.
   */
  EvaluateExpressionCommand expression(String expression);

  /**
   * 设置租户 id。
   *
   * @param tenantId the tenant id
   * @return the builder for this command. Call {@link #send()} to complete the command and send it
   *     to the broker.
   */
  EvaluateExpressionCommand tenantId(String tenantId);

  /**
   * 设置评估作用域 key（如元素实例 key），仅用于路由定位分区；为 null 时随机选择分区。
   *
   * @param scopeKey the scope key, nullable
   * @return the builder for this command. Call {@link #send()} to complete the command and send it
   *     to the broker.
   */
  EvaluateExpressionCommand scopeKey(Long scopeKey);
}
