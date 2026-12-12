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
 * 客户端异常基类。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public abstract class OrchengError extends RuntimeException {
  protected OrchengError(final String message, final Throwable cause) {
    super(message, cause);
  }

  public static BpmnError bpmnError(
      final String errorCode,
      final String errorMessage,
      final Object variables,
      final Throwable cause) {
    return new BpmnError(errorCode, errorMessage, variables, cause);
  }

  public static BpmnError bpmnError(
      final String errorCode, final String errorMessage, final Object variables) {
    return bpmnError(errorCode, errorMessage, variables, null);
  }

  public static BpmnError bpmnError(final String errorCode, final String errorMessage) {
    return bpmnError(errorCode, errorMessage, null, null);
  }

  public static JobError jobError(final String errorMessage) {
    return jobError(errorMessage, null, null, null, null);
  }

  public static JobError jobError(final String errorMessage, final Object variables) {
    return jobError(errorMessage, variables, null, null, null);
  }

  public static JobError jobError(
      final String errorMessage, final Object variables, final Integer retries) {
    return jobError(errorMessage, variables, retries, null, null);
  }

  public static JobError jobError(
      final String errorMessage,
      final Object variables,
      final Integer retries,
      final Duration retryBackoff) {
    return jobError(errorMessage, variables, retries, retryBackoff, null);
  }

  public static JobError jobError(
      final String errorMessage,
      final Object variables,
      final Integer retries,
      final Duration retryBackoff,
      final Throwable cause) {
    return new JobError(errorMessage, variables, retries, retryBackoff, cause);
  }
}
