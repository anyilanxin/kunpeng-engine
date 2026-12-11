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
import static com.anyilanxin.connector.generator.cli.ReturnCodes.SUCCESS;

import com.anyilanxin.connector.generator.cli.GeneratorServiceLoader;
import java.util.concurrent.Callable;
import picocli.CommandLine.Command;

@Command(name = "list")
public class ListGenerators implements Callable<Integer> {

  public Integer call() {
    System.out.println("Available generators:");
    try {
      GeneratorServiceLoader.loadGenerators()
          .forEach(
              (key, generator) ->
                  System.out.println(" - " + key + ", usage: " + generator.getUsage()));
    } catch (Exception e) {
      System.err.println("Failed to list generators: " + e.getMessage());
      return GENERATION_FAILED.getCode();
    }
    return SUCCESS.getCode();
  }
}
