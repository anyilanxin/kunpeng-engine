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

import java.util.Map;

/**
 * 授权元数据提供者：客户端构建时注册一次，每次命令发送在调用线程解析当前操作人身份并注入 {@code x-authorization-metadata} 头（标准键
 * userId/userName/roleIds）。
 *
 * <p>多用户宿主（如平台后端）可实现为读取请求级上下文（ThreadLocal）转发终端用户身份； 实现会在发送线程被调用，不做线程切换，请求级上下文可靠可见。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@FunctionalInterface
public interface AuthorizationMetadataProvider {

  /**
   * @return 当前操作人的授权元数据；null 或空 map 表示本次调用不注入身份
   */
  Map<String, Object> authorizationMetadata();
}
