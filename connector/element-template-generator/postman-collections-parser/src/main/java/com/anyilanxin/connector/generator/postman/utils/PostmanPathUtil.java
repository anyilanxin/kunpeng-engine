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

import static com.anyilanxin.connector.generator.postman.utils.PostmanOperationUtil.POSTMAN_VARIABLE_PREFIX_TAG;
import static com.anyilanxin.connector.generator.postman.utils.PostmanOperationUtil.POSTMAN_VARIABLE_SUFFIX_TAG;

import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationProperty.Target;
import com.anyilanxin.connector.generator.postman.model.PostmanCollectionV210.Item.Endpoint;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.apache.commons.lang3.StringUtils;

public class PostmanPathUtil {

  public static Set<HttpOperationProperty> transformToPathProperty(Endpoint endpoint) {
    Set<HttpOperationProperty> pathParams = new HashSet<>();
    var urlWithoutQueryParams = extractPathFromUrl(endpoint);

    // variables {variable}
    var pathArguments =
        Optional.ofNullable(StringUtils.substringsBetween(urlWithoutQueryParams, "{", "}"))
            .orElse(new String[] {});

    for (String pathArgument : pathArguments) {
      pathParams.add(
          HttpOperationProperty.createStringProperty(pathArgument, Target.PATH, "", true, ""));
    }
    return pathParams;
  }

  public static String extractPathFromUrl(Endpoint endpoint) {
    List<String> pathSegments = new ArrayList<>();

    if (StringUtils.isNotBlank(endpoint.request().url().protocol())) {
      pathSegments.add(
          endpoint.request().url().protocol() + ":/"); // FIXME: one slash from protocol is weird
    }

    var host = String.join(".", endpoint.request().url().host());
    pathSegments.add(host);

    // fixes https://github.com/camunda/connectors/issues/3322
    List<String> path =
        endpoint.request().url().path() == null ? List.of() : endpoint.request().url().path();
    pathSegments.addAll(path);
    return pathSegments.stream()
        .map(s -> s.replace("+", "_"))
        .map(
            s -> {
              if (s.startsWith(POSTMAN_VARIABLE_PREFIX_TAG)
                  && s.endsWith(POSTMAN_VARIABLE_SUFFIX_TAG)) {
                return s.replace(POSTMAN_VARIABLE_PREFIX_TAG, "{")
                    .replace(POSTMAN_VARIABLE_SUFFIX_TAG, "}");
              }
              return s;
            })
        .map(
            s -> {
              if (s.startsWith(":")) {
                return s.replace(":", "{").concat("}");
              }
              return s;
            })
        .collect(Collectors.joining("/", "", ""));
  }
}
