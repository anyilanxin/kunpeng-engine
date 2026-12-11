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

import com.fasterxml.jackson.annotation.JsonProperty;

public sealed interface PropertyBinding {

  @JsonProperty("type")
  String type();

  record OrchengInput(String name) implements PropertyBinding {

    public OrchengInput(final String name) {
      this.name = sanitizeName(name);
    }

    private static String sanitizeName(final String name) {
      // Replace invalid characters (e.g., dashes) with underscores
      String sanitized = name.replaceAll("[^a-zA-Z0-9_.]", "_");

      // Ensure it starts with a letter or underscore
      if (!sanitized.matches("[a-zA-Z_].*")) {
        sanitized = "_" + sanitized;
      }

      return sanitized;
    }

    @Override
    public String type() {
      return "orcheng:input";
    }
  }

  record OrchengTaskHeader(String key) implements PropertyBinding {

    @Override
    public String type() {
      return "orcheng:taskHeader";
    }
  }

  record OrchengTaskDefinition(String property) implements PropertyBinding {

    public static OrchengTaskDefinition TYPE = new OrchengTaskDefinition("type");
    public static OrchengTaskDefinition RETRIES = new OrchengTaskDefinition("retries");

    @Override
    public String type() {
      return "orcheng:taskDefinition";
    }
  }

  record OrchengProperty(String name) implements PropertyBinding {

    public static OrchengProperty TYPE = new OrchengProperty("inbound.type");

    @Override
    public String type() {
      return "orcheng:property";
    }
  }

  record OrchengSubscriptionProperty(String name) implements PropertyBinding {
    public static OrchengSubscriptionProperty CORRELATION_KEY =
        new OrchengSubscriptionProperty("correlationKey");

    @Override
    public String type() {
      return "bpmn:Message#orcheng:subscription#property";
    }
  }

  record MessageProperty(String name) implements PropertyBinding {
    public static MessageProperty NAME = new MessageProperty("name");

    @Override
    public String type() {
      return "bpmn:Message#property";
    }
  }

  record OrchengLinkedResource(String linkName, String property) implements PropertyBinding {

    @Override
    public String type() {
      return "orcheng:linkedResource";
    }
  }

  /**
   * Binding type used exclusively inside configuration templates. Maps a property to a key in the
   * configuration's value object. Never used for host element-template properties.
   */
  record ConfigurationTemplateProperty(String name) implements PropertyBinding {

    @Override
    public String type() {
      return "property";
    }
  }
}
