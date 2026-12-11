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
package com.anyilanxin.orcheng.client.spring.exception;

import java.time.Duration;

/**
 * job 处理异常。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class JobError extends OrchengError {
  private final String errorMessage;
  private final Object variables;
  private final Integer retries;
  private final Duration retryBackoff;

  public JobError(
      final String errorMessage,
      final Object variables,
      final Integer retries,
      final Duration retryBackoff,
      final Throwable cause) {
    super(errorMessage, cause);
    this.errorMessage = errorMessage;
    this.variables = variables;
    this.retries = retries;
    this.retryBackoff = retryBackoff;
  }

  public JobError(final String errorMessage) {
    this(errorMessage, null, null, null, null);
  }

  public Object getVariables() {
    return variables;
  }

  public Integer getRetries() {
    return retries;
  }

  public String getErrorMessage() {
    return errorMessage;
  }

  public Duration getRetryBackoff() {
    return retryBackoff;
  }
}
