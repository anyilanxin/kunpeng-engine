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

public final class BooleanProperty extends Property {

  public static final String TYPE = "Boolean";

  public BooleanProperty(
      String name,
      String label,
      String description,
      Boolean required,
      Boolean value,
      GeneratedValue generatedValue,
      PropertyConstraints constraints,
      FeelMode feel,
      String group,
      PropertyBinding binding,
      PropertyCondition condition,
      String tooltip,
      Object exampleValue,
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
        tooltip,
        null,
        exampleValue,
        null,
        TYPE,
        secret);
  }

  public static BooleanPropertyBuilder builder() {
    return new BooleanPropertyBuilder();
  }

  @Override
  public BooleanPropertyBuilder toBuilder() {
    return PropertyBuilder.copyBaseFieldsFrom(builder(), this);
  }

  public static class BooleanPropertyBuilder extends PropertyBuilder {

    private BooleanPropertyBuilder() {}

    @Override
    public BooleanProperty build() {
      if (value != null && !(value instanceof Boolean)) {
        throw new IllegalStateException("Value of a boolean property must be a boolean");
      }

      return new BooleanProperty(
          id,
          label,
          description,
          optional,
          (Boolean) value,
          generatedValue,
          constraints,
          feel,
          group,
          binding,
          condition,
          tooltip,
          exampleValue,
          secret);
    }
  }
}
