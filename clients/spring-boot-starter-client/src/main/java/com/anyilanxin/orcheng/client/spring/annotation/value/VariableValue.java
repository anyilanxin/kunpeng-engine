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
package com.anyilanxin.orcheng.client.spring.annotation.value;

import com.anyilanxin.orcheng.client.spring.bean.ParameterInfo;

/**
 * 变量注解值信息。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class VariableValue implements OrchengAnnotationValue<ParameterInfo> {
  private final String name;
  private final ParameterInfo parameterInfo;
  private final boolean optional;

  public VariableValue(
      final String name, final ParameterInfo parameterInfo, final boolean optional) {
    this.name = name;
    this.parameterInfo = parameterInfo;
    this.optional = optional;
  }

  public String getName() {
    return name;
  }

  @Override
  public ParameterInfo getBeanInfo() {
    return parameterInfo;
  }

  public boolean isOptional() {
    return optional;
  }
}
