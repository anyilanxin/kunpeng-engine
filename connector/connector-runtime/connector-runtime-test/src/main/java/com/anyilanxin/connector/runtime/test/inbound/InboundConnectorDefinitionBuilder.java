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
package com.anyilanxin.connector.runtime.test.inbound;

import com.anyilanxin.connector.api.inbound.InboundConnectorDefinition;
import com.anyilanxin.connector.runtime.core.inbound.ProcessElementWithRuntimeData;
import java.util.List;

/** Test helper class for creating an {@link InboundConnectorDefinition} with a fluent API. */
public class InboundConnectorDefinitionBuilder {

  private String type = "test-connector";

  private String tenantId = "test-tenant";

  private String deduplicationId = "test-deduplication-id";

  private String physicalTenantId = "default";

  private List<ProcessElementWithRuntimeData> elements =
      List.of(
          new ProcessElementWithRuntimeData("test-process", 1, 1L, "test-element", "<default>"));

  public static InboundConnectorDefinitionBuilder create() {
    return new InboundConnectorDefinitionBuilder();
  }

  public InboundConnectorDefinitionBuilder tenantId(String tenantId) {
    this.tenantId = tenantId;
    return this;
  }

  public InboundConnectorDefinitionBuilder type(String type) {
    this.type = type;
    return this;
  }

  public InboundConnectorDefinitionBuilder deduplicationId(String deduplicationId) {
    this.deduplicationId = deduplicationId;
    return this;
  }

  public InboundConnectorDefinitionBuilder physicalTenantId(String physicalTenantId) {
    this.physicalTenantId = physicalTenantId;
    return this;
  }

  public InboundConnectorDefinitionBuilder elements(List<ProcessElementWithRuntimeData> elements) {
    this.elements = elements;
    return this;
  }

  public InboundConnectorDefinitionBuilder elements(ProcessElementWithRuntimeData... elements) {
    this.elements = List.of(elements);
    return this;
  }

  public InboundConnectorDefinition build() {
    return new InboundConnectorDefinition(
        type, tenantId, deduplicationId, elements, physicalTenantId);
  }
}
