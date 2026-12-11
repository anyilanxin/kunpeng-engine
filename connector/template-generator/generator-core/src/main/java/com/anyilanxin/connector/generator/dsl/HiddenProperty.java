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

import com.anyilanxin.connector.generator.java.annotation.FeelMode;

public final class HiddenProperty extends Property {

  public static final String TYPE = "Hidden";

  public HiddenProperty(
      String name,
      String label,
      String description,
      Boolean required,
      String value,
      GeneratedValue generatedValue,
      PropertyConstraints constraints,
      FeelMode feel,
      String group,
      PropertyBinding binding,
      PropertyCondition condition,
      Boolean secret) {
    super(
        name,
        label,
        description,
        required,
        value,
        generatedValue,
        constraints,
        feel,
        group,
        binding,
        condition,
        null,
        null,
        null,
        null,
        TYPE,
        secret);
  }

  public static HiddenPropertyBuilder builder() {
    return new HiddenPropertyBuilder();
  }

  @Override
  public HiddenPropertyBuilder toBuilder() {
    return PropertyBuilder.copyBaseFieldsFrom(builder(), this);
  }

  public static class HiddenPropertyBuilder extends PropertyBuilder {

    protected HiddenPropertyBuilder() {}

    @Override
    public HiddenProperty build() {
      if (value != null && !(value instanceof String)) {
        throw new IllegalStateException("Value of a hidden property must be a string");
      }
      return new HiddenProperty(
          id,
          label,
          description,
          optional,
          (String) value,
          generatedValue,
          constraints,
          feel,
          group,
          binding,
          condition,
          secret);
    }
  }
}
