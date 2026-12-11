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
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * For each {@code .../element-templates/versioned/<base>-<N>.json}, the file's {@code version}
 * field must equal {@code N} (the suffix in the filename). Catches snapshots whose version field
 * drifted from or never matched the filename suffix.
 *
 * <p>Note: this rule does <em>not</em> require {@code id} stability across versioned snapshots. The
 * team intentionally bumps the id suffix ({@code .v0} → {@code .v1}) on breaking template changes
 * so old instances do not auto-upgrade.
 *
 * <p>Snapshots whose filename suffix starts with {@code 0} (e.g. {@code -0}, {@code -01}, {@code
 * -02}) are pre-versioning artifacts written before the {@code version} field was tracked. For
 * those, a missing {@code version} field is tolerated; if present, it must still match.
 */
public class VersionedTemplateConsistencyRule implements MultiFileRule {

  private static final Pattern VERSIONED_NAME = Pattern.compile("^(.+)-(\\d+)\\.json$");

  @Override
  public List<Finding> apply(Map<Path, JsonNode> templates) {
    List<Finding> findings = new ArrayList<>();
    for (Map.Entry<Path, JsonNode> entry : templates.entrySet()) {
      Path path = entry.getKey();
      if (!TemplateFinder.isVersioned(path)) {
        continue;
      }
      Matcher m = VERSIONED_NAME.matcher(path.getFileName().toString());
      if (!m.matches()) {
        findings.add(
            Finding.error(
                path,
                "/",
                id(),
                "Versioned template filename does not follow the {base}-{version}.json pattern."));
        continue;
      }
      String filenameVersionStr = m.group(2);
      int filenameVersion;
      try {
        filenameVersion = Integer.parseInt(filenameVersionStr);
      } catch (NumberFormatException e) {
        findings.add(
            Finding.error(
                path,
                "/",
                id(),
                "Versioned template filename suffix \""
                    + filenameVersionStr
                    + "\" is not a valid version number."));
        continue;
      }
      boolean preVersioningSnapshot = filenameVersionStr.startsWith("0");

      JsonNode template = entry.getValue();
      JsonNode versionNode = template.path(ElementTemplate.VERSION);
      boolean versionMissing = !versionNode.isNumber();
      if (versionMissing && preVersioningSnapshot) {
        continue;
      }
      if (versionMissing || versionNode.asInt() != filenameVersion) {
        findings.add(
            Finding.error(
                path,
                "/version",
                id(),
                "Filename suffix says version "
                    + filenameVersion
                    + " but the template declares "
                    + versionNode.asText("<missing>")
                    + "."));
      }
    }
    return findings;
  }
}
