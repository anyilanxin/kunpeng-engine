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
package com.anyilanxin.connector.generator.dsl.http;

import com.anyilanxin.connector.generator.dsl.DropdownProperty;
import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownChoice;
import com.anyilanxin.connector.generator.dsl.HiddenProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengInput;
import com.anyilanxin.connector.generator.dsl.PropertyBuilder;
import com.anyilanxin.connector.generator.dsl.PropertyConstraints;
import com.anyilanxin.connector.generator.dsl.StringProperty;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.http.base.model.auth.ApiKeyAuthentication;
import com.anyilanxin.connector.http.base.model.auth.BasicAuthentication;
import com.anyilanxin.connector.http.base.model.auth.BearerAuthentication;
import com.anyilanxin.connector.http.base.model.auth.NoAuthentication;
import com.anyilanxin.connector.http.base.model.auth.OAuthAuthentication;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public interface HttpAuthentication {

  static List<PropertyBuilder> getPropertyPrefabs(final HttpAuthentication auth) {
    if (auth instanceof OAuth2) {
      return List.of(
          HiddenProperty.builder()
              .id(OAuthAuthentication.TYPE)
              .value(OAuthAuthentication.TYPE)
              .group("authentication")
              .binding(new KunpengInput("authentication.type")),
          StringProperty.builder()
              .id("authentication.oauthTokenEndpoint")
              .label("Oauth token endpoint")
              .description("The OAuth token endpoint")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .value(((OAuth2) auth).tokenUrl())
              .binding(new KunpengInput("authentication.oauthTokenEndpoint")),
          StringProperty.builder()
              .id("authentication.clientId")
              .label("Client id")
              .description("Your application's client ID from the OAuth client")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.clientId")),
          StringProperty.builder()
              .id("authentication.clientSecret")
              .label("Client secret")
              .description("Your application's client secret from the OAuth client")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.clientSecret")),
          StringProperty.builder()
              .id("authentication.audience")
              .label("Audience")
              .description("The unique identifier of the target API you want to access (optional)")
              .optional(true)
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.audience")),
          StringProperty.builder()
              .id("authentication.scopes")
              .label("Scopes")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .description(
                  "The scopes which you want to request authorization for (e.g.read:contacts)")
              .value(String.join(" ", ((OAuth2) auth).scopes()))
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.scopes")));
    }
    if (auth instanceof final BasicAuth basic) {
      return List.of(
          HiddenProperty.builder()
              .id(BasicAuthentication.TYPE + "." + basic.key)
              .value(BasicAuthentication.TYPE)
              .group("authentication")
              .binding(new KunpengInput("authentication.type")),
          StringProperty.builder()
              .id("authentication.username" + "." + auth.id())
              .label("Username")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.username")),
          StringProperty.builder()
              .id("authentication.password" + "." + auth.id())
              .label("Password")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.password")));
    }
    if (auth instanceof BearerAuth) {
      return List.of(
          HiddenProperty.builder()
              .id(BearerAuthentication.TYPE)
              .value(BearerAuthentication.TYPE)
              .group("authentication")
              .binding(new KunpengInput("authentication.type")),
          StringProperty.builder()
              .id("authentication.token")
              .label("Bearer token")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.token")));
    }
    if (auth instanceof NoAuth) {
      return List.of(
          HiddenProperty.builder()
              .id(NoAuthentication.TYPE)
              .value(NoAuthentication.TYPE)
              .group("authentication")
              .binding(new KunpengInput("authentication.type")));
    }

    if (auth instanceof final ApiKey apiKey) {
      final List<PropertyBuilder> propertyBuilderList = new ArrayList<>();
      propertyBuilderList.add(
          HiddenProperty.builder()
              .id(ApiKeyAuthentication.TYPE + "." + apiKey.key)
              .value(ApiKeyAuthentication.TYPE)
              .group("authentication")
              .binding(new KunpengInput("authentication.type")));
      if (apiKey.in.isBlank()) {
        propertyBuilderList.add(
            DropdownProperty.builder()
                .choices(
                    List.of(
                        new DropdownChoice("Headers", "headers"),
                        new DropdownChoice("Query parameters", "query")))
                .id("authentication.apiKeyLocation." + apiKey.key)
                .label("API key location")
                .value("headers")
                .group("authentication")
                .binding(new KunpengInput("authentication.apiKeyLocation")));
      } else {
        propertyBuilderList.add(
            HiddenProperty.builder()
                .id("authentication.apiKeyLocation." + apiKey.key)
                .value(apiKey.in)
                .group("authentication")
                .binding(new KunpengInput("authentication.apiKeyLocation")));
      }
      if (apiKey.key.isBlank()) {
        propertyBuilderList.add(
            StringProperty.builder()
                .id("authentication.name." + apiKey.key)
                .label("API key name")
                .value(apiKey.key() != null ? apiKey.key() : "")
                .optional(false)
                .constraints(PropertyConstraints.builder().notEmpty(true).build())
                .group("authentication")
                .binding(new KunpengInput("authentication.name")));
      } else {
        propertyBuilderList.add(
            HiddenProperty.builder()
                .id("authentication.name." + apiKey.key)
                .label("API key name")
                .value(apiKey.key() != null ? apiKey.key() : "")
                .optional(false)
                .constraints(PropertyConstraints.builder().notEmpty(true).build())
                .group("authentication")
                .binding(new KunpengInput("authentication.name")));
      }
      propertyBuilderList.add(
          StringProperty.builder()
              .id("authentication.value." + apiKey.key)
              .label("API key value")
              .value(apiKey.value() != null ? apiKey.value() : "")
              .optional(false)
              .constraints(PropertyConstraints.builder().notEmpty(true).build())
              .feel(FeelMode.optional)
              .group("authentication")
              .binding(new KunpengInput("authentication.value")));
      return propertyBuilderList;
    }

    throw new IllegalArgumentException("Unknown authentication type: " + auth);
  }

  /** Human-readable id */
  String label();

  /** Connector-readable ID */
  String id();

  class NoAuth implements HttpAuthentication {

    public static final NoAuth INSTANCE = new NoAuth();

    @Override
    public String label() {
      return "None";
    }

    @Override
    public String id() {
      return NoAuthentication.TYPE;
    }
  }

  class BasicAuth implements HttpAuthentication {

    public final String key;

    public BasicAuth(final String key) {
      this.key = key;
    }

    public BasicAuth() {
      key = "";
    }

    public static BasicAuth of(final String key) {
      return new BasicAuth(key);
    }

    public String key() {
      return key;
    }

    @Override
    public String label() {
      return "Basic";
    }

    @Override
    public String id() {
      return BasicAuthentication.TYPE + "." + key;
    }
  }

  record ApiKey(String in, String key, String value) implements HttpAuthentication {

    @Override
    public String label() {
      return "API key";
    }

    @Override
    public String id() {
      return ApiKeyAuthentication.TYPE + "." + key;
    }
  }

  class BearerAuth implements HttpAuthentication {

    public static final BearerAuth INSTANCE = new BearerAuth();

    @Override
    public String label() {
      return "Bearer token";
    }

    @Override
    public String id() {
      return BearerAuthentication.TYPE;
    }
  }

  record OAuth2(String tokenUrl, Set<String> scopes) implements HttpAuthentication {

    @Override
    public String label() {
      return "OAuth 2.0";
    }

    @Override
    public String id() {
      return OAuthAuthentication.TYPE;
    }
  }
}
