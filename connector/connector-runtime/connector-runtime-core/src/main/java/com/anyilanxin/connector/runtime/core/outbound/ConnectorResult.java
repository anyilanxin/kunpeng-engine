/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.connector.runtime.core.outbound;

import com.anyilanxin.connector.api.outbound.ConnectorResponse;
import java.time.Duration;
import java.util.Map;
import org.jspecify.annotations.Nullable;

public sealed interface ConnectorResult {

  Object responseValue();

  default boolean isSuccess() {
    return this instanceof SuccessResult;
  }

  record ErrorResult(
      Object responseValue, Exception exception, int retries, @Nullable Duration retryBackoff)
      implements ConnectorResult {
    public ErrorResult(Object responseValue, Exception exception, int retries) {
      this(responseValue, exception, retries, null);
    }
  }

  record SuccessResult(ConnectorResponse connectorResponse, Map<String, Object> variables)
      implements ConnectorResult {

    public SuccessResult {
      variables = variables != null ? variables : Map.of();
    }

    public Object responseValue() {
      if (variables.isEmpty()) {
        return connectorResponse.responseValue();
      } else {
        return variables;
      }
    }
  }
}
