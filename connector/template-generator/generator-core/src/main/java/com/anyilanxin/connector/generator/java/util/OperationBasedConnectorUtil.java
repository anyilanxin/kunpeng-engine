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
package com.anyilanxin.connector.generator.java.util;

import static com.anyilanxin.connector.generator.java.processor.TemplatePropertyAnnotationProcessor.buildCondition;
import static com.anyilanxin.connector.generator.java.processor.TemplatePropertyAnnotationProcessor.getValue;
import static com.anyilanxin.connector.util.reflection.ReflectionUtil.*;

import com.anyilanxin.connector.api.annotation.Header;
import com.anyilanxin.connector.api.annotation.Operation;
import com.anyilanxin.connector.api.annotation.Variable;
import com.anyilanxin.connector.generator.dsl.*;
import com.anyilanxin.connector.generator.dsl.PropertyBinding;
import com.anyilanxin.connector.generator.dsl.PropertyCondition;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.annotation.TemplateLinkedResource;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import com.anyilanxin.connector.util.reflection.ReflectionUtil.MethodWithAnnotation;
import java.lang.reflect.Parameter;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

public class OperationBasedConnectorUtil {

  public static String OPERATION_PROPERTY_ID = "operation";
  public static String OPERATION_GROUP_ID = "operation";
  public static String OPERATION_TASK_HEADER_KEY = OPERATION_PROPERTY_ID;
  public static String OPERATION_PROPERTY_SEPARATOR = ":";
  public static String VARIABLE_PATH_SEPARATOR = ".";

  public static PropertyBuilder createOperationsProperty(
      final List<MethodWithAnnotation<Operation>> methods) {
    if (methods.isEmpty()) {
      throw new IllegalArgumentException("No operations found for the connector.");
    }
    final PropertyBuilder operationsProperty;
    if (methods.size() == 1) {
      operationsProperty = HiddenProperty.builder();
    } else {
      methods.sort(Comparator.comparing(o -> getOperationName(o.annotation())));
      operationsProperty =
          new DropdownProperty.DropdownPropertyBuilder()
              .choices(
                  methods.stream()
                      .map(
                          m -> {
                            final Operation operation = m.annotation();
                            final String operationName = getOperationName(operation);
                            final String operationId = getOperationId(operation);
                            return new DropdownProperty.DropdownChoice(operationName, operationId);
                          })
                      .toList());
    }

    return operationsProperty
        .id(OPERATION_PROPERTY_ID)
        .binding(new PropertyBinding.KunpengTaskHeader(OPERATION_TASK_HEADER_KEY))
        .label("Operation")
        .description("The operation to execute")
        .feel(FeelMode.disabled)
        .value(getOperationId(methods.getFirst().annotation()))
        .group("operation");
  }

  public static List<PropertyBuilder> getOperationProperties(
      final List<MethodWithAnnotation<Operation>> methods,
      final TemplateGenerationContext context) {
    return methods.stream().flatMap(m -> getOperationProperties(m, context).stream()).toList();
  }

  private static List<PropertyBuilder> getOperationProperties(
      final MethodWithAnnotation<Operation> method, final TemplateGenerationContext context) {
    final Operation operation = method.annotation();
    final List<Parameter> parameters =
        method.parameters().stream()
            .filter(
                p ->
                    !p.isSynthetic()
                        && (p.isAnnotationPresent(Variable.class)
                            || p.isAnnotationPresent(Header.class)))
            .toList();

    return parameters.stream()
        .map(
            parameter -> {
              final boolean shouldMapParameterBindings =
                  TemplatePropertiesUtil.shouldMapBindingsForParameter(parameter);
              final Variable variable = parameter.getAnnotation(Variable.class);
              if (variable != null) {
                final List<PropertyBuilder> properties =
                    TemplatePropertiesUtil.extractTemplatePropertiesFromParameter(
                        parameter, context);
                return Stream.concat(
                        properties.stream()
                            .map(
                                property ->
                                    mapProperty(
                                        property, operation, variable, shouldMapParameterBindings)),
                        buildLinkedResourceProperties(parameter.getType(), operation).stream())
                    .toList();
              } else {
                return List.of(buildHeaderProperty(operation, parameter));
              }
            })
        .flatMap(List::stream)
        .toList();
  }

  private static List<PropertyBuilder> buildLinkedResourceProperties(
      final Class<?> type, final Operation operation) {
    final TemplateLinkedResource[] annotations =
        type.getAnnotationsByType(TemplateLinkedResource.class);
    if (annotations.length == 0) {
      return List.of();
    }

    final String operationId = getOperationId(operation);
    final String idPrefix = operationId + OPERATION_PROPERTY_SEPARATOR;
    final PropertyCondition.Equals baseCondition =
        new PropertyCondition.Equals(OPERATION_PROPERTY_ID, operationId);
    return LinkedResourcePropertiesUtil.buildLinkedResourcePropertiesCore(
        annotations, idPrefix, baseCondition, OPERATION_GROUP_ID);
  }

  private static PropertyBuilder buildHeaderProperty(
      final Operation operation, final Parameter parameter) {
    final Header header = parameter.getAnnotation(Header.class);
    final String headerName = getHeaderName(header);
    if (headerName.isBlank()) {
      throw new IllegalArgumentException(
          "Header parameter '"
              + parameter.getName()
              + "' of operation '"
              + getOperationName(operation)
              + "' is missing a name. Please provide a name using the @Header annotation.");
    }
    final TemplateProperty templateProperty = parameter.getAnnotation(TemplateProperty.class);
    final String id = concatenateOperationIdAndPropertyId(getOperationId(operation), headerName);
    final var builder =
        StringProperty.builder().binding(new PropertyBinding.KunpengTaskHeader(headerName)).id(id);
    if (templateProperty != null) {
      builder
          .id(
              !templateProperty.id().isBlank()
                  ? concatenateOperationIdAndPropertyId(
                      getOperationId(operation), templateProperty.id())
                  : id)
          .group(
              !templateProperty.group().isBlank() ? templateProperty.group() : OPERATION_GROUP_ID)
          .label(templateProperty.label())
          .tooltip(templateProperty.tooltip())
          .placeholder(templateProperty.placeholder())
          .description(templateProperty.description())
          .feel(templateProperty.feel());

      if (!templateProperty.defaultValue().isBlank()) {
        builder.value(getValue(templateProperty, parameter.getType(), true));
      }
      if (templateProperty.condition() != null) {
        builder.condition(mapCondition(buildCondition(templateProperty.condition()), operation));
      }
    }
    return builder;
  }

  public static String concatenateOperationIdAndPropertyId(
      final String operationId, final String propertyId) {
    return operationId + OPERATION_PROPERTY_SEPARATOR + propertyId;
  }

  private static PropertyBuilder mapProperty(
      final PropertyBuilder property,
      final Operation operation,
      final Variable variable,
      final boolean shouldMapParameterBindings) {
    setTemplatePropertyValues(property, operation);
    if (shouldMapParameterBindings) {
      property.binding(mapBinding(property.getBinding(), variable));
    }
    return property;
  }

  private static void setTemplatePropertyValues(
      final PropertyBuilder property, final Operation operation) {
    final var id = concatenateOperationIdAndPropertyId(getOperationId(operation), property.getId());
    final var group =
        property.getGroup() == null || property.getGroup().isBlank()
            ? OPERATION_GROUP_ID
            : property.getGroup();
    property.id(id).condition(mapCondition(property.getCondition(), operation)).group(group);
  }

  private static PropertyCondition mapCondition(
      final PropertyCondition condition, final Operation operation) {
    final var operationId = getOperationId(operation);
    final var operationCondition = new PropertyCondition.Equals(OPERATION_PROPERTY_ID, operationId);
    return switch (condition) {
      case null -> new PropertyCondition.AllMatch(List.of(operationCondition));
      case final PropertyCondition.Equals eq ->
          new PropertyCondition.AllMatch(
              List.of(operationCondition, mapPropertyCondition(eq, operationId)));
      case final PropertyCondition.IsActive isActive ->
          new PropertyCondition.AllMatch(
              List.of(operationCondition, mapPropertyCondition(isActive, operationId)));
      case final PropertyCondition.AllMatch allMatch -> {
        final PropertyCondition.AllMatch allMatchPatched =
            mapPropertyCondition(allMatch, operationId);
        allMatchPatched.allMatch().add(operationCondition);
        yield allMatchPatched;
      }
      case final PropertyCondition.OneOf oneOf ->
          new PropertyCondition.AllMatch(
              List.of(operationCondition, mapPropertyCondition(oneOf, operationId)));
    };
  }

  private static <T extends PropertyCondition> T mapPropertyCondition(
      final T condition, final String operationId) {
    return (T)
        switch (condition) {
          case final PropertyCondition.Equals eq ->
              new PropertyCondition.Equals(
                  concatenateOperationIdAndPropertyId(operationId, eq.property()), eq.equals());
          case final PropertyCondition.IsActive isActive ->
              new PropertyCondition.IsActive(
                  concatenateOperationIdAndPropertyId(operationId, isActive.property()),
                  isActive.isActive());
          case final PropertyCondition.OneOf oneOf ->
              new PropertyCondition.OneOf(
                  concatenateOperationIdAndPropertyId(operationId, oneOf.property()),
                  oneOf.oneOf());
          case final PropertyCondition.AllMatch allMatch -> {
            final List<PropertyCondition> mappedConditions =
                allMatch.allMatch().stream()
                    .map(nested -> mapPropertyCondition(nested, operationId))
                    .toList();
            yield new PropertyCondition.AllMatch(mappedConditions);
          }
        };
  }

  private static String concatenateVariablePathWithName(
      final String variablePath, final String name) {
    return variablePath + VARIABLE_PATH_SEPARATOR + name;
  }

  private static PropertyBinding mapBinding(
      final PropertyBinding propertyBinding, final Variable variable) {
    final String variableName = getVariableName(variable);
    if (!variableName.isBlank()) {
      if (propertyBinding instanceof PropertyBinding.KunpengInput(final String name)) {
        return new PropertyBinding.KunpengInput(
            concatenateVariablePathWithName(variableName, name));
      } else if (propertyBinding instanceof PropertyBinding.KunpengTaskHeader(final String key)) {
        return new PropertyBinding.KunpengTaskHeader(
            concatenateVariablePathWithName(variableName, key));
      } else {
        return propertyBinding;
      }
    } else {
      return propertyBinding;
    }
  }
}
