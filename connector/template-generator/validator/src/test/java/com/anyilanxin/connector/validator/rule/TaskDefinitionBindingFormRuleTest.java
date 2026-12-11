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
package com.anyilanxin.connector.validator.rule;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.anyilanxin.connector.validator.core.Finding;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class TaskDefinitionBindingFormRuleTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();
  private static final Path FILE = Path.of("template.json");
  private final TaskDefinitionBindingFormRule rule = new TaskDefinitionBindingFormRule();

  @Test
  void canonicalForm_noFindings() throws Exception {
    JsonNode t =
        read(
            "{ \"properties\": [{ \"type\": \"Hidden\", \"value\": \"io.camunda:foo:1\","
                + " \"binding\": { \"type\": \"kunpeng:taskDefinition\", \"property\": \"type\" } }] }");
    assertThat(rule.apply(FILE, t)).isEmpty();
  }

  @Test
  void legacyForm_oneFinding() throws Exception {
    JsonNode t =
        read(
            "{ \"properties\": [{ \"type\": \"Hidden\", \"value\": \"io.camunda:foo:1\","
                + " \"binding\": { \"type\": \"kunpeng:taskDefinition:type\" } }] }");
    List<Finding> findings = rule.apply(FILE, t);
    assertThat(findings).hasSize(1);
    assertThat(findings.get(0).jsonPointer()).isEqualTo("/properties/0/binding/type");
    assertThat(findings.get(0).message())
        .contains("kunpeng:taskDefinition:type")
        .contains("kunpeng:taskDefinition");
  }

  @Test
  void multipleLegacyOccurrences_multipleFindings() throws Exception {
    JsonNode t =
        read(
            "{ \"properties\": ["
                + "{ \"binding\": { \"type\": \"kunpeng:taskDefinition:type\" } },"
                + "{ \"binding\": { \"type\": \"kunpeng:input\", \"name\": \"x\" } },"
                + "{ \"binding\": { \"type\": \"kunpeng:taskDefinition:type\" } } ] }");
    List<Finding> findings = rule.apply(FILE, t);
    assertThat(findings).hasSize(2);
    assertThat(findings.get(0).jsonPointer()).isEqualTo("/properties/0/binding/type");
    assertThat(findings.get(1).jsonPointer()).isEqualTo("/properties/2/binding/type");
  }

  @Test
  void otherBindingTypes_ignored() throws Exception {
    JsonNode t =
        read(
            "{ \"properties\": ["
                + "{ \"binding\": { \"type\": \"kunpeng:input\", \"name\": \"x\" } },"
                + "{ \"binding\": { \"type\": \"kunpeng:property\", \"name\": \"y\" } },"
                + "{ \"binding\": { \"type\": \"kunpeng:taskHeader\", \"key\": \"k\" } } ] }");
    assertThat(rule.apply(FILE, t)).isEmpty();
  }

  @Test
  void missingPropertiesArray_noFindings() throws Exception {
    assertThat(rule.apply(FILE, read("{}"))).isEmpty();
    assertThat(rule.apply(FILE, read("{ \"properties\": null }"))).isEmpty();
  }

  private static JsonNode read(String json) throws Exception {
    return MAPPER.readTree(json);
  }
}
