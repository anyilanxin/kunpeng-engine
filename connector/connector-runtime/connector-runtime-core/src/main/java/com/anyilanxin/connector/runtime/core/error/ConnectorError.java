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
package com.anyilanxin.connector.runtime.core.error;

import static com.anyilanxin.connector.feel.FeelConnectorFunctionProvider.*;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonSubTypes.Type;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;

@JsonTypeInfo(use = Id.NAME, property = ERROR_TYPE_PROPERTY)
@JsonSubTypes({
  @Type(value = BpmnError.class, name = BPMN_ERROR_TYPE_VALUE),
  @Type(value = JobError.class, name = JOB_ERROR_TYPE_VALUE),
  @Type(value = IgnoreError.class, name = IGNORE_ERROR_TYPE_VALUE)
})
public sealed interface ConnectorError permits BpmnError, JobError, IgnoreError {}
