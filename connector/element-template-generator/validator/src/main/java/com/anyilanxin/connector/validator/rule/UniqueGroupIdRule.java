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
import com.anyilanxin.connector.validator.core.Rule;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Each entry in {@code groups[]} must have a unique {@code id}. */
public class UniqueGroupIdRule implements Rule {

  @Override
  public List<Finding> apply(Path file, JsonNode template) {
    JsonNode groups = template.path(ElementTemplate.GROUPS);
    if (!groups.isArray()) {
      return List.of();
    }
    Map<String, Integer> firstSeen = new HashMap<>();
    List<Finding> findings = new ArrayList<>();
    for (int i = 0; i < groups.size(); i++) {
      JsonNode idNode = groups.get(i).path(ElementTemplate.ID);
      if (!idNode.isTextual()) {
        continue;
      }
      String groupId = idNode.asText();
      Integer previous = firstSeen.putIfAbsent(groupId, i);
      if (previous != null) {
        findings.add(
            Finding.error(
                file,
                "/groups/" + i + "/id",
                id(),
                "Duplicate group id \""
                    + groupId
                    + "\" — first declared at /groups/"
                    + previous
                    + "/id."));
      }
    }
    return findings;
  }
}
