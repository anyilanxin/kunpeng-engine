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
package com.anyilanxin.connector.runtime.core.testutil.response;

import com.anyilanxin.orcheng.client.command.processinstance.CreateProcessInstanceWithResultCommandResponse;
import java.util.Map;
import tools.jackson.databind.ObjectMapper;

public class ProcessInstanceResultDummy
    implements CreateProcessInstanceWithResultCommandResponse {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private final Map<String, Object> variables;

  public ProcessInstanceResultDummy(Map<String, Object> variables) {
    this.variables = variables;
  }

  @Override
  public long getProcessInstanceId() {
    return 42L;
  }

  @Override
  public String getVariables() {
    return MAPPER.writeValueAsString(variables);
  }

  @Override
  public String getTenantId() {
    return "default";
  }
}
