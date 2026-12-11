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

import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorElementType;
import com.anyilanxin.connector.generator.dsl.DropdownProperty;
import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownChoice;
import com.anyilanxin.connector.generator.dsl.ElementTemplate;
import com.anyilanxin.connector.generator.dsl.Property;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengInput;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengTaskHeader;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.BasicAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.BearerAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.NoAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.OAuth2;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty.Target;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.http.base.model.HttpMethod;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

public class HttpOutboundElementTemplateBuilderTest {

  @Test
  void propertyOrder() {
    // given
    final var operation =
        HttpOperation.builder()
            .id("someGetRequest")
            .label("Some GET request")
            .method(HttpMethod.GET)
            .pathFeelExpression(HttpFeelBuilder.string().part("/examples/").property("exampleId"))
            .properties(
                HttpOperationProperty.createStringProperty(
                    "exampleId", Target.PATH, "Example ID", true, "42"),
                HttpOperationProperty.createStringProperty(
                    "exampleName", Target.QUERY, "Example name", false, "foo"),
                HttpOperationProperty.createStringProperty(
                    "exampleDescription", Target.HEADER, "Example description", false, "bar"))
            .build();

    // when
    final var template = buildTemplate(List.of(), List.of(), List.of(operation));
    final var properties = template.properties();

    // then
    final var urlProperty = findByBindingName("url", properties);
    final var queryParametersProperty = findByBindingName("queryParameters", properties);
    final var headersProperty = findByBindingName("headers", properties);
    final var exampleIdProperty = findByBindingName("exampleId", properties);
    final var exampleNameProperty = findByBindingName("exampleName", properties);
    final var exampleDescriptionProperty = findByBindingName("exampleDescription", properties);

    assertThat(properties.indexOf(exampleIdProperty)).isLessThan(properties.indexOf(urlProperty));
    assertThat(properties.indexOf(exampleNameProperty))
        .isLessThan(properties.indexOf(queryParametersProperty));
    assertThat(properties.indexOf(exampleDescriptionProperty))
        .isLessThan(properties.indexOf(headersProperty));
  }

  @Test
  void resultExpressionPresent() {
    final var template = buildTemplate(List.of(), List.of(), List.of());
    final var properties = template.properties();
    assertThat(properties.stream().anyMatch(p -> "resultExpression".equals(p.getId()))).isTrue();
    final var resultExpression = findById("resultExpression", properties);
    assertThat(resultExpression.getType()).isEqualTo("Text");
    assertThat(resultExpression.getBinding()).isInstanceOf(KunpengTaskHeader.class);
    assertThat(resultExpression.getFeel()).isEqualTo(FeelMode.required);
  }

  @Test
  void resultVariablePresent() {
    final var template = buildTemplate(List.of(), List.of(), List.of());
    final var properties = template.properties();
    assertThat(properties.stream().anyMatch(p -> "resultVariable".equals(p.getId()))).isTrue();
    final var resultVariable = findById("resultVariable", properties);
    assertThat(resultVariable.getType()).isEqualTo("String");
    assertThat(resultVariable.getBinding()).isInstanceOf(KunpengTaskHeader.class);
  }

  @Test
  void errorExpressionPresent() {
    final var template = buildTemplate(List.of(), List.of(), List.of());
    final var properties = template.properties();
    assertThat(properties.stream().anyMatch(p -> "errorExpression".equals(p.getId()))).isTrue();
    final var errorExpression = findById("errorExpression", properties);
    assertThat(errorExpression.getType()).isEqualTo("Text");
    assertThat(errorExpression.getFeel()).isEqualTo(FeelMode.required);
    assertThat(errorExpression.getBinding()).isInstanceOf(KunpengTaskHeader.class);
    assertThat(errorExpression.getFeel()).isEqualTo(FeelMode.required);
  }

  @Nested
  class ServerProperties {

    @Test
    void multipleServers_discriminatorExpected() {
      // given
      final var servers =
          List.of(
              new HttpServerData("https://example.com", "Example server"),
              new HttpServerData("https://example.org", "Example server"));

      // when
      final var template = buildTemplate(servers, List.of(), List.of());
      final var properties = template.properties();

      // then
      final var serverProperty = findByBindingName("baseUrl", properties);
      assertThat(serverProperty.getType()).isEqualTo("Dropdown");
      assertThat(serverProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(((DropdownProperty) serverProperty).getChoices())
          .containsExactly(
              new DropdownChoice("Example server", "https://example.com"),
              new DropdownChoice("Example server", "https://example.org"));
      assertThat(serverProperty.getValue()).isEqualTo("https://example.com");
    }

    @Test
    void noServers_visiblePropertyExpected() {
      // given
      final List<HttpServerData> servers = List.of();

      // when
      final var template = buildTemplate(servers, List.of(), List.of());
      final var properties = template.properties();

      // then
      final var serverProperty = findByBindingName("baseUrl", properties);
      assertThat(serverProperty.getType()).isEqualTo("String");
      assertThat(serverProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(serverProperty.getConstraints().notEmpty()).isTrue();
    }

    @Test
    void singleServer_visibleStringExpected() {
      // given
      final var servers = List.of(new HttpServerData("https://example.com", "Example server"));

      // when
      final var template = buildTemplate(servers, List.of(), List.of());
      final var properties = template.properties();

      // then
      final var serverProperty = findByBindingName("baseUrl", properties);
      assertThat(serverProperty.getType()).isEqualTo("String");
      assertThat(serverProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(serverProperty.getValue()).isEqualTo("https://example.com");
    }
  }

  @Nested
  class Operations {

    @Test
    void multipleOperations_discriminatorExpected() {
      // given
      final var operations = List.of(getOperation(), postOperation());

      // when
      final var template = buildTemplate(List.of(), List.of(), operations);
      final var properties = template.properties();

      // then
      final var operationProperty = findByBindingName("operationId", properties);
      assertThat(operationProperty.getType()).isEqualTo("Dropdown");
      assertThat(operationProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(((DropdownProperty) operationProperty).getChoices())
          .containsExactly(
              new DropdownChoice("Some GET request", "someGetRequest"),
              new DropdownChoice("Some POST request", "somePostRequest"));
      assertThat(operationProperty.getValue()).isEqualTo("someGetRequest");
    }

    @Test
    void singleOperation_noVisibleExpected() {
      // given
      final var operations = List.of(getOperation());

      // when
      final var template = buildTemplate(List.of(), List.of(), operations);
      final var properties = template.properties();

      // then
      final var operationProperty = findByBindingName("operationId", properties);
      assertThat(operationProperty.getType()).isEqualTo("Hidden");
      assertThat(operationProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(operationProperty.getValue()).isEqualTo("someGetRequest");
    }

    private HttpOperation getOperation() {
      return HttpOperation.builder()
          .id("someGetRequest")
          .label("Some GET request")
          .method(HttpMethod.GET)
          .pathFeelExpression(HttpFeelBuilder.string().part("/examples/").property("exampleId"))
          .properties(
              HttpOperationProperty.createStringProperty(
                  "exampleId", Target.PATH, "Example ID", true, "42"),
              HttpOperationProperty.createStringProperty(
                  "exampleName", Target.QUERY, "Example name", false, "foo"),
              HttpOperationProperty.createStringProperty(
                  "exampleDescription", Target.HEADER, "Example description", false, "bar"))
          .build();
    }

    private HttpOperation postOperation() {
      return HttpOperation.builder()
          .id("somePostRequest")
          .label("Some POST request")
          .method(HttpMethod.POST)
          .pathFeelExpression(HttpFeelBuilder.string().part("/examples/").property("exampleId"))
          .properties(
              HttpOperationProperty.createStringProperty(
                  "exampleId", Target.PATH, "Example ID", true, "42"),
              HttpOperationProperty.createStringProperty(
                  "exampleName", Target.QUERY, "Example name", false, "foo"),
              HttpOperationProperty.createStringProperty(
                  "exampleDescription", Target.HEADER, "Example description", false, "bar"))
          .build();
    }
  }

  @Nested
  class Authentication {

    @Test
    void multipleAuths_dropdown() {
      // given
      final var auths = List.of(NoAuth.INSTANCE, BasicAuth.of("test"));

      // when
      final var template = buildTemplate(List.of(), auths, List.of());
      final var properties = template.properties();

      // then
      final var authProperty = findByBindingName("authentication.dropdown", properties);
      assertThat(authProperty.getType()).isEqualTo("Dropdown");
      assertThat(authProperty.getBinding()).isInstanceOf(KunpengProperty.class);
      final var basicAuthProperty = findByBindingName("authentication.type", properties);
      assertThat(basicAuthProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(((DropdownProperty) authProperty).getChoices())
          .containsExactly(
              new DropdownChoice("None", "noAuth"),
              new DropdownChoice("Basic (test)", "basic.test"));
    }

    @Test
    void singleAuth_noDropdown() {
      // given
      final List<HttpAuthentication> auths = List.of(NoAuth.INSTANCE);

      // when
      final var template = buildTemplate(List.of(), auths, List.of());
      final var properties = template.properties();

      // then
      final var authProperty = findByBindingName("authentication.type", properties);
      assertThat(authProperty.getType()).isEqualTo("Hidden");
      assertThat(authProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(authProperty.getValue()).isEqualTo("noAuth");
    }

    @Test
    void oauth2Auth() {
      // given
      final Set<String> scopes = new LinkedHashSet<>();
      scopes.add("scope1");
      scopes.add("scope2");
      final List<HttpAuthentication> auths = List.of(new OAuth2("https://my-token-endpoint", scopes));

      // when
      final var template = buildTemplate(List.of(), auths, List.of());
      final var properties = template.properties();

      // then
      final var authProperty = findByBindingName("authentication.type", properties);
      assertThat(authProperty.getType()).isEqualTo("Hidden");
      assertThat(authProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(authProperty.getValue()).isEqualTo("oauth-client-credentials-flow");

      final var tokenUrlProperty = findByBindingName("authentication.oauthTokenEndpoint", properties);
      assertThat(tokenUrlProperty.getType()).isEqualTo("String");
      assertThat(tokenUrlProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(tokenUrlProperty.getValue()).isEqualTo("https://my-token-endpoint");

      final var scopesProperty = findByBindingName("authentication.scopes", properties);
      assertThat(scopesProperty.getType()).isEqualTo("String");
      assertThat(scopesProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(scopesProperty.getValue()).isEqualTo("scope1 scope2");

      final var clientIdProperty = findByBindingName("authentication.clientId", properties);
      assertThat(clientIdProperty.getType()).isEqualTo("String");
      assertThat(clientIdProperty.getBinding()).isInstanceOf(KunpengInput.class);

      final var clientSecretProperty = findByBindingName("authentication.clientSecret", properties);
      assertThat(clientSecretProperty.getType()).isEqualTo("String");
      assertThat(clientSecretProperty.getBinding()).isInstanceOf(KunpengInput.class);
    }

    @Test
    void basicAuth() {
      // given
      final List<HttpAuthentication> auths = List.of(BasicAuth.of("test"));

      // when
      final var template = buildTemplate(List.of(), auths, List.of());
      final var properties = template.properties();

      // then
      final var authProperty = findByBindingName("authentication.type", properties);
      assertThat(authProperty.getType()).isEqualTo("Hidden");
      assertThat(authProperty.getBinding()).isInstanceOf(KunpengInput.class);
      assertThat(authProperty.getValue()).isEqualTo("basic");

      final var usernameProperty = findByBindingName("authentication.username", properties);
      assertThat(usernameProperty.getType()).isEqualTo("String");
      assertThat(usernameProperty.getBinding()).isInstanceOf(KunpengInput.class);

      final var passwordProperty = findByBindingName("authentication.password", properties);
      assertThat(passwordProperty.getType()).isEqualTo("String");
      assertThat(passwordProperty.getBinding()).isInstanceOf(KunpengInput.class);
    }

    @Test
    void bearerTokenAuth() {
      // given
      final List<HttpAuthentication> auths = List.of(BearerAuth.INSTANCE);

      // when
      final var template = buildTemplate(List.of(), auths, List.of());
      final var properties = template.properties();

      // then
      final var authProperty = findByBindingName("authentication.type", properties);
      assertThat(authProperty.getType()).isEqualTo("Hidden");
      assertThat(authProperty.getValue()).isEqualTo("bearer");
      assertThat(authProperty.getBinding()).isInstanceOf(KunpengInput.class);

      final var tokenProperty = findByBindingName("authentication.token", properties);
      assertThat(tokenProperty.getType()).isEqualTo("String");
      assertThat(tokenProperty.getBinding()).isInstanceOf(KunpengInput.class);
    }
  }

  ElementTemplate buildTemplate(
    final List<HttpServerData> servers,
    final List<HttpAuthentication> authentications,
    List<HttpOperation> operations) {
    if (operations.isEmpty()) {
      operations =
          List.of(
              HttpOperation.builder()
                  .id("someGetRequest")
                  .label("Some GET request")
                  .method(HttpMethod.GET)
                  .pathFeelExpression(
                      HttpFeelBuilder.string().part("/examples/").property("exampleId"))
                  .properties(
                      HttpOperationProperty.createStringProperty(
                          "exampleId", Target.PATH, "Example ID", true, "42"),
                      HttpOperationProperty.createStringProperty(
                          "exampleName", Target.QUERY, "Example name", false, "foo"),
                      HttpOperationProperty.createStringProperty(
                          "exampleDescription", Target.HEADER, "Example description", false, "bar"))
                  .build());
    }

    return HttpOutboundElementTemplateBuilder.create()
        .id("testTemplate")
        .name("Test template")
        .description("My test template")
        .documentationRef("https://docs.camunda.io")
        .version(42)
        .servers(servers)
        .authentication(authentications)
        .operations(operations)
        .elementType(
            new ConnectorElementType(Set.of(BpmnType.TASK), BpmnType.SERVICE_TASK, null, null))
        .build();
  }

  private Property findByBindingName(final String name, final List<Property> properties) {
    return properties.stream()
        .filter(
            p -> {
              final Object binding = p.getBinding();
              return (binding instanceof KunpengInput
                      && ((KunpengInput) p.getBinding()).name().equals(name))
                  || (binding instanceof KunpengProperty
                      && ((KunpengProperty) p.getBinding()).name().equals(name));
            })
        .findFirst()
        .get();
  }

  private Property findById(final String id, final List<Property> properties) {
    return properties.stream().filter(p -> id.equals(p.getId())).findFirst().get();
  }
}
