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

import com.anyilanxin.connector.generator.dsl.DropdownProperty.DropdownPropertyBuilder;
import com.anyilanxin.connector.generator.dsl.PropertyBuilder;
import java.util.ArrayList;
import java.util.List;

/**
 * Marker class for the template generator to know that this property is a discriminator property.
 */
public class DiscriminatorPropertyBuilder extends DropdownPropertyBuilder {

  private final List<PropertyBuilder> dependantProperties = new ArrayList<>();

  public DiscriminatorPropertyBuilder dependantProperty(PropertyBuilder propertyBuilder) {
    dependantProperties.add(propertyBuilder);
    return this;
  }

  public DiscriminatorPropertyBuilder dependantProperties(List<PropertyBuilder> propertyBuilders) {
    dependantProperties.addAll(propertyBuilders);
    return this;
  }

  public List<PropertyBuilder> getDependantProperties() {
    return dependantProperties;
  }
}
