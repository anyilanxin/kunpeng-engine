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

import com.anyilanxin.connector.validator.core.Finding;
import com.anyilanxin.connector.validator.core.Rule;
import com.networknt.schema.Error;
import com.networknt.schema.Schema;
import com.networknt.schema.SchemaRegistry;
import com.networknt.schema.dialect.Dialects;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Validates each template against the upstream Camunda element-template JSON schema.
 *
 * <p>Schema is fetched once at construction from {@link #SCHEMA_URL}. If the fetch fails the
 * constructor throws — failing loudly is preferable to silently skipping schema validation.
 */
public class SchemaRule implements Rule {

  /**
   * Pinned schema version. Bump deliberately (in lockstep with the @kunpeng-io schema package
   * upgrade) rather than tracking {@code latest}, so validator behavior is reproducible across CI
   * runs and local machines. Override at runtime via {@code --schema-url} or {@code
   * ORCHENG_TEMPLATE_SCHEMA_URL}.
   */
  public static final String SCHEMA_VERSION = "2026.11.1";

  public static final String SCHEMA_URL =
      "https://unpkg.com/@kunpeng-io/element-templates-json-schema@"
          + SCHEMA_VERSION
          + "/resources/schema.json";

  private final Schema schema;

  public SchemaRule() {
    this(SCHEMA_URL);
  }

  public SchemaRule(String schemaUrl) {
    this.schema = loadSchema(schemaUrl);
  }

  @Override
  public List<Finding> apply(Path file, JsonNode template) {
    List<Error> errors = schema.validate(template);
    return errors.stream()
        .map(m -> Finding.error(file, m.getInstanceLocation().toString(), id(), m.getMessage()))
        .toList();
  }

  private static Schema loadSchema(String url) {
    try {
      HttpClient client =
          HttpClient.newBuilder()
              .followRedirects(HttpClient.Redirect.NORMAL)
              .connectTimeout(Duration.ofSeconds(10))
              .build();
      HttpRequest request =
          HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).GET().build();
      HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() / 100 != 2) {
        throw new IllegalStateException(
            "Failed to fetch schema from " + url + ": HTTP " + response.statusCode());
      }
      ObjectMapper mapper = new ObjectMapper();
      JsonNode schemaNode = mapper.readTree(response.body());
      return SchemaRegistry.withDialect(Dialects.getDraft7()).getSchema(schemaNode);
    } catch (IOException e) {
      throw new UncheckedIOException("Failed to fetch element-template schema from " + url, e);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new RuntimeException("Interrupted while fetching schema", e);
    }
  }
}
