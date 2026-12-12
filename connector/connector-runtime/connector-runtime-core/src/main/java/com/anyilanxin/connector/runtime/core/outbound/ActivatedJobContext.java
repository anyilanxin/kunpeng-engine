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

import com.anyilanxin.connector.api.outbound.JobContext;
import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import java.util.Map;
import java.util.function.Supplier;

public class ActivatedJobContext implements JobContext {

  private final ActivatedJob activatedJob;
  private final Supplier<String> variables;

  public ActivatedJobContext(ActivatedJob activatedJob, Supplier<String> variables) {
    this.activatedJob = activatedJob;
    this.variables = variables;
  }

  @Override
  public long getJobKey() {
    return activatedJob.getKey();
  }

  @Override
  public Map<String, String> getCustomHeaders() {
    return activatedJob.getCustomHeaders();
  }

  @Override
  public String getVariables() {
    return variables.get();
  }

  @Override
  public String getType() {
    return activatedJob.getType();
  }

  @Override
  public long getProcessInstanceKey() {
    return activatedJob.getProcessInstanceId();
  }

  @Override
  public String getBpmnProcessId() {
    return activatedJob.getProcessDefinitionKey();
  }

  @Override
  public int getProcessDefinitionVersion() {
    return activatedJob.getProcessDefinitionVersion();
  }

  @Override
  public long getProcessDefinitionKey() {
    return activatedJob.getProcessDefinitionId();
  }

  @Override
  public String getElementId() {
    return activatedJob.getActivityDefinitionKey();
  }

  @Override
  public long getElementInstanceKey() {
    return activatedJob.getActivityInstanceId();
  }

  @Override
  public String getTenantId() {
    return activatedJob.getTenantId();
  }
}
