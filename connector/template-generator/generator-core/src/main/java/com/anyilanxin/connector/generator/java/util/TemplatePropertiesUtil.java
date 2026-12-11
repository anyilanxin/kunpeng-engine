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

import static com.anyilanxin.connector.util.reflection.ReflectionUtil.getAllFields;

import com.anyilanxin.connector.api.annotation.Header;
import com.anyilanxin.connector.api.annotation.Variable;
import com.anyilanxin.connector.generator.dsl.*;
import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownChoice;
import com.anyilanxin.connector.generator.dsl.PropertyBinding;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengInput;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengProperty;
import com.anyilanxin.connector.generator.dsl.PropertyCondition;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.AllMatch;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.Equals;
import com.anyilanxin.connector.generator.dsl.PropertyCondition.OneOf;
import com.anyilanxin.connector.generator.dsl.PropertyGroup.PropertyGroupBuilder;
import com.anyilanxin.connector.generator.java.annotation.*;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty.PropertyType;
import com.anyilanxin.connector.generator.java.processor.AnnotationProcessor;
import com.anyilanxin.connector.generator.java.processor.JakartaValidationAnnotationProcessor;
import com.anyilanxin.connector.generator.java.processor.TemplatePropertyAnnotationProcessor;
import com.anyilanxin.connector.generator.java.util.TemplateGenerationContext.Outbound;
import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Field;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ClassUtils;
import org.apache.commons.lang3.StringUtils;
import tools.jackson.databind.JsonNode;

/** Utility class for transforming data classes into {@link PropertyBuilder} instances. */
public class TemplatePropertiesUtil {

  private static final List<AnnotationProcessor> fieldProcessors =
      List.of(
          new JakartaValidationAnnotationProcessor(), new TemplatePropertyAnnotationProcessor());

  public static List<PropertyBuilder> extractTemplatePropertiesFromParameter(
      final Parameter parameter, final TemplateGenerationContext context) {

    final var type = parameter.getType();
    final var annotation = parameter.getAnnotation(TemplateProperty.class);
    if (!isContainerType(parameter.getType(), annotation)) {
      // If the type is a primitive, String, Enum or Number, return a single property
      final var property = buildProperty(parameter, parameter.getName(), type, context);
      if (property != null) {
        return List.of(property);
      } else {
        return Collections.emptyList();
      }
    }

    //
    return extractTemplatePropertiesFromType(type, context);
  }

  public static boolean shouldMapBindingsForParameter(final Parameter parameter) {
    return isContainerType(parameter.getType(), parameter.getAnnotation(TemplateProperty.class));
  }

  /**
   * Analyze the type and return a list of {@link PropertyBuilder} instances.
   *
   * <p>Capabilities:
   *
   * <ul>
   *   <li>primitive types and Strings are mapped to template properties according to their type
   *   <li>nested types are handled recursively
   *   <li>{@link TemplateProperty} annotations are taken into account
   *   <li>Sealed hierarchies are supported by adding an extra Dropdown discriminator property.
   *       {@link TemplateSubType} annotations are used to configure the sealed hierarchies.
   * </ul>
   *
   * <p>Note: {@link PropertyBuilder#binding(PropertyBinding)} is not set by this method. The caller
   * is responsible for setting the binding according to the connector type (inbound or outbound).
   *
   * @param type the type to analyze
   * @return a list of {@link PropertyBuilder} instances
   */
  public static List<PropertyBuilder> extractTemplatePropertiesFromType(
      final Class<?> type, final TemplateGenerationContext context) {

    if (type == Void.class) {
      // If the type is Void, return an empty list
      return Collections.emptyList();
    }

    if (type.isSealed()) {
      return handleSealedType(type, context);
    }

    final var fields = getAllFields(type);
    final var properties = new ArrayList<PropertyBuilder>();

    for (final Field field : fields) {
      if (isContainerType(field.getType(), field.getAnnotation(TemplateProperty.class))) {
        final var nestedPropertiesAnnotation = field.getAnnotation(NestedProperties.class);
        final boolean hasPathPrefix =
            nestedPropertiesAnnotation == null || nestedPropertiesAnnotation.addNestedPath();
        final boolean hasConditionOverride =
            nestedPropertiesAnnotation != null
                && StringUtils.isNotBlank(nestedPropertiesAnnotation.condition().property());
        final boolean hasGroupOverride =
            nestedPropertiesAnnotation != null
                && StringUtils.isNotBlank(nestedPropertiesAnnotation.group());

        try {
          // analyze recursively
          final var nestedProperties =
              extractTemplatePropertiesFromType(field.getType(), context).stream()
                  .peek(
                      builder -> {
                        if (hasPathPrefix) {
                          addPathPrefixToBuilder(builder, field.getName(), context);
                        }
                        if (hasConditionOverride) {
                          builder.condition(
                              TemplatePropertyAnnotationProcessor.transformToCondition(
                                  nestedPropertiesAnnotation.condition()));
                        }
                        if (hasGroupOverride) {
                          builder.group(nestedPropertiesAnnotation.group());
                        }
                      })
                  .toList();
          properties.addAll(nestedProperties);
        } catch (final StackOverflowError e) {
          throw new RuntimeException(
              "Failed to analyze container field "
                  + field.getName()
                  + " of class "
                  + field.getDeclaringClass()
                  + " due to a stack overflow error. This is likely caused by a "
                  + "circular reference in the data class.\nCheck if the type is meant to be handled as "
                  + "a container type and consider applying a type override using @TemplateProperty or breaking the circular reference.");
        }
      } else {
        properties.add(buildProperty(field, field.getName(), field.getType(), context));
      }
    }

    return properties.stream().filter(Objects::nonNull).toList();
  }

  /**
   * Create property groups from a list of properties based on {@link TemplateProperty#group()}.
   *
   * <p>Properties without a group are ignored.
   *
   * @param properties the properties to group
   * @return a list of {@link PropertyGroup} instances
   */
  public static List<PropertyGroupBuilder> groupProperties(final List<PropertyBuilder> properties) {
    return properties.stream()
        .map(PropertyBuilder::build)
        .filter(property -> property.getGroup() != null)
        .collect(Collectors.groupingBy(Property::getGroup))
        .entrySet()
        .stream()
        .map(
            entry ->
                PropertyGroup.builder()
                    .id(entry.getKey())
                    .label(transformIdIntoLabel(entry.getKey()))
                    .properties(entry.getValue()))
        .toList();
  }

  private static PropertyBuilder buildProperty(
      final AnnotatedElement declaredProperty,
      final String declaredName,
      final Class<?> type,
      final TemplateGenerationContext context) {

    final var templatePropertyAnnotation = declaredProperty.getAnnotation(TemplateProperty.class);
    final var variableAnnotation = declaredProperty.getAnnotation(Variable.class);
    final var headerAnnotation = declaredProperty.getAnnotation(Header.class);

    String name, label, tooltip = null, exampleValue = null, placeholder = null;
    String bindingName = declaredName;
    if (templatePropertyAnnotation != null) {
      if (templatePropertyAnnotation.ignore()) {
        return null;
      }
      if (!templatePropertyAnnotation.id().isBlank()) {
        name = templatePropertyAnnotation.id();
      } else {
        name = declaredName;
      }
      if (!templatePropertyAnnotation.label().isBlank()) {
        label = templatePropertyAnnotation.label();
      } else {
        label = transformIdIntoLabel(name);
      }
      if (!templatePropertyAnnotation.binding().name().isBlank()) {
        bindingName = templatePropertyAnnotation.binding().name();
      }
      if (!templatePropertyAnnotation.tooltip().isBlank()) {
        tooltip = templatePropertyAnnotation.tooltip();
      }
      if (!templatePropertyAnnotation.exampleValue().isBlank()) {
        exampleValue = templatePropertyAnnotation.exampleValue();
      }
      if (!templatePropertyAnnotation.placeholder().isBlank()) {
        placeholder = templatePropertyAnnotation.placeholder();
      }
    } else {
      name = declaredName;
      label = transformIdIntoLabel(name);
    }

    if (variableAnnotation != null) {
      if (!variableAnnotation.name().isBlank()) {
        name = variableAnnotation.name();
      } else if (!variableAnnotation.value().isBlank()) {
        name = variableAnnotation.value();
      }
      label = transformIdIntoLabel(name);
      bindingName = name;
    } else if (headerAnnotation != null) {
      if (!headerAnnotation.name().isBlank()) {
        bindingName = headerAnnotation.name();
      } else if (!headerAnnotation.value().isBlank()) {
        bindingName = headerAnnotation.value();
      }
      label = transformIdIntoLabel(name);
    }

    final PropertyBuilder propertyBuilder =
        createPropertyBuilder(type, templatePropertyAnnotation, context)
            .id(name)
            .label(label)
            .tooltip(tooltip)
            .placeholder(placeholder)
            .exampleValue(exampleValue)
            .binding(createBinding(bindingName, context));

    for (final AnnotationProcessor processor : fieldProcessors) {
      processor.process(declaredProperty, type, propertyBuilder, context);
    }
    return propertyBuilder;
  }

  private static void addPathPrefixToBuilder(
      final PropertyBuilder builder, final String path, final TemplateGenerationContext context) {
    final var originalId = builder.getId();
    builder.id(path + "." + originalId);
    final var binding = builder.getBinding();

    if (binding instanceof OrchengInput) {
      builder.binding(createBinding(path + "." + ((OrchengInput) binding).name(), context));
    } else if (binding instanceof OrchengProperty) {
      builder.binding(createBinding(path + "." + ((OrchengProperty) binding).name(), context));
    }

    if (builder instanceof final DiscriminatorPropertyBuilder discriminatorPropertyBuilder) {
      discriminatorPropertyBuilder
          .getDependantProperties()
          .forEach(
              dependant ->
                  dependant.condition(
                      addConditionPrefix(dependant.getCondition(), path, originalId)));
    }
  }

  private static PropertyCondition addConditionPrefix(
      final PropertyCondition condition, final String path, final String discriminatorPropertyId) {
    switch (condition) {
      case final AllMatch allMatchCondition -> {
        return new AllMatch(
            allMatchCondition.allMatch().stream()
                .map(
                    subCondition -> addConditionPrefix(subCondition, path, discriminatorPropertyId))
                .toList());
      }
      case final Equals equalsCondition -> {
        if (!equalsCondition.property().equals(discriminatorPropertyId)) {
          return equalsCondition;
        }
        return new Equals(path + "." + equalsCondition.property(), equalsCondition.equals());
      }
      case final OneOf oneOfCondition -> {
        if (!oneOfCondition.property().equals(discriminatorPropertyId)) {
          return oneOfCondition;
        }
        return new OneOf(path + "." + oneOfCondition.property(), oneOfCondition.oneOf());
      }
      default -> throw new IllegalStateException("Unknown condition type: " + condition.getClass());
    }
  }

  private static List<DropdownModel> createDropdownModelList(final Class<?> enumType) {
    return Arrays.stream(enumType.getEnumConstants())
        .map(
            enumConstant -> {
              try {
                final Field enumValue = enumType.getField(((Enum<?>) enumConstant).name());
                if (enumValue.isAnnotationPresent(DropdownItem.class)) {
                  final DropdownItem enumLabel = enumValue.getAnnotation(DropdownItem.class);
                  return new DropdownModel(
                      enumLabel.label(), enumValue.getName(), enumLabel.order());
                } else {
                  return new DropdownModel(
                      transformIdIntoLabel(((Enum<?>) enumConstant).name()),
                      ((Enum<?>) enumConstant).name(),
                      0);
                }
              } catch (final NoSuchFieldException e) {
                throw new RuntimeException(e);
              }
            })
        .toList();
  }

  public static boolean isNumberClass(final Class<?> clazz) {
    if (clazz == null) {
      return false;
    }
    if (clazz.isPrimitive()) {
      return clazz == int.class
          || clazz == long.class
          || clazz == double.class
          || clazz == float.class
          || clazz == short.class;
    }
    return Number.class.isAssignableFrom(clazz);
  }

  private static PropertyBuilder createPropertyBuilder(
      final Class<?> parameterType,
      final TemplateProperty annotation,
      final TemplateGenerationContext context) {
    PropertyType type;
    List<DropdownModel> dropdownChoices = new ArrayList<>();

    if (parameterType == Boolean.class || parameterType == boolean.class) {
      type = PropertyType.Boolean;
    } else if (parameterType.isEnum()) {
      type = PropertyType.Dropdown;
      dropdownChoices = createDropdownModelList(parameterType);
    } else if (isNumberClass(parameterType) && isOutbound(context)) { // TODO: To be removed
      type = PropertyType.Number;
    } else {
      type = PropertyType.String;
    }

    if (annotation != null) {
      if (annotation.type() != PropertyType.Unknown) {
        type = annotation.type();
      }
      if (annotation.choices().length > 0) {
        dropdownChoices =
            Arrays.stream(annotation.choices())
                .map(
                    dropdownPropertyChoice ->
                        new DropdownModel(
                            dropdownPropertyChoice.label(), dropdownPropertyChoice.value(), 0))
                .toList();
      }
    }

    final List<DropdownChoice> dropdownChoiceList =
        dropdownChoices.stream()
            .sorted(Comparator.comparingInt(DropdownModel::order))
            .map(dropdownModel -> new DropdownChoice(dropdownModel.label(), dropdownModel.value()))
            .toList();

    final var builder =
        switch (type) {
          case Boolean -> BooleanProperty.builder();
          case Number -> NumberProperty.builder();
          case Dropdown ->
              DropdownProperty.builder().choices(dropdownChoiceList).feel(FeelMode.disabled);
          case Hidden -> HiddenProperty.builder();
          case String -> StringProperty.builder();
          case Text -> TextProperty.builder();
          case Configuration -> createConfigurationPropertyBuilder(parameterType);
          case Unknown -> throw new IllegalStateException("Unknown property type");
        };
    if (Object.class.equals(parameterType)
        || JsonNode.class.equals(parameterType)
        || Collection.class.isAssignableFrom(parameterType)
        || Map.class.isAssignableFrom(parameterType)) {
      builder.feel(FeelMode.required);
    }
    return builder;
  }

  private static PropertyBuilder createConfigurationPropertyBuilder(final Class<?> parameterType) {
    final var templateAnnotation =
        parameterType.getAnnotation(com.anyilanxin.connector.api.annotation.Configuration.class);
    if (templateAnnotation == null) {
      throw new IllegalStateException(
          "A property of type Configuration must reference a type annotated with"
              + " @Configuration, but "
              + parameterType.getName()
              + " is not annotated with @Configuration");
    }
    return ConfigurationProperty.builder()
        .configurationTemplate(templateAnnotation.id())
        .feel(FeelMode.disabled);
  }

  /**
   * Extracts properties from a {@code @Configuration}-annotated class in configuration-template
   * extraction mode: each property's binding is replaced with a {@link
   * PropertyBinding.ConfigurationTemplateProperty} (name = property id), {@code feel} is disabled,
   * and any {@code secret} hint from {@link
   * com.anyilanxin.connector.generator.java.annotation.TemplateProperty#secret()} is preserved.
   */
  public static List<PropertyBuilder> extractConfigurationTemplatePropertiesFromType(
      final Class<?> type, final TemplateGenerationContext context) {
    final var builders = extractTemplatePropertiesFromType(type, context);
    for (final var builder : builders) {
      // Override binding: configuration-template properties use {"type":"property","name":<id>}
      builder.binding(new PropertyBinding.ConfigurationTemplateProperty(builder.getId()));
      // No feel on configuration-template properties (values are atomic literals / secret refs)
      builder.feel(FeelMode.disabled);
      // The configuration-template schema forbids `optional`; optionality is expressed via
      // conditions, not this flag. Clear it so it is omitted from the embedded template.
      builder.optional(null);
    }
    return builders;
  }

  public static boolean isOutbound(final TemplateGenerationContext context) {
    return switch (context) {
      case final TemplateGenerationContext.Inbound unused -> false;
      case final Outbound unused -> true;
    };
  }

  private static List<PropertyBuilder> handleSealedType(
      final Class<?> type, final TemplateGenerationContext context) {
    final var subTypes =
        Arrays.stream(type.getPermittedSubclasses())
            .filter(
                subType -> {
                  final var annotation = subType.getAnnotation(TemplateSubType.class);
                  return annotation == null || !annotation.ignore();
                })
            .toList();
    final var properties = new ArrayList<PropertyBuilder>();

    final var discriminatorIdAndLabel =
        extractIdAndLabelFromAnnotationOrDeriveFromType(
            type,
            TemplateDiscriminatorProperty.class,
            prop -> {
              if (StringUtils.isBlank(prop.id())) {
                return prop.name();
              }
              return prop.id();
            },
            TemplateDiscriminatorProperty::label);

    final Map<String, String> values = new LinkedHashMap<>();

    for (final Class<?> subType : subTypes) {
      final var subTypeIdAndName =
          extractIdAndLabelFromAnnotationOrDeriveFromType(
              subType, TemplateSubType.class, TemplateSubType::id, TemplateSubType::label);

      values.put(subTypeIdAndName.getKey(), subTypeIdAndName.getValue());

      final var currentSubTypeProperties =
          extractTemplatePropertiesFromType(subType, context).stream()
              .peek(
                  property -> {
                    if (property.getCondition() == null) {
                      final var condition =
                          new Equals(discriminatorIdAndLabel.getKey(), subTypeIdAndName.getKey());
                      property.condition(condition);
                    } else {
                      if (property.getCondition() instanceof final AllMatch allMatch) {
                        final var conditions = new ArrayList<>(allMatch.allMatch());
                        conditions.add(
                            new Equals(
                                discriminatorIdAndLabel.getKey(), subTypeIdAndName.getKey()));
                        property.condition(new AllMatch(conditions));
                      } else {
                        property.condition(
                            new AllMatch(
                                List.of(
                                    property.getCondition(),
                                    new Equals(
                                        discriminatorIdAndLabel.getKey(),
                                        subTypeIdAndName.getKey()))));
                      }
                    }
                  })
              .toList();

      properties.addAll(currentSubTypeProperties);
    }

    if (values.isEmpty()) {
      throw new IllegalStateException("Sealed type " + type + " has no subtypes");
    }

    final var discriminatorAnnotation = type.getAnnotation(TemplateDiscriminatorProperty.class);

    final String discriminatorBindingName;
    if (discriminatorAnnotation != null && !discriminatorAnnotation.name().isBlank()) {
      discriminatorBindingName = discriminatorAnnotation.name();
    } else {
      discriminatorBindingName = discriminatorIdAndLabel.getKey();
    }

    final var discriminator =
        new DiscriminatorPropertyBuilder()
            .dependantProperties(properties)
            .choices(
                values.entrySet().stream()
                    .filter(Objects::nonNull)
                    .map(entry -> new DropdownChoice(entry.getValue(), entry.getKey()))
                    .collect(Collectors.toList()))
            .id(discriminatorIdAndLabel.getKey())
            .binding(createBinding(discriminatorBindingName, context))
            .group(
                discriminatorAnnotation == null || discriminatorAnnotation.group().isBlank()
                    ? null
                    : discriminatorAnnotation.group())
            .label(discriminatorIdAndLabel.getValue())
            .description(
                discriminatorAnnotation == null || discriminatorAnnotation.description().isBlank()
                    ? null
                    : discriminatorAnnotation.description())
            .tooltip(
                discriminatorAnnotation == null || discriminatorAnnotation.tooltip().isBlank()
                    ? null
                    : discriminatorAnnotation.tooltip())
            .value(
                discriminatorAnnotation == null || discriminatorAnnotation.defaultValue().isBlank()
                    ? null
                    : discriminatorAnnotation.defaultValue());

    final var result = new ArrayList<>(List.of(discriminator));
    result.addAll(properties);
    return result;
  }

  private static <T extends Annotation>
      Map.Entry<String, String> extractIdAndLabelFromAnnotationOrDeriveFromType(
          final Class<?> type,
          final Class<T> annotationClass,
          final Function<T, String> idExtractor,
          final Function<T, String> labelExtractor) {

    final var annotation = type.getAnnotation(annotationClass);
    if (annotation != null) {
      final var id = idExtractor.apply(annotation);
      var name = labelExtractor.apply(annotation);
      if (name.isBlank()) {
        name = transformIdIntoLabel(type.getSimpleName());
      }
      return Map.entry(id, name);
    } else {
      return Map.entry(
          type.getSimpleName().toLowerCase(), transformIdIntoLabel(type.getSimpleName()));
    }
  }

  public static String transformIdIntoLabel(final String id) {
    // uppercase ids are preserved
    if (id.toUpperCase().equals(id)) {
      return id;
    }
    // A simple attempt to transform camelCase into a normal sentence (first letter capitalized,
    // spaces)
    final var label = new StringBuilder();
    for (int i = 0; i < id.length(); i++) {
      final char c = id.charAt(i);
      if (i == 0) {
        label.append(Character.toUpperCase(c));
      } else if (Character.isUpperCase(c)
          || (Character.isDigit(c) && !Character.isDigit(id.charAt(i - 1)))) {
        label.append(" ").append(Character.toLowerCase(c));
      } else {
        label.append(c);
      }
    }
    return label.toString();
  }

  private static boolean isContainerType(
      final Class<?> type, final TemplateProperty propertyAnnotation) {
    final boolean hasManualTypeOverride =
        propertyAnnotation != null && propertyAnnotation.type() != PropertyType.Unknown;
    // true if object with fields, false if primitive or collection or map or array
    // or if the type has a manual type override
    return !ClassUtils.isPrimitiveOrWrapper(type)
        && !hasManualTypeOverride
        && !"java.time".equals(type.getPackageName())
        && type != Date.class
        && type != Function.class
        && type != Supplier.class
        && type != String.class
        && type != Object.class
        && type != JsonNode.class
        && !type.isEnum()
        && !type.isArray()
        && !Collection.class.isAssignableFrom(type)
        && !Map.class.isAssignableFrom(type);
  }

  static PropertyBinding createBinding(
      final String propertyName, final TemplateGenerationContext context) {
    if (context instanceof Outbound) {
      return new OrchengInput(propertyName);
    } else {
      return new OrchengProperty(propertyName);
    }
  }
}
