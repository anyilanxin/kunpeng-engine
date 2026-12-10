/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 * under one or more contributor license agreements. Licensed under a proprietary license.
 * See the License.txt file for more information. You may not use this file
 * except in compliance with the proprietary license.
 */
package com.anyilanxin.connector.http.base;

import com.anyilanxin.connector.http.base.model.HttpCommonRequest;
import com.anyilanxin.connector.http.base.model.HttpCommonResult;
import com.anyilanxin.connector.http.base.model.auth.AuthenticationMapper;
import com.anyilanxin.connector.http.client.client.HttpClient;
import com.anyilanxin.connector.http.client.client.apache.CustomApacheHttpClient;
import com.anyilanxin.connector.http.client.model.HttpClientRequest;
import com.anyilanxin.connector.jackson.ConnectorsObjectMapperSupplier;
import tools.jackson.databind.ObjectMapper;

public class HttpService {

  private static final HttpClient HTTP_CLIENT = new CustomApacheHttpClient();
  private static final ObjectMapper OBJECT_MAPPER = ConnectorsObjectMapperSupplier.getCopy();

  public HttpCommonResult executeConnectorRequest(final HttpCommonRequest request) {
    final HttpClientRequest httpClientRequest = mapToHttpClientRequest(request);
    final HttpCommonResultMapper responseMapper = new HttpCommonResultMapper(OBJECT_MAPPER);
    return HTTP_CLIENT.execute(httpClientRequest, responseMapper).entity();
  }

  public HttpClientRequest mapToHttpClientRequest(final HttpCommonRequest request) {
    final HttpClientRequest httpClientRequest = new HttpClientRequest();
    httpClientRequest.setMethod(
        com.anyilanxin.connector.http.client.model.HttpMethod.valueOf(request.getMethod().name()));
    httpClientRequest.setUrl(request.getUrl());
    httpClientRequest.setHeaders(request.getHeaders().orElse(null));
    httpClientRequest.setQueryParameters(request.getQueryParameters());
    httpClientRequest.setBody(request.getBody());
    httpClientRequest.setAuthentication(AuthenticationMapper.map(request.getAuthentication()));
    httpClientRequest.setConnectionTimeoutInSeconds(request.getConnectionTimeoutInSeconds());
    httpClientRequest.setReadTimeoutInSeconds(request.getReadTimeoutInSeconds());
    httpClientRequest.setSkipEncoding(request.getSkipEncoding());
    httpClientRequest.setIgnoreNullValues(request.isIgnoreNullValues());
    httpClientRequest.setFollowRedirects(request.isFollowRedirects());
    return httpClientRequest;
  }
}
