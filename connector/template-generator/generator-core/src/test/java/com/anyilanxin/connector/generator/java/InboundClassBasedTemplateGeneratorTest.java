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
package com.anyilanxin.connector.generator.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.anyilanxin.connector.generator.BaseTest;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorElementType;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorMode;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.GenerationFeature;
import com.anyilanxin.connector.generator.dsl.DropdownProperty;
import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownChoice;
import com.anyilanxin.connector.generator.dsl.ElementTemplate;
import com.anyilanxin.connector.generator.dsl.HiddenProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.MessageProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengSubscriptionProperty;
import com.anyilanxin.connector.generator.dsl.PropertyCondition;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.Equals;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.IsActive;
import com.anyilanxin.connector.generator.dsl.StringProperty;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.example.inbound.MyConnectorExecutable;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

public class InboundClassBasedTemplateGeneratorTest extends BaseTest {

  private final ClassBasedTemplateGenerator generator = new ClassBasedTemplateGenerator();

  @Nested
  class Basic {

    @Test
    void connectorTypeProperty() {
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class);
      for (final var template : templates) {
        final var property =
            template.properties().stream()
                .filter(p -> p.getBinding().equals(OrchengProperty.TYPE))
                .findFirst()
                .orElseThrow();
        assertThat(property.getType()).isEqualTo("Hidden");
        assertThat(property.getValue()).isEqualTo("my-inbound-connector-type");
      }
    }

    @Test
    void resultVariableProperty() {
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Result variable", template);
        assertThat(property.getType()).isEqualTo("String");
        assertThat(property.getBinding().type()).isEqualTo("orcheng:property");
        assertThat(property.getFeel()).isNull();
      }
    }

    @Test
    void resultVariablePropertyWithValue() {
      final var templates =
          generator.generate(MyConnectorExecutable.MinimallyAnnotatedWithResultVariable.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Result variable", template);
        assertThat(property.getType()).isEqualTo("String");
        assertThat(property.getBinding().type()).isEqualTo("orcheng:property");
        assertThat(property.getFeel()).isNull();
        assertThat(property.getValue()).isEqualTo("myResultVariable");
      }
    }

    @Test
    void resultExpressionProperty() {
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Result expression", template);
        assertThat(property.getType()).isEqualTo("Text");
        assertThat(property.getBinding().type()).isEqualTo("orcheng:property");
        assertThat(property.getFeel()).isEqualTo(FeelMode.required);
      }
    }

    @Test
    void resultExpressionPropertyWithValue() {
      final var templates =
          generator.generate(MyConnectorExecutable.MinimallyAnnotatedWithResultExpression.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Result expression", template);
        assertThat(property.getType()).isEqualTo("Text");
        assertThat(property.getBinding().type()).isEqualTo("orcheng:property");
        assertThat(property.getFeel()).isEqualTo(FeelMode.required);
        assertThat(property.getValue()).isEqualTo("={ myResponse: request }");
      }
    }

    @Test
    void resultExpressionProperty_tooltipPopulated_whenOutputDataClassHasExample() {
      final var templates =
          generator.generate(MyConnectorExecutable.MinimallyAnnotatedWithOutputDataClass.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Result expression", template);
        assertThat(property.getTooltip()).contains("orderId").contains("123");
      }
    }

    @Test
    void activationConditionProperty() {
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class);
      for (final var template : templates) {
        final var property = getPropertyByLabel("Activation condition", template);
        assertThat(property.getType()).isEqualTo("String");
        assertThat(property.getBinding().type()).isEqualTo("orcheng:property");
        assertThat(((OrchengProperty) property.getBinding()).name()).isEqualTo("activationCondition");
        assertThat(property.getFeel()).isEqualTo(FeelMode.required);
      }
    }
  }

  @Nested
  class ElementTypes {

    @Test
    void allInboundElementTypesAreGeneratedByDefault() {
      // given
      final List<ConnectorElementType> expectedTypes =
          List.of(
              new ConnectorElementType(
                  Set.of(BpmnType.INTERMEDIATE_CATCH_EVENT, BpmnType.INTERMEDIATE_THROW_EVENT),
                  BpmnType.INTERMEDIATE_CATCH_EVENT,
                  null,
                  null),
              new ConnectorElementType(
                  Set.of(BpmnType.START_EVENT), BpmnType.START_EVENT, null, null),
              new ConnectorElementType(
                  Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null),
              new ConnectorElementType(
                  Set.of(BpmnType.BOUNDARY_EVENT), BpmnType.BOUNDARY_EVENT, null, null));

      // when
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class);

      // then
      assertThat(templates).hasSize(expectedTypes.size());
      for (final var template : templates) {
        final var expectedType =
            expectedTypes.stream()
                .filter(t -> t.elementType().equals(template.elementType().originalType()))
                .findFirst()
                .orElseThrow();
        assertThat(template.appliesTo())
            .containsExactlyInAnyOrderElementsOf(
                expectedType.appliesTo().stream().map(BpmnType::getName).toList());
      }
    }

    @Test
    void messageTypes_haveMessageIdProperty() {
      // given
      final var type =
          new ConnectorElementType(
              Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, Set.of(type), Map.of());

      // when
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config);

      // then
      assertThat(templates).hasSize(1);
      final var template = templates.getFirst();
      final var property = getPropertyById("messageNameUuid", template);
      assertThat(property).isNotNull();
      assertThat(property.getType()).isEqualTo("String");
      assertThat(property.getLabel()).isEqualTo("Message name");
      assertThat(property.getTooltip()).isNotNull();
      assertThat(property.getBinding().type()).isEqualTo("bpmn:Message#property");
      assertThat(((MessageProperty) property.getBinding()).name()).isEqualTo("name");
      assertThat(property.getGeneratedValue()).isNotNull();
    }

    @Test
    void nonMessageTypes_dontHaveMessageIdProperty() {
      // given
      final var type =
          new ConnectorElementType(Set.of(BpmnType.START_EVENT), BpmnType.START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, Set.of(type), Map.of());

      // when
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config);

      // then
      assertThat(templates).hasSize(1);
      final var template = templates.getFirst();
      assertThrows(Exception.class, () -> getPropertyById("messageNameUuid", template));
    }

    @Test
    void intermediateMessageEvents_haveCorrelationProperties() {
      // given
      final var type1 =
          new ConnectorElementType(
              Set.of(BpmnType.INTERMEDIATE_CATCH_EVENT),
              BpmnType.INTERMEDIATE_CATCH_EVENT,
              null,
              null);
      final var type2 =
          new ConnectorElementType(
              Set.of(BpmnType.BOUNDARY_EVENT), BpmnType.BOUNDARY_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, Set.of(type1, type2), Map.of());

      // when
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config);

      // then
      assertThat(templates).hasSize(2);
      for (final var template : templates) {
        final var correlationKeyProperty = getPropertyById("correlationKeyProcess", template);
        assertThat(correlationKeyProperty).isNotNull();
        assertThat(correlationKeyProperty.getType()).isEqualTo("String");
        assertThat(correlationKeyProperty.getBinding().type())
            .isEqualTo("bpmn:Message#orcheng:subscription#property");
        assertThat(((OrchengSubscriptionProperty) correlationKeyProperty.getBinding()).name())
            .isEqualTo("correlationKey");

        final var correlationKeyExpressionProperty = getPropertyById("correlationKeyPayload", template);
        assertThat(correlationKeyExpressionProperty).isNotNull();
        assertThat(correlationKeyExpressionProperty.getType()).isEqualTo("String");
        assertThat(correlationKeyExpressionProperty.getBinding().type())
            .isEqualTo("orcheng:property");
        assertThat(((OrchengProperty) correlationKeyExpressionProperty.getBinding()).name())
            .isEqualTo("correlationKeyExpression");
        assertThat(correlationKeyExpressionProperty.getCondition()).isNull();
      }
    }

    @Test
    void messageStartEvent_hasCorrelationProperties() {
      // given
      final var type =
          new ConnectorElementType(
              Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, Set.of(type), Map.of());

      // when
      final var templates = generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config);

      // then
      assertThat(templates).hasSize(1);
      final var template = templates.getFirst();
      final var correlationRequiredProperty = getPropertyById("correlationRequired", template);
      assertThat(correlationRequiredProperty).isNotNull();
      assertThat(correlationRequiredProperty.getType()).isEqualTo("Dropdown");
      assertThat(((DropdownProperty) correlationRequiredProperty).getChoices())
          .containsExactlyInAnyOrder(
              new DropdownChoice("Correlation not required", "notRequired"),
              new DropdownChoice("Correlation required", "required"));

      final var correlationKeyProcessProperty = getPropertyById("correlationKeyProcess", template);
      assertThat(correlationKeyProcessProperty).isNotNull();
      assertThat(correlationKeyProcessProperty.getType()).isEqualTo("String");
      assertThat(correlationKeyProcessProperty.getBinding().type())
          .isEqualTo("bpmn:Message#orcheng:subscription#property");
      assertThat(((OrchengSubscriptionProperty) correlationKeyProcessProperty.getBinding()).name())
          .isEqualTo("correlationKey");
      assertThat(correlationKeyProcessProperty.getCondition())
          .isEqualTo(new Equals("correlationRequired", "required"));

      final var correlationKeyPayloadProperty = getPropertyById("correlationKeyPayload", template);
      assertThat(correlationKeyPayloadProperty).isNotNull();
      assertThat(correlationKeyPayloadProperty.getType()).isEqualTo("String");
      assertThat(correlationKeyPayloadProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) correlationKeyPayloadProperty.getBinding()).name())
          .isEqualTo("correlationKeyExpression");
      assertThat(correlationKeyPayloadProperty.getCondition()).isNotNull();
      assertThat(correlationKeyPayloadProperty.getCondition())
          .isEqualTo(new Equals("correlationRequired", "required"));

      final var messageIdExpressionProperty = getPropertyById("messageIdExpression", template);
      assertThat(messageIdExpressionProperty).isNotNull();
      assertThat(messageIdExpressionProperty.getType()).isEqualTo("String");
      assertThat(messageIdExpressionProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) messageIdExpressionProperty.getBinding()).name())
          .isEqualTo("messageIdExpression");
    }
  }

  @Test
  void stringProperty_hasCorrectDefaults() {
    // given
    final var type =
        new ConnectorElementType(
            Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
    final var config =
        new GeneratorConfiguration(ConnectorMode.NORMAL, null, null, null, Set.of(type), Map.of());

    // when
    final var template =
        generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config).getFirst();

    final var property = getPropertyByLabel("Prop 1", template);

    assertThat(property).isInstanceOf(StringProperty.class);
    assertThat(property.getType()).isEqualTo("String");
    assertThat(property.isOptional()).isFalse();
    assertThat(property.getFeel()).isEqualTo(null);
    assertThat(property.getBinding()).isEqualTo(new OrchengProperty("prop1"));
    assertThat(property.getConstraints()).isNull();
  }

  @Nested
  class Deduplication {

    @Test
    void deduplicationFeatureFlagNotSet_shouldNotAddDeduplicationProperties() {
      // given
      final var type =
          new ConnectorElementType(
              Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL, null, null, null, Set.of(type), Map.of());

      // when
      final var template =
          generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config).getFirst();

      // then
      assertThrows(Exception.class, () -> assertDeduplicationProperties(template));
    }

    @Test
    void deduplicationFeatureFlagTrue_shouldAddDeduplicationProperties() {
      // given
      final var type =
          new ConnectorElementType(
              Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL,
              null,
              null,
              null,
              Set.of(type),
              Map.of(GenerationFeature.INBOUND_DEDUPLICATION, true));

      // when
      final var template =
          generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config).getFirst();

      // then
      assertDeduplicationProperties(template);
    }

    @Test
    void deduplicationFeatureFlagFalse_shouldNotAddDeduplicationProperties() {
      // given
      final var type =
          new ConnectorElementType(
              Set.of(BpmnType.START_EVENT), BpmnType.MESSAGE_START_EVENT, null, null);
      final var config =
          new GeneratorConfiguration(
              ConnectorMode.NORMAL,
              null,
              null,
              null,
              Set.of(type),
              Map.of(GenerationFeature.INBOUND_DEDUPLICATION, false));

      // when
      final var template =
          generator.generate(MyConnectorExecutable.MinimallyAnnotated.class, config).getFirst();

      // then
      assertThrows(Exception.class, () -> assertDeduplicationProperties(template));
    }

    private void assertDeduplicationProperties(final ElementTemplate template) {
      final var manualModeFlagProperty = getPropertyById("deduplicationModeManualFlag", template);
      assertThat(manualModeFlagProperty).isNotNull();
      assertThat(manualModeFlagProperty.getType()).isEqualTo("Boolean");
      assertThat(manualModeFlagProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) manualModeFlagProperty.getBinding()).name())
          .isEqualTo("deduplicationModeManualFlag");
      assertThat(manualModeFlagProperty.getValue()).isEqualTo(Boolean.FALSE);

      final var manualModeProperty = getPropertyById("deduplicationModeManual", template);
      assertThat(manualModeProperty).isNotNull();
      assertThat(manualModeProperty.getType()).isEqualTo("Hidden");
      assertThat(manualModeProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) manualModeProperty.getBinding()).name())
          .isEqualTo("deduplicationMode");
      assertThat(manualModeProperty.getValue()).isEqualTo("MANUAL");
      assertThat(manualModeProperty.getCondition())
          .isEqualTo(new IsActive("deduplicationId", true));

      final var autoModeProperty = getPropertyById("deduplicationModeAuto", template);
      assertThat(autoModeProperty).isNotNull();
      assertThat(autoModeProperty.getType()).isEqualTo("Hidden");
      assertThat(autoModeProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) autoModeProperty.getBinding()).name())
          .isEqualTo("deduplicationMode");
      assertThat(autoModeProperty.getValue()).isEqualTo("AUTO");
      assertThat(autoModeProperty.getCondition()).isEqualTo(new IsActive("deduplicationId", false));

      final var deduplicationKeyProperty = getPropertyById("deduplicationId", template);
      assertThat(deduplicationKeyProperty).isNotNull();
      assertThat(deduplicationKeyProperty.getType()).isEqualTo("String");
      assertThat(deduplicationKeyProperty.getBinding().type()).isEqualTo("orcheng:property");
      assertThat(((OrchengProperty) deduplicationKeyProperty.getBinding()).name())
          .isEqualTo("deduplicationId");
      assertThat(deduplicationKeyProperty.getCondition())
          .isEqualTo(new Equals("deduplicationModeManualFlag", true));
    }
  }

  @Test
  void supportsExtensionProperties() {
    final var template =
        generator
            .generate(MyConnectorExecutable.MinimallyAnnotatedWithExtensionProperties.class)
            .getFirst();

    assertThat(template.properties())
        .filteredOn(
            p ->
                p.getBinding().type().equals("orcheng:property")
                    && ((OrchengProperty) p.getBinding()).name().startsWith("myExtensionProperty"))
        .hasSize(2)
        .satisfiesExactlyInAnyOrder(
            p -> {
              assertThat(p).isInstanceOf(HiddenProperty.class);
              assertThat(p.getBinding()).isEqualTo(new OrchengProperty("myExtensionProperty1"));
              assertThat(p.getValue()).isEqualTo("value1");
              assertThat(p.getCondition()).isNull();
            },
            p -> {
              assertThat(p).isInstanceOf(HiddenProperty.class);
              assertThat(p.getBinding()).isEqualTo(new OrchengProperty("myExtensionProperty2"));
              assertThat(p.getValue()).isEqualTo("value2");
              assertThat(p.getCondition())
                  .isEqualTo(new PropertyCondition.Equals("prop1", "value1"));
            });
  }
}
