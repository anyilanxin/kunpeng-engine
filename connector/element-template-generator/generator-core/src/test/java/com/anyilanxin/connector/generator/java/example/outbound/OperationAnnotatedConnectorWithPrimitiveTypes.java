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
package com.anyilanxin.connector.generator.java.example.outbound;

import com.anyilanxin.connector.api.annotation.Header;
import com.anyilanxin.connector.api.annotation.Operation;
import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.annotation.Variable;
import com.anyilanxin.connector.api.outbound.OutboundConnectorProvider;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;

@OutboundConnector(name = "Connector with primitive types", type = "primitive-types-connector")
@ElementTemplate(id = "primitive-types-connector-id", name = "Connector with primitive types")
public class OperationAnnotatedConnectorWithPrimitiveTypes implements OutboundConnectorProvider {

  @Operation(name = "Add two integers", id = "add")
  public int addWithVariable(@Variable("a") int a, @Variable("b") int b) {
    return a + b;
  }

  @Operation(
      name = "Add two integers with variable and template property",
      id = "addWithVariableAndTemplateProperty")
  public int addWithVariableAndTemplateProperty(
      @Variable(name = "a") @TemplateProperty(label = "a prop") int a,
      @Variable(name = "b") @TemplateProperty(label = "b prop") int b) {
    return a + b;
  }

  @Operation(name = "Add two integers with headers", id = "addWithHeader")
  public int addWithHeader(@Header("a") int a, @Header("b") int b) {
    return a + b;
  }

  @Operation(
      name = "Add two integers with headers and template properties",
      id = "addWithHeaderAndTemplateProperty")
  public int addWithHeaderAndTemplateProperty(
      @Header(name = "a") @TemplateProperty(label = "a prop") int a,
      @Header("b") @TemplateProperty(label = "b prop") int b) {
    return a + b;
  }
}
