/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 * under one or more contributor license agreements. Licensed under a proprietary license.
 * See the License.txt file for more information. You may not use this file
 * except in compliance with the proprietary license.
 */
package com.anyilanxin.connector.http.base.model.auth;

import com.anyilanxin.connector.http.client.model.auth.*;

public class AuthenticationMapper {

  public static HttpAuthentication map(Authentication auth) {
    if (auth == null) {
      return new com.anyilanxin.connector.http.client.model.auth.NoAuthentication();
    }

    return switch (auth) {
      case NoAuthentication noAuthentication ->
          new com.anyilanxin.connector.http.client.model.auth.NoAuthentication();
      case BasicAuthentication(String username, String password) ->
          new com.anyilanxin.connector.http.client.model.auth.BasicAuthentication(
              username, password);
      case BearerAuthentication(String token) ->
          new com.anyilanxin.connector.http.client.model.auth.BearerAuthentication(token);
      case ApiKeyAuthentication(ApiKeyLocation apiKeyLocation, String name, String value) ->
          new com.anyilanxin.connector.http.client.model.auth.ApiKeyAuthentication(
              com.anyilanxin.connector.http.client.model.auth.ApiKeyLocation.valueOf(
                  apiKeyLocation.name()),
              name,
              value);
      case OAuthAuthentication(
              String oauthTokenEndpoint,
              String clientId,
              String clientSecret,
              String audience,
              String clientAuthentication,
              String scopes) ->
          new com.anyilanxin.connector.http.client.model.auth.OAuthAuthentication(
              oauthTokenEndpoint, clientId, clientSecret, audience, clientAuthentication, scopes);
      default -> throw new IllegalArgumentException("Unsupported Authentication type");
    };
  }
}
