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
package com.anyilanxin.connector.generator.cli.command;

import static com.anyilanxin.connector.generator.cli.ReturnCodes.GENERATION_FAILED;
import static com.anyilanxin.connector.generator.cli.ReturnCodes.INPUT_PREPARATION_FAILED;
import static com.anyilanxin.connector.generator.cli.ReturnCodes.SUCCESS;

import com.anyilanxin.connector.generator.api.CliCompatibleTemplateGenerator;
import com.anyilanxin.connector.generator.api.CliCompatibleTemplateGenerator.ScanResult;
import java.util.List;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.ParentCommand;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.dataformat.yaml.YAMLFactory;

@Command(name = "scan")
public class Scan implements Callable<Integer> {

  @ParentCommand ConGen connectorGen;

  @Parameters(index = "0", description = "name of the generator to invoke")
  String generatorName;

  @Parameters(
      index = "1..*",
      description =
          "parameters to be passed to the generator (at least the generation source)."
              + " Refer to the documentation of the specific generator module for details.")
  List<String> params;

  private static final ObjectMapper mapper = new ObjectMapper(new YAMLFactory());

  @SuppressWarnings("unchecked")
  @Override
  public Integer call() {
    CliCompatibleTemplateGenerator<Object> generator =
        (CliCompatibleTemplateGenerator<Object>) Generate.loadGenerator(generatorName);
    Object input;
    try {
      input = generator.prepareInput(params);
    } catch (Exception e) {
      System.err.println("Error while preparing input data: " + e.getMessage());
      return INPUT_PREPARATION_FAILED.getCode();
    }
    ScanResult result;
    try {
      result = generator.scan(input);
    } catch (Exception e) {
      System.err.println("The API is not supported: " + e.getMessage());
      return GENERATION_FAILED.getCode();
    }
    try {
      var resultString = mapper.writeValueAsString(result);
      System.out.println(resultString);
      return SUCCESS.getCode();
    } catch (JacksonException e) {
      System.err.println("Failed to serialize result: " + e.getMessage());
      return GENERATION_FAILED.getCode();
    }
  }
}
