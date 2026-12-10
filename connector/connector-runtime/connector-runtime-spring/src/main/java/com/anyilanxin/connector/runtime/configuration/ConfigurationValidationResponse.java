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
package com.anyilanxin.connector.runtime.configuration;

import com.anyilanxin.connector.api.validation.ConfigurationValidationResult;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;

/**
 * HTTP response of the configuration validation endpoint. {@code code} and {@code message} are
 * omitted when absent, so a success serializes to {@code {"status":"SUCCESS"}}.
 */
@JsonInclude(Include.NON_NULL)
public record ConfigurationValidationResponse(
    ConfigurationValidationResult.Status status, String code, String message) {

  public static ConfigurationValidationResponse from(ConfigurationValidationResult result) {
    return new ConfigurationValidationResponse(result.status(), result.code(), result.message());
  }
}
