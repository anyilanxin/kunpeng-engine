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
package com.anyilanxin.connector.generator.postman.utils;

import com.anyilanxin.connector.generator.dsl.http.HttpFeelBuilder;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty.Target;
import com.anyilanxin.connector.generator.postman.model.PostmanCollectionV210.Item.Endpoint;
import com.anyilanxin.connector.generator.postman.utils.PostmanBodyUtil.BodyParseResult.Detailed;
import com.anyilanxin.connector.generator.postman.utils.PostmanBodyUtil.BodyParseResult.Raw;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;

public class PostmanBodyUtil {

  private static final Logger LOG = LoggerFactory.getLogger(PostmanBodyUtil.class);

  public sealed interface BodyParseResult permits BodyParseResult.Detailed, BodyParseResult.Raw {

    record Detailed(HttpFeelBuilder feelBuilder, List<HttpOperationProperty> properties)
        implements BodyParseResult {}

    record Raw(String rawBody) implements BodyParseResult {}
  }

  public static BodyParseResult parseBody(Endpoint endpoint) {
    if (endpoint.request().body() == null) {
      return new Raw("");
    }

    switch (endpoint.request().body().mode()) {
      case raw -> {
        return processPostmanRawBody(endpoint.request().body().raw());
      }
      case urlencoded, formdata, graphql, file -> {
        LOG.warn(
            "Error building endpoint '"
                + endpoint.name()
                + "'. Body type '"
                + endpoint.request().body().mode()
                + "' not supported");
        return new Raw("");
      }
      default -> {
        return new Raw("");
      }
    }
  }

  private static BodyParseResult processPostmanRawBody(String bodyContent) {
    if (StringUtils.isBlank(bodyContent) || "{}".equals(bodyContent)) {
      return new Raw("");
    }

    try {
      JsonNode parsedBody = ObjectMapperProvider.getInstance().readTree(bodyContent);
      boolean isComplex = false;
      for (var element : parsedBody.values()) {
        if (element.isContainer()) {
          isComplex = true;
        }
      }

      if (isComplex) {
        return new Raw(
            Optional.ofNullable(bodyContent)
                .orElse("")
                .replaceAll("\\{\\{", "")
                .replaceAll("}}", ""));
      } else {
        List<HttpOperationProperty> properties = new ArrayList<>();
        var contextBuilder = HttpFeelBuilder.context();

        for (var node : parsedBody.properties()) {
          var property =
              HttpOperationProperty.createStringProperty(
                  node.getKey(), Target.BODY, StringUtils.EMPTY, true, node.getValue().asText());
          properties.add(property);
          contextBuilder.property(node.getKey(), property.id());
        }

        return new Detailed(contextBuilder, properties);
      }
    } catch (JacksonException e) {
      LOG.warn("Wasn't able to parse body: " + bodyContent);
      return new Raw("");
    }
  }
}
