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
package com.anyilanxin.orcheng.client.spring.bean;

import java.lang.reflect.Parameter;

/**
 * 参数信息。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class ParameterInfo implements BeanInfo {
  private final MethodInfo methodInfo;
  private final String parameterName;
  private final Parameter parameterInfo;

  public ParameterInfo(final MethodInfo methodInfo, final Parameter param, final String paramName) {
    this.methodInfo = methodInfo;
    if (paramName == null) {
      parameterName = param.getName();
    } else {
      parameterName = paramName;
    }
    parameterInfo = param;
  }

  public Parameter getParameterInfo() {
    return parameterInfo;
  }

  public String getParameterName() {
    return parameterName;
  }

  public MethodInfo getMethodInfo() {
    return methodInfo;
  }

  @Override
  public String toString() {
    return "ParameterInfo{"
        + "parameterName="
        + parameterName
        + ", parameterInfo="
        + parameterInfo
        + '}';
  }

  @Override
  public Object getBean() {
    return methodInfo.getBean();
  }

  @Override
  public String getBeanName() {
    return methodInfo.getBeanName();
  }
}
