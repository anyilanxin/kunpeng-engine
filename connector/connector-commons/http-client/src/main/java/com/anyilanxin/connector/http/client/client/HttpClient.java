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
package com.anyilanxin.connector.http.client.client;

import com.anyilanxin.connector.http.client.mapper.HttpResponse;
import com.anyilanxin.connector.http.client.mapper.ResponseMapper;
import com.anyilanxin.connector.http.client.mapper.ResponseMappers;
import com.anyilanxin.connector.http.client.mapper.StreamingHttpResponse;
import com.anyilanxin.connector.http.client.model.HttpClientRequest;

public interface HttpClient {

  /**
   * Executes the given {@link HttpClientRequest} and maps the response body using the provided
   * {@code bodyMapper} function. The response is automatically closed after the mapping is done to
   * prevent resource leaks.
   *
   * @param request the {@link HttpClientRequest} to execute
   * @param responseMapper a function that maps the response to the desired type
   * @param <T> the type of the mapped body
   * @return the result of the request with the mapped body
   * @see ResponseMappers for common body mappers
   */
  <T> HttpResponse<T> execute(HttpClientRequest request, ResponseMapper<T> responseMapper);

  /**
   * Executes the request with the body stream left open. The caller MUST close {@link
   * StreamingHttpResponse#body()} to release the connection and dispose the client.
   */
  StreamingHttpResponse executeStreaming(HttpClientRequest request);
}
