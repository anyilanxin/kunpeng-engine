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
package com.anyilanxin.connector.http.client.blocklist.util;

import com.anyilanxin.connector.api.error.ConnectorInputException;

public class BlocklistExceptionHelper {

  public static void throwBlocklistException(String type, String blockName) {
    String message = buildExceptionMessage(type, blockName);
    throw new ConnectorInputException(new IllegalArgumentException(message));
  }

  private static String buildExceptionMessage(String type, String blockName) {
    if (blockName == null || blockName.isBlank()) {
      return String.format("The provided %s is not allowed", type);
    } else {
      return String.format("The provided %s is not allowed (Block Name: %s)", type, blockName);
    }
  }
}
