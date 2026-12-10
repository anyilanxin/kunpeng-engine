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
package com.anyilanxin.connector.http.client.exception;

import com.anyilanxin.connector.api.error.ConnectorException;
import com.anyilanxin.connector.api.error.ConnectorExceptionBuilder;
import com.anyilanxin.connector.http.client.HttpClientObjectMapperSupplier;
import com.anyilanxin.connector.http.client.mapper.StreamingHttpResponse;
import com.anyilanxin.connector.http.client.utils.HeadersHelper;
import com.anyilanxin.connector.http.client.utils.JsonHelper;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ConnectorExceptionMapper {

  private static final Logger LOGGER = LoggerFactory.getLogger(ConnectorExceptionMapper.class);

  public static ConnectorException from(StreamingHttpResponse result) {
    String status = String.valueOf(result.status());
    String reason = Optional.ofNullable(result.reason()).orElse("[no reason]");
    Map<String, List<String>> headers = result.headers();
    Object body = null;

    try (InputStream bodyStream = result.body()) {
      if (bodyStream != null) {
        var bodyString = new String(bodyStream.readAllBytes());
        if (JsonHelper.isJsonStringValid(bodyString)) {
          body = HttpClientObjectMapperSupplier.getCopy().readValue(bodyString, Map.class);
        } else {
          body = bodyString;
        }
      }
    } catch (IOException e) {
      LOGGER.error("Failed to read response body for error mapping", e);
    }

    Map<String, Object> response = new HashMap<>();
    response.put("headers", HeadersHelper.flattenHeaders(headers));
    response.put("body", body);
    return new ConnectorExceptionBuilder()
        .errorCode(status)
        .message(reason)
        .errorVariables(Map.of("response", response))
        .build();
  }

  public static ConnectorException from(Throwable e) {
    if (e instanceof ConnectorException) {
      return (ConnectorException) e;
    }
    return new ConnectorExceptionBuilder()
        .errorCode("500")
        .message("Error while executing an HTTP request: " + e.getMessage())
        .cause(e)
        .build();
  }
}
