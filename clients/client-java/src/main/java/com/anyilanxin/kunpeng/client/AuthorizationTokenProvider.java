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
package com.anyilanxin.kunpeng.client;

/**
 * OAuth2 token 提供者：客户端构建时注册一次，每次命令发送在调用线程解析 token 并注入 {@code Authorization: Bearer}
 * 头——token→用户信息的转换由网关处理（内置 OIDC 验签或自定义授权拦截器）。
 *
 * <p>宿主负责 token 获取（转发终端用户 token 或服务 token）；实现会在发送线程被调用。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@FunctionalInterface
public interface AuthorizationTokenProvider {

  /**
   * @return 当前调用的 Bearer token；null 表示本次调用不注入
   */
  String token();
}
