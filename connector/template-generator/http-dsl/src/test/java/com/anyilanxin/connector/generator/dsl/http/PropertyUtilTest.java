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

import static com.anyilanxin.connector.generator.dsl.http.PropertyUtil.authPropertyGroup;
import static com.anyilanxin.connector.generator.dsl.http.PropertyUtil.parametersPropertyGroup;
import static com.anyilanxin.connector.generator.dsl.http.PropertyUtil.serverDiscriminatorPropertyGroup;
import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorElementType;
import com.anyilanxin.connector.generator.dsl.ElementTemplate;
import com.anyilanxin.connector.generator.dsl.Property;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengInput;
import com.anyilanxin.connector.generator.dsl.PropertyGroup;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.BearerAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.NoAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.OAuth2;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty.Target;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.http.base.model.HttpMethod;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

public class PropertyUtilTest {

  // ---------------------------------------------------------------------------
  // Helpers
  // ---------------------------------------------------------------------------

  private static HttpOperation opWithAuth(final String id, final List<HttpAuthentication> authOverride) {
    return new HttpOperation(
        id,
        id,
        HttpFeelBuilder.string().part("/path"),
        HttpMethod.GET,
        null,
        List.of(),
        authOverride);
  }

  private static HttpOperation opNoOverride(final String id) {
    return opWithAuth(id, null);
  }

  // ---------------------------------------------------------------------------
  // serverDiscriminatorPropertyGroup
  // ---------------------------------------------------------------------------

  @Test
  void serverDiscriminator_singleServer_shouldBeStringPropertyWithServerUrl() {
    final var server = new HttpServerData("https://api.example.com", "Example API");
    final var group = serverDiscriminatorPropertyGroup(List.of(server));

    assertThat(group.properties()).hasSize(1);
    final var prop = group.properties().getFirst();
    assertThat(prop.getType()).isEqualTo("String");
    assertThat(prop.getValue()).isEqualTo("https://api.example.com");
    assertThat(prop.getId()).isEqualTo("baseUrl");
  }

  @Test
  void serverDiscriminator_noServers_shouldBeStringPropertyWithNoDefaultValue() {
    final var group = serverDiscriminatorPropertyGroup(List.of());

    assertThat(group.properties()).hasSize(1);
    final var prop = group.properties().getFirst();
    assertThat(prop.getType()).isEqualTo("String");
    assertThat(prop.getId()).isEqualTo("baseUrl");
  }

  @Test
  void serverDiscriminator_nullServers_shouldBehaveLikeNoServers() {
    final var group = serverDiscriminatorPropertyGroup(null);

    assertThat(group.properties()).hasSize(1);
    final var prop = group.properties().getFirst();
    assertThat(prop.getType()).isEqualTo("String");
    assertThat(prop.getId()).isEqualTo("baseUrl");
  }

  @Test
  void serverDiscriminator_multipleServers_shouldBeDropdown() {
    final var servers =
        List.of(
            new HttpServerData("https://api1.example.com", "API 1"),
            new HttpServerData("https://api2.example.com", "API 2"));
    final var group = serverDiscriminatorPropertyGroup(servers);

    assertThat(group.properties()).hasSize(1);
    assertThat(group.properties().getFirst().getType()).isEqualTo("Dropdown");
  }

  // ---------------------------------------------------------------------------
  // authPropertyGroup — deduplication
  // ---------------------------------------------------------------------------

  @Test
  void authGroup_allOpsWithSameSingleOverrideAuth_shouldBeUnconditional() {
    // All 3 operations have the same bearer auth override — the Console API scenario
    final var bearer = BearerAuth.INSTANCE;
    final var op1 = opWithAuth("op1", List.of(bearer));
    final var op2 = opWithAuth("op2", List.of(bearer));
    final var op3 = opWithAuth("op3", List.of(bearer));

    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);
    final var result = authPropertyGroup(globalAuth, List.of(op1, op2, op3));

    assertThat(result.unconditional()).isTrue();
    // All properties must have no condition
    assertThat(result.group().properties()).isNotEmpty();
    assertThat(result.group().properties()).allMatch(p -> p.getCondition() == null);
  }

  @Test
  void authGroup_allOpsWithSameSingleOverrideAuth_shouldEmitExactlyOneSetOfProperties() {
    final var bearer = BearerAuth.INSTANCE;
    final var ops =
        List.of(
            opWithAuth("op1", List.of(bearer)),
            opWithAuth("op2", List.of(bearer)),
            opWithAuth("op3", List.of(bearer)));

    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);
    final var result = authPropertyGroup(globalAuth, ops);

    // BearerAuth emits: hidden authType discriminator + hidden bearer type setter + bearer token
    // = 3 properties. Should have exactly 3, not 3×3=9
    assertThat(result.group().properties()).hasSize(3);
  }

  @Test
  void authGroup_mixedOps_someGlobalSomeOverride_shouldBeConditional() {
    final var bearer = BearerAuth.INSTANCE;
    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);

    final var opGlobal1 = opNoOverride("op1");
    final var opGlobal2 = opNoOverride("op2");
    final var opOverride = opWithAuth("op3", List.of(bearer));

    final var result = authPropertyGroup(globalAuth, List.of(opGlobal1, opGlobal2, opOverride));

    assertThat(result.unconditional()).isFalse();
    // At least some properties must have conditions
    assertThat(result.group().properties()).anyMatch(p -> p.getCondition() != null);
  }

  @Test
  void authGroup_mixedOps_shouldNotDuplicatePropertiesForSharedAuth() {
    final var bearer = BearerAuth.INSTANCE;
    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);

    // op1 and op2 both override with bearer — should produce one set of bearer props
    final var op1 = opWithAuth("op1", List.of(bearer));
    final var op2 = opWithAuth("op2", List.of(bearer));
    final var op3 = opNoOverride("op3"); // uses global NoAuth

    final var result = authPropertyGroup(globalAuth, List.of(op1, op2, op3));

    // bearer group: 3 props (authType discriminator + bearer type + token)
    // noAuth group: 2 props (authType discriminator + noAuth type)
    // total: 5 — not 3+3+2=8 (the pre-dedup count)
    assertThat(result.group().properties()).hasSize(5);
  }

  @Test
  void authGroup_distinctOauthConfigsWithSameId_shouldNotBeDeduplicated() {
    final var contactsOauth = new OAuth2("https://token.example.com", Set.of("read:contacts"));
    final var dealsOauth = new OAuth2("https://token.example.com", Set.of("read:deals"));

    final var contacts = opWithAuth("contacts", List.of(contactsOauth));
    final var deals = opWithAuth("deals", List.of(dealsOauth));

    final var result = authPropertyGroup(List.of(NoAuth.INSTANCE), List.of(contacts, deals));

    assertThat(result.unconditional()).isFalse();
    assertThat(result.group().properties())
        .filteredOn(
            property ->
                property.getBinding() instanceof final OrchengInput binding
                    && "authentication.scopes".equals(binding.name()))
        .extracting(Property::getValue)
        .containsExactlyInAnyOrder("read:contacts", "read:deals");
  }

  // ---------------------------------------------------------------------------
  // HttpOutboundElementTemplateBuilder — group ordering
  // ---------------------------------------------------------------------------

  @Test
  void builder_unconditionalAuth_shouldPlaceAuthBeforeOperation() {
    final var bearer = BearerAuth.INSTANCE;
    final var op1 = opWithAuth("op1", List.of(bearer));
    final var op2 = opWithAuth("op2", List.of(bearer));

    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);
    final ElementTemplate template =
        HttpOutboundElementTemplateBuilder.create()
            .id("test")
            .name("Test")
            .servers(new HttpServerData("https://api.example.com", "Example"))
            .operations(List.of(op1, op2))
            .authentication(globalAuth)
            .elementType(
                new ConnectorElementType(Set.of(BpmnType.TASK), BpmnType.SERVICE_TASK, null, null))
            .build();

    final List<String> groupIds = template.groups().stream().map(PropertyGroup::id).toList();
    final int authIdx = groupIds.indexOf("authentication");
    final int opIdx = groupIds.indexOf("operation");
    assertThat(authIdx).isLessThan(opIdx);
  }

  @Test
  void builder_conditionalAuth_shouldPlaceOperationBeforeAuth() {
    final var bearer = BearerAuth.INSTANCE;
    // op1 uses bearer override, op2 uses global NoAuth → mixed → conditional
    final var op1 = opWithAuth("op1", List.of(bearer));
    final var op2 = opNoOverride("op2");

    final List<HttpAuthentication> globalAuth = List.of(NoAuth.INSTANCE);
    final ElementTemplate template =
        HttpOutboundElementTemplateBuilder.create()
            .id("test")
            .name("Test")
            .servers(new HttpServerData("https://api.example.com", "Example"))
            .operations(List.of(op1, op2))
            .authentication(globalAuth)
            .elementType(
                new ConnectorElementType(Set.of(BpmnType.TASK), BpmnType.SERVICE_TASK, null, null))
            .build();

    final List<String> groupIds = template.groups().stream().map(PropertyGroup::id).toList();
    final int authIdx = groupIds.indexOf("authentication");
    final int opIdx = groupIds.indexOf("operation");
    assertThat(opIdx).isLessThan(authIdx);
  }

  @Test
  void builder_nullServers_shouldBehaveLikeEmptyServers() {
    final var template =
        HttpOutboundElementTemplateBuilder.create()
            .id("test")
            .name("Test")
            .operations(List.of(opNoOverride("op1")))
            .authentication(List.of(NoAuth.INSTANCE))
            .elementType(
                new ConnectorElementType(Set.of(BpmnType.TASK), BpmnType.SERVICE_TASK, null, null))
            .build();

    final var serverGroup =
        template.groups().stream().filter(group -> "server".equals(group.id())).findFirst();

    assertThat(serverGroup).isPresent();
    assertThat(serverGroup.orElseThrow().properties()).hasSize(1);
    assertThat(serverGroup.orElseThrow().properties().getFirst().getId()).isEqualTo("baseUrl");
    assertThat(serverGroup.orElseThrow().properties().getFirst().getType()).isEqualTo("String");
  }

  // ---------------------------------------------------------------------------
  // Original test
  // ---------------------------------------------------------------------------

  @Test
  void shouldAddCorrectHeader() {
    // given
    final HttpOperationProperty property =
        HttpOperationProperty.createHiddenProperty(
            "Content-Type", Target.HEADER, "", true, "multipart/form-data");
    final HttpOperation httpOperation =
        new HttpOperation(
            "POST_/mypath",
            "POST_/mypath",
            HttpFeelBuilder.string().part("/hello"),
            HttpMethod.GET,
            HttpFeelBuilder.string().part("body"),
            List.of(property),
            null);

    // when
    final PropertyGroup propertyGroup = parametersPropertyGroup(List.of(httpOperation));
    final List<Property> properties = propertyGroup.properties();

    // expected
    assertThat(properties).hasSize(5);

    assertThat(properties)
        .anyMatch(
            element ->
                element.getValue().equals("={Content-Type: Content_Type}")
                    && element.getType().equals("Hidden"));

    assertThat(properties)
        .anyMatch(
            element ->
                element.getId().equals("POST_/mypath_header_Content-Type")
                    && element.getValue().equals("multipart/form-data")
                    && element.getType().equals("Hidden"));
  }
}
