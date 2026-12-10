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
package com.anyilanxin.connector.generator.java.annotation;

import com.anyilanxin.connector.generator.java.annotation.TemplateProperty.PropertyCondition;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT})
public @interface NestedProperties {

  /**
   * Condition that will be applied to all nested properties. If the condition evaluates to false,
   * the nested properties will not be visible in the element template.
   */
  PropertyCondition condition() default @PropertyCondition(property = "");

  /**
   * Whether to add the nested path to the property name. Consider the example:
   *
   * <pre>{@code
   * MyNestedType foo;
   *
   * }</pre>
   *
   * where MyNestedType is defined like this:
   *
   * <pre>{@code
   * record MyNestedType(String bar) {}
   *
   * }</pre>
   *
   * In the example above, if this property is set to true, the property name in the generated
   * element template will be "foo.bar". If it is set to false, the property name will be "bar".
   *
   * <p>Disabling this setting can be used to define custom element template structure, overriding
   * the default behavior of nesting properties.
   */
  boolean addNestedPath() default true;

  /**
   * Group name for the nested properties. If specified, it will override the group names specified
   * for the nested properties using {@link TemplateProperty#group()}.
   */
  String group() default "";
}
