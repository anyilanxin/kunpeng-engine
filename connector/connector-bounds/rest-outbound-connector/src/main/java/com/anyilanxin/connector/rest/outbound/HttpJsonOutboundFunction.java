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
package com.anyilanxin.connector.rest.outbound;

import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.outbound.OutboundConnectorFunction;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate.PropertyGroup;
import com.anyilanxin.connector.http.base.HttpService;
import com.anyilanxin.connector.http.base.model.HttpCommonResult;
import com.anyilanxin.connector.rest.model.HttpJsonRequest;

@OutboundConnector(
    name = "HTTP REST",
    inputVariables = {
      "url",
      "method",
      "authentication",
      "headers",
      "queryParameters",
      "skipEncoding",
      "connectionTimeoutInSeconds",
      "readTimeoutInSeconds",
      "body",
      "groupSetCookieHeaders",
      "ignoreNullValues",
      "followRedirects"
    },
    type = HttpJsonOutboundFunction.TYPE)
@ElementTemplate(
    engineVersion = "^8.9",
    id = "com.anyilanxin.connector:http-json-v2",
    name = "REST Outbound Connector",
    description = "Invoke REST API",
    keywords = {
      "HTTP",
      "REST",
      "API call",
      "web request",
      "GET",
      "POST",
      "PUT",
      "PATCH",
      "DELETE",
      "fetch data",
      "send request",
      "invoke API"
    },
    inputDataClass = HttpJsonRequest.class,
    outputDataClass = HttpCommonResult.class,
    version = 13,
    defaultResultExpression =
        """
                            {
                              myResponseBody: response.body
                              // Use Expression to extract values, e.g.,:
                              // myUserId: response.body.post.userId
                            }
                            """,
    propertyGroups = {
      @PropertyGroup(id = "authentication", label = "Authentication"),
      @PropertyGroup(id = "endpoint", label = "HTTP endpoint"),
      @PropertyGroup(id = "timeout", label = "Connection timeout"),
      @PropertyGroup(id = "payload", label = "Payload")
    },
    documentationRef = "https://docs.camunda.io/docs/components/connectors/protocol/rest/",
    icon = "icon.svg")
public class HttpJsonOutboundFunction implements OutboundConnectorFunction {

  public static final String TYPE = "com.anyilanxin.connector:http-json:1";

  private final HttpService httpService;

  public HttpJsonOutboundFunction() {
    this(new HttpService());
  }

  HttpJsonOutboundFunction(final HttpService httpService) {
    this.httpService = httpService;
  }

  @Override
  public Object execute(final OutboundConnectorContext context) {
    final var request = context.bindVariables(HttpJsonRequest.class);
    return httpService.executeConnectorRequest(request);
  }
}
