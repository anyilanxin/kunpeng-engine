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
package com.anyilanxin.connector.generator.api;

import java.util.List;

public interface CliCompatibleTemplateGenerator<IN> extends ElementTemplateGenerator<IN> {

  /** ID of the generator. This ID is used to identify the generator in the CLI. */
  String getGeneratorId();

  /**
   * Prepare the input for the generation process. This method receives a list of CLI parameters
   * passed to the generator and should return a data structure consumable by the other methods.
   */
  IN prepareInput(List<String> parameters);

  /** Provides a usage description for the generator. This description is used in the CLI help. */
  String getUsage();

  /** Scan the source and do a dry run of the generation process. */
  ScanResult scan(IN input);

  /**
   * Preview of the generation result.
   *
   * @param templateId ID of the resulting template
   * @param templateName Name of the resulting template
   * @param templateVersion Version of the resulting template
   * @param templateType Type of the resulting template
   * @param additionalData Any additional information provided by the generator
   */
  record ScanResult(
      String templateId,
      String templateName,
      Long templateVersion,
      String templateType,
      Object additionalData) {}
}
