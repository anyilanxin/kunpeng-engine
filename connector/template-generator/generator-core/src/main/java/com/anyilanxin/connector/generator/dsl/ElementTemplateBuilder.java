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

import com.anyilanxin.connector.generator.dsl.ElementTemplate.ElementTypeWrapper;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengProperty;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.OrchengTaskDefinition;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Builder for creating an element template. */
public class ElementTemplateBuilder {

  protected final List<PropertyGroup> groups = new ArrayList<>();
  protected final List<Property> properties = new ArrayList<>();
  protected final List<Step> steps = new ArrayList<>();
  protected final List<Preset> presets = new ArrayList<>();
  protected final List<ConfigurationTemplate> configurationTemplates = new ArrayList<>();
  private final Mode mode;
  protected String id;
  protected String name;
  protected long version;
  protected ElementTemplateCategory category = ElementTemplateCategory.CONNECTORS;
  protected ElementTemplateIcon icon;
  protected String documentationRef;
  protected String description;
  protected Engines engines;
  protected String[] keywords;
  protected Set<String> appliesTo;
  protected BpmnType elementType;

  private ElementTemplateBuilder(final Mode mode) {
    this.mode = mode;
  }

  public static ElementTemplateBuilder createOutbound() {
    return new ElementTemplateBuilder(Mode.OUTBOUND);
  }

  public static ElementTemplateBuilder createInbound() {
    return new ElementTemplateBuilder(Mode.INBOUND);
  }

  /**
   * Seeds a new builder from an existing element template, copying its metadata, groups,
   * properties, steps, and presets. Intended for deriving one connector's template from another's
   * generated template (e.g. reusing HTTP JSON's authentication properties for a connector that
   * executes as an HTTP JSON task under the hood) -- follow up with {@link
   * #removeProperties(Predicate)}, {@link #removePropertyGroups(Predicate)}, and {@link
   * #replaceProperty(Property)} to adjust what was inherited, and {@link #properties(Property...)}
   * / {@link #propertyGroups(PropertyGroup...)} to layer on what's new.
   */
  public static ElementTemplateBuilder from(final ElementTemplate base) {
    Objects.requireNonNull(base, "base must not be null");
    final boolean outbound =
        base.properties().stream().anyMatch(p -> p.binding instanceof OrchengTaskDefinition);
    final ElementTemplateBuilder builder =
        new ElementTemplateBuilder(outbound ? Mode.OUTBOUND : Mode.INBOUND);
    builder.id = base.id();
    builder.name = base.name();
    builder.version = base.version();
    builder.category = base.category();
    builder.documentationRef = base.documentationRef();
    builder.engines = base.engines();
    builder.description = base.description();
    builder.keywords = base.keywords();
    builder.appliesTo = base.appliesTo();
    builder.elementType = base.elementType() == null ? null : base.elementType().resolveType();
    builder.icon = base.icon();
    builder.groups.addAll(base.groups());
    builder.properties.addAll(base.properties());
    if (base.steps() != null) {
      builder.steps.addAll(base.steps());
    }
    if (base.presets() != null) {
      builder.presets.addAll(base.presets());
    }
    if (base.configurationTemplates() != null) {
      builder.configurationTemplates.addAll(base.configurationTemplates());
    }
    return builder;
  }

  /**
   * Removes every property matching {@code predicate}. Use after {@link #from(ElementTemplate)} to
   * prune an inherited base template before layering on new properties.
   */
  public ElementTemplateBuilder removeProperties(final Predicate<Property> predicate) {
    properties.removeIf(predicate);
    return this;
  }

  /**
   * Removes every property group matching {@code predicate}. See {@link
   * #removeProperties(Predicate)}.
   */
  public ElementTemplateBuilder removePropertyGroups(final Predicate<PropertyGroup> predicate) {
    groups.removeIf(predicate);
    return this;
  }

  /**
   * Removes every configuration template matching {@code predicate}. See {@link
   * #removeProperties(Predicate)} -- use after {@link #from(ElementTemplate)} to prune inherited
   * configuration templates that don't apply to the derived connector (e.g. one covering auth
   * mechanisms the derived connector doesn't support).
   */
  public ElementTemplateBuilder removeConfigurationTemplates(
      final Predicate<ConfigurationTemplate> predicate) {
    configurationTemplates.removeIf(predicate);
    return this;
  }

  /**
   * Replaces the inherited property sharing {@code replacement}'s id (if any) with {@code
   * replacement} at the same list position, or simply appends it if no such property exists yet.
   * Preserving position (rather than removing and re-appending) matters because property order is
   * significant: a property's {@code condition} may only reference a property appearing earlier in
   * the list. Use to override a single inherited property -- e.g. narrowing a Dropdown's choices --
   * without rebuilding the rest of an inherited base template.
   *
   * @throws IllegalArgumentException if {@code replacement.id} is {@code null} -- id-less
   *     properties (e.g. a non-configurable type's hidden property) can't be matched unambiguously
   */
  public ElementTemplateBuilder replaceProperty(final Property replacement) {
    Objects.requireNonNull(replacement, "replacement must not be null");
    if (replacement.id == null) {
      throw new IllegalArgumentException("replacement.id must not be null");
    }
    int index = -1;
    for (int i = 0; i < properties.size(); i++) {
      if (Objects.equals(properties.get(i).id, replacement.id)) {
        index = i;
        break;
      }
    }
    if (index >= 0) {
      properties.set(index, replacement);
    } else {
      properties.add(replacement);
    }
    return this;
  }

  protected boolean isTypeAssigned() {
    return switch (mode) {
      case INBOUND ->
          properties.stream().anyMatch(property -> property.binding.equals(OrchengProperty.TYPE));
      case OUTBOUND ->
          properties.stream()
              .anyMatch(property -> property.binding.equals(OrchengTaskDefinition.TYPE));
    };
  }

  public ElementTemplateBuilder type(final String type) {
    return type(type, false);
  }

  public ElementTemplateBuilder type(final String type, final boolean configurable) {
    final Property property;
    switch (mode) {
      case INBOUND:
        if (configurable) {
          groups.addFirst(
              PropertyGroup.builder().id("connectorType").label("Connector type").build());
          property =
              StringProperty.builder()
                  .binding(OrchengProperty.TYPE)
                  .value(type)
                  .id("connectorType")
                  .group("connectorType")
                  .feel(FeelMode.disabled)
                  .build();
        } else {
          property = HiddenProperty.builder().binding(OrchengProperty.TYPE).value(type).build();
        }
        break;
      case OUTBOUND:
        if (configurable) {
          groups.addFirst(
              PropertyGroup.builder()
                  .id("taskDefinitionType")
                  .label("Task definition type")
                  .build());
          property =
              StringProperty.builder()
                  .binding(OrchengTaskDefinition.TYPE)
                  .value(type)
                  .id("taskDefinitionType")
                  .group("taskDefinitionType")
                  .feel(FeelMode.disabled)
                  .build();
        } else {
          property =
              HiddenProperty.builder().binding(OrchengTaskDefinition.TYPE).value(type).build();
        }
        break;
      default:
        throw new IllegalStateException("Unexpected builder mode value: " + mode);
    }
    properties.add(property);
    return this;
  }

  public ElementTemplateBuilder id(final String id) {
    this.id = id;
    return this;
  }

  public ElementTemplateBuilder name(final String name) {
    this.name = name;
    return this;
  }

  public ElementTemplateBuilder version(final long version) {
    this.version = version;
    return this;
  }

  public ElementTemplateBuilder category(final ElementTemplateCategory category) {
    this.category = category;
    return this;
  }

  public ElementTemplateBuilder engines(final Engines engines) {
    this.engines = engines;
    return this;
  }

  public ElementTemplateBuilder icon(final ElementTemplateIcon icon) {
    this.icon = icon;
    return this;
  }

  public ElementTemplateBuilder documentationRef(final String documentationRef) {
    this.documentationRef = documentationRef;
    return this;
  }

  public ElementTemplateBuilder description(final String description) {
    this.description = description;
    return this;
  }

  public ElementTemplateBuilder keywords(final String[] keywords) {
    this.keywords = keywords;
    return this;
  }

  public ElementTemplateBuilder appliesTo(final Set<BpmnType> appliesTo) {
    this.appliesTo = appliesTo.stream().map(BpmnType::getName).collect(Collectors.toSet());
    return this;
  }

  public ElementTemplateBuilder appliesTo(final BpmnType... appliesTo) {
    this.appliesTo = Arrays.stream(appliesTo).map(BpmnType::getName).collect(Collectors.toSet());
    return this;
  }

  public ElementTemplateBuilder elementType(final BpmnType elementType) {
    this.elementType = elementType;
    return this;
  }

  public ElementTemplateBuilder propertyGroups(final PropertyGroup... groups) {
    this.groups.addAll(Arrays.asList(groups));
    properties.addAll(Arrays.stream(groups).flatMap(group -> group.properties().stream()).toList());
    return this;
  }

  public ElementTemplateBuilder propertyGroups(final Collection<PropertyGroup> groups) {
    this.groups.addAll(groups);
    properties.addAll(groups.stream().flatMap(group -> group.properties().stream()).toList());
    return this;
  }

  public ElementTemplateBuilder properties(final Property... properties) {
    this.properties.addAll(Arrays.asList(properties));
    return this;
  }

  public ElementTemplateBuilder properties(final Collection<Property> properties) {
    this.properties.addAll(properties);
    return this;
  }

  /**
   * Reorders the properties list so properties are grouped together in the given group-id sequence,
   * preserving each property's relative order within its own group. Properties whose group isn't
   * listed (including ungrouped ones) keep their current relative order and sort after every listed
   * group.
   *
   * <p>Call once, right before {@link #build()}, to state the template's final property order
   * explicitly instead of relying on the order {@link #propertyGroups(PropertyGroup...)} / {@link
   * #properties(Property...)} happened to be called in -- property order is significant: a
   * property's {@code condition} or FEEL {@code value} may only reference one appearing earlier in
   * the list, and the Modeler properties panel displays each group's section in the order its
   * properties first appear here (independent of the {@code groups} list's own order).
   */
  public ElementTemplateBuilder reorderPropertiesByGroup(final List<String> groupOrder) {
    properties.sort(
        Comparator.comparingInt(
            p -> {
              // groupOrder.indexOf(null) would throw: List.of(...)'s indexOf rejects a null
              // query arg outright, unlike ArrayList's.
              if (p.group == null) {
                return Integer.MAX_VALUE;
              }
              final int rank = groupOrder.indexOf(p.group);
              return rank < 0 ? Integer.MAX_VALUE : rank;
            }));
    return this;
  }

  public ElementTemplateBuilder steps(final Collection<Step> steps) {
    this.steps.addAll(steps);
    return this;
  }

  public ElementTemplateBuilder presets(final Collection<Preset> presets) {
    this.presets.addAll(presets);
    return this;
  }

  public ElementTemplateBuilder configurationTemplates(
      final Collection<ConfigurationTemplate> configurationTemplates) {
    this.configurationTemplates.addAll(configurationTemplates);
    return this;
  }

  public ElementTemplate build() {
    if (!isTypeAssigned()) {
      throw new IllegalStateException("type is not assigned");
    }
    return new ElementTemplate(
        id,
        name,
        version,
        category,
        documentationRef,
        engines,
        description,
        keywords,
        appliesTo,
        ElementTypeWrapper.from(elementType),
        groups,
        properties,
        icon,
        steps.isEmpty() ? null : steps,
        presets.isEmpty() ? null : presets,
        configurationTemplates);
  }

  private enum Mode {
    INBOUND,
    OUTBOUND
  }
}
