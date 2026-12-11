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
package com.anyilanxin.connector.generator.dsl;

import static com.anyilanxin.connector.generator.java.annotation.BpmnType.*;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownChoice;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengInput;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengTaskHeader;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.AllMatch;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.Equals;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.json.ElementTemplateModule;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.skyscreamer.jsonassert.JSONAssert;

public class ElementTemplateSerializationTest {

  private final ObjectMapper objectMapper =
      JsonMapper.builder().addModule(new ElementTemplateModule()).build();

  @Test
  void serializationTest() throws Exception {
    // given
    final var elementTemplate =
        ElementTemplate.builderForOutbound()
            .id("io.camunda.connector.Template.v1")
            .type("io.camunda:template:1")
            .name("Template: Some Function")
            .appliesTo(Set.of(TASK))
            .elementType(SERVICE_TASK)
            .version(1)
            .documentationRef(
                "https://docs.camunda.io/docs/components/connectors/out-of-the-box-connectors/available-connectors-overview/")
            .description("Describe this connector")
            .keywords(new String[] {"foo", "bar"})
            .propertyGroups(
                PropertyGroup.builder()
                    .id("authentication")
                    .label("Authentication")
                    .properties(
                        StringProperty.builder()
                            .label("Username")
                            .description("The username for authentication.")
                            .constraints(PropertyConstraints.builder().notEmpty(true).build())
                            .feel(FeelMode.optional)
                            .binding(new KunpengInput("authentication.user")),
                        StringProperty.builder()
                            .label("Token")
                            .description("The token for authentication.")
                            .constraints(PropertyConstraints.builder().notEmpty(true).build())
                            .feel(FeelMode.staticFeel)
                            .binding(new KunpengInput("authentication.token")))
                    .build(),
                PropertyGroup.builder()
                    .id("compose")
                    .label("Compose")
                    .properties(
                        DropdownProperty.builder()
                            .choices(List.of(new DropdownChoice("message", "Compose a message")))
                            .label("Type")
                            .description("The type of message to compose")
                            .binding(new KunpengInput("compose.type")),
                        DropdownProperty.builder()
                            .choices(
                                List.of(
                                    new DropdownChoice("With topic", "withTopic"),
                                    new DropdownChoice("Without topic", "withoutTopic")))
                            .label("With topic?")
                            .binding(new KunpengInput("compose.withTopic")),
                        TextProperty.builder()
                            .label("Topic")
                            .description("The topic of the message")
                            .feel(FeelMode.optional)
                            .binding(new KunpengInput("compose.topic"))
                            .condition(
                                new AllMatch(
                                    new Equals("compose.type", "message"),
                                    new Equals("compose.withTopic", "withTopic"))),
                        TextProperty.builder()
                            .label("Message")
                            .feel(FeelMode.optional)
                            .binding(new KunpengInput("message"))
                            .condition(new PropertyCondition.Equals("compose.type", "message"))
                            .constraints(PropertyConstraints.builder().notEmpty(true).build()))
                    .build(),
                PropertyGroup.builder()
                    .id("output")
                    .label("Output Mapping")
                    .tooltip("Map the response to process variables")
                    .properties(
                        StringProperty.builder()
                            .label("Result Variable")
                            .description("Name of variable to store the response in")
                            .binding(new KunpengTaskHeader("resultVariable")),
                        TextProperty.builder()
                            .label("Result Expression")
                            .description("Expression to map the response into process variables")
                            .feel(FeelMode.required)
                            .binding(new KunpengTaskHeader("resultExpression")))
                    .build(),
                PropertyGroup.builder()
                    .id("errors")
                    .label("Error Handling")
                    .properties(
                        TextProperty.builder()
                            .label("Error Expression")
                            .description(
                                "Expression to handle errors. Details in the <a href=\"https://docs.camunda.io/docs/components/connectors/use-connectors/\" target=\"_blank\">documentation</a>.")
                            .group("errors")
                            .feel(FeelMode.required)
                            .binding(new KunpengTaskHeader("errorExpression")))
                    .build())
            .build();

    // when
    final var jsonString = objectMapper.writeValueAsString(elementTemplate);

    // then
    final var path = Path.of(ClassLoader.getSystemResource("test-element-template.json").toURI());
    final var referenceJsonString = Files.readString(path);
    JSONAssert.assertEquals(referenceJsonString, jsonString, true);
  }

  @Nested
  class Category {

    private ElementTemplateBuilder builder() {
      return ElementTemplate.builderForOutbound()
          .id("io.camunda.connector.Template.v1")
          .type("io.camunda:template:1")
          .name("Template: Some Function")
          .appliesTo(Set.of(TASK))
          .elementType(SERVICE_TASK)
          .version(1)
          .propertyGroups(
              PropertyGroup.builder()
                  .id("default")
                  .label("Properties")
                  .properties(StringProperty.builder().label("Foo").binding(new KunpengInput("foo")))
                  .build());
    }

    @Test
    void defaultCategorySerialization() throws Exception {
      final var json = objectMapper.writeValueAsString(builder().build());

      JSONAssert.assertEquals(
          "{\"category\":{\"id\":\"connectors\",\"name\":\"Connectors\"}}", json, false);
    }

    @Test
    void customCategorySerialization() throws Exception {
      final var json =
          objectMapper.writeValueAsString(
              builder()
                  .category(new ElementTemplateCategory("test-category", "Test Category"))
                  .build());

      JSONAssert.assertEquals(
          "{\"category\":{\"id\":\"test-category\",\"name\":\"Test Category\"}}", json, false);
    }

    @Test
    void blankCategoryIsRejected() {
      final var builder = builder().category(new ElementTemplateCategory("", ""));

      assertThatThrownBy(builder::build)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("category id and name must be non-blank");
    }

    @Test
    void nullCategoryIsRejected() {
      final var builder = builder().category(null);

      assertThatThrownBy(builder::build)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage("category id and name must be non-blank");
    }
  }
}
