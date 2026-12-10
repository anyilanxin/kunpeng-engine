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

import com.anyilanxin.connector.validator.core.ElementTemplate;
import com.anyilanxin.connector.validator.core.Finding;
import com.anyilanxin.connector.validator.core.OperationMetadataIgnoreList;
import com.anyilanxin.connector.validator.core.Rule;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.JsonNode;

/**
 * Validates leaf step nodes (no child {@code steps} array). A leaf must declare {@code presetId}
 * (non-blank string) and a non-empty {@code keywords} array. {@code description} is optional.
 */
public class StepLeafShapeRule implements Rule {

  @Override
  public List<Finding> apply(Path file, JsonNode template) {
    if (OperationMetadataIgnoreList.isIgnored(file, template)) {
      return List.of();
    }
    JsonNode steps = template.path(ElementTemplate.STEPS);
    if (!steps.isArray()) {
      return List.of();
    }
    List<Finding> findings = new ArrayList<>();
    for (int i = 0; i < steps.size(); i++) {
      walk(steps.get(i), "/steps/" + i, file, findings);
    }
    return findings;
  }

  private void walk(JsonNode node, String pointer, Path file, List<Finding> findings) {
    if (!node.isObject()) {
      return;
    }
    JsonNode children = node.path(ElementTemplate.STEPS);
    if (children.isArray()) {
      for (int i = 0; i < children.size(); i++) {
        walk(children.get(i), pointer + "/steps/" + i, file, findings);
      }
      return;
    }
    JsonNode presetId = node.path(ElementTemplate.PRESET_ID);
    if (!presetId.isTextual() || presetId.asText().isBlank()) {
      findings.add(
          Finding.error(
              file, pointer + "/presetId", id(), "Leaf step is missing a non-blank \"presetId\"."));
    }
    JsonNode keywords = node.path(ElementTemplate.KEYWORDS);
    if (keywords.isMissingNode()) {
      findings.add(
          Finding.error(
              file, pointer + "/keywords", id(), "Leaf step is missing a \"keywords\" array."));
    } else if (!keywords.isArray()) {
      findings.add(
          Finding.error(
              file, pointer + "/keywords", id(), "Leaf step \"keywords\" must be an array."));
    } else if (keywords.isEmpty()) {
      findings.add(
          Finding.error(
              file,
              pointer + "/keywords",
              id(),
              "Leaf step \"keywords\" array must be non-empty."));
    }
  }
}
