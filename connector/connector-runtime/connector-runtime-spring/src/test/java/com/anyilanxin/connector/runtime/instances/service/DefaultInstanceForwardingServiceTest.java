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
package com.anyilanxin.connector.runtime.instances.service;

import static org.mockito.Mockito.*;

import tools.jackson.core.type.TypeReference;
import com.anyilanxin.connector.jackson.ConnectorsObjectMapperSupplier;
import com.anyilanxin.connector.runtime.core.http.InstanceForwardingHttpClient;
import com.anyilanxin.connector.runtime.outbound.controller.OutboundConnectorResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

public class DefaultInstanceForwardingServiceTest {

  @Test
  public void shouldForwardRequest_whenHeadlessService() throws IOException, InterruptedException {
    // Given
    InstanceForwardingHttpClient mockHttpClient = mock(InstanceForwardingHttpClient.class);
    String method = "POST";
    String path = "/api/forward?param=value&param2=value2";
    List<OutboundConnectorResponse> body =
        List.of(
            new OutboundConnectorResponse(
                "HTTP JSON", "com.anyilanxin.connector:http-json:1", List.of("url"), null, true, "runtime-1"));
    DefaultInstanceForwardingService service =
        new DefaultInstanceForwardingService(mockHttpClient, "localhost");
    var mockHttpServletRequest = new MockHttpServletRequest(method, path);
    mockHttpServletRequest.setContent(
        ConnectorsObjectMapperSupplier.getCopy().writeValueAsBytes(body));
    mockHttpServletRequest.addHeader("Authorization", "Bearer token");

    // When
    TypeReference<List<OutboundConnectorResponse>> responseType = new TypeReference<>() {};
    service.forwardAndReduce(mockHttpServletRequest, responseType);

    // Then
    verify(mockHttpClient, times(1))
        .execute(
            "POST",
            "/api/forward?param=value&param2=value2",
            ConnectorsObjectMapperSupplier.getCopy().writeValueAsString(body),
            Map.of("Authorization", "Bearer token"),
            responseType,
            "localhost");
  }
}
