/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 * under one or more contributor license agreements. See the NOTICE file
 * distributed with this work for additional information regarding copyright
 * ownership. Camunda licenses this file to you under the Apache License,
 * Version 2.0; you may not use this file except in compliance with the License.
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
package com.anyilanxin.connector.rest;

import com.anyilanxin.connector.generator.java.ClassBasedTemplateGenerator;
import com.anyilanxin.connector.jackson.ConnectorsObjectMapperSupplier;
import tools.jackson.core.JacksonException;
import com.anyilanxin.connector.rest.outbound.HttpJsonOutboundFunction;

public class GenerateElementTemplate {

  public static void main(String[] args) throws JacksonException {
    System.out.println(
        ConnectorsObjectMapperSupplier.getCopy()
            .writeValueAsString(
                new ClassBasedTemplateGenerator().generate(HttpJsonOutboundFunction.class)));
  }
}
