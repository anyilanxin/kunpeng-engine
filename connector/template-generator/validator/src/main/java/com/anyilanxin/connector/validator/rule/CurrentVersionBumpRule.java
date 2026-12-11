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
import com.anyilanxin.connector.validator.core.MultiFileRule;
import com.anyilanxin.connector.validator.core.TemplateFinder;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * For each non-versioned template, locate the highest-versioned snapshot in the same connector's
 * {@code element-templates/} subtree that shares the same {@code id}. If one exists, the current
 * template's {@code version} field must be exactly that snapshot's version plus one.
 *
 * <p>If no versioned snapshot shares the same id, the rule is silent — this naturally handles
 * intentional id renames ({@code .v0} → {@code .v1}) where the current template starts a new
 * lineage with no historical sibling under the new id.
 */
public class CurrentVersionBumpRule implements MultiFileRule {

  @Override
  public List<Finding> apply(Map<Path, JsonNode> templates) {
    Map<String, Integer> highestSnapshotByScope = new HashMap<>();
    for (Map.Entry<Path, JsonNode> entry : templates.entrySet()) {
      Path path = entry.getKey();
      if (!TemplateFinder.isVersioned(path)) {
        continue;
      }
      String scopeKey = scopeKey(path, entry.getValue());
      if (scopeKey == null) {
        continue;
      }
      JsonNode versionNode = entry.getValue().path(ElementTemplate.VERSION);
      if (!versionNode.isNumber()) {
        continue;
      }
      highestSnapshotByScope.merge(scopeKey, versionNode.asInt(), Math::max);
    }

    List<Finding> findings = new ArrayList<>();
    for (Map.Entry<Path, JsonNode> entry : templates.entrySet()) {
      Path path = entry.getKey();
      if (TemplateFinder.isVersioned(path)) {
        continue;
      }
      String scopeKey = scopeKey(path, entry.getValue());
      if (scopeKey == null) {
        continue;
      }
      Integer maxSnapshot = highestSnapshotByScope.get(scopeKey);
      if (maxSnapshot == null) {
        continue;
      }
      int expected = maxSnapshot + 1;
      JsonNode versionNode = entry.getValue().path(ElementTemplate.VERSION);
      String tmplId = entry.getValue().path(ElementTemplate.ID).asText();
      if (!versionNode.isNumber()) {
        findings.add(
            Finding.error(
                path,
                "/version",
                id(),
                "Current template missing 'version' field; highest versioned snapshot with id \""
                    + tmplId
                    + "\" is "
                    + maxSnapshot
                    + ", expected "
                    + expected
                    + "."));
        continue;
      }
      int current = versionNode.asInt();
      if (current != expected) {
        findings.add(
            Finding.error(
                path,
                "/version",
                id(),
                "Current template version is "
                    + current
                    + " but highest versioned snapshot with id \""
                    + tmplId
                    + "\" is "
                    + maxSnapshot
                    + "; expected "
                    + expected
                    + "."));
      }
    }
    return findings;
  }

  private static String scopeKey(Path path, JsonNode template) {
    String tmplId = template.path(ElementTemplate.ID).asText("");
    if (tmplId.isEmpty()) {
      return null;
    }
    Path elementTemplatesDir = elementTemplatesDir(path);
    if (elementTemplatesDir == null) {
      return null;
    }
    return elementTemplatesDir + "::" + tmplId;
  }

  private static Path elementTemplatesDir(Path path) {
    Path p = path.getParent();
    while (p != null) {
      Path name = p.getFileName();
      if (name != null && "element-templates".equals(name.toString())) {
        return p;
      }
      p = p.getParent();
    }
    return null;
  }
}
