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
package com.anyilanxin.connector.runtime.core.outbound;

import tools.jackson.databind.ObjectMapper;
import com.anyilanxin.connector.api.outbound.OutboundConnectorFunction;
import com.anyilanxin.connector.runtime.core.validation.ValidationUtil;
import java.util.Arrays;
import java.util.List;

public class DiscoveryUtils {
  private DiscoveryUtils() {}

  static OutboundConnectorFactory getFactory(OutboundConnectorFunction... functions) {
    return new DefaultOutboundConnectorFactory(
        new ObjectMapper(),
        ValidationUtil.discoverDefaultValidationProviderImplementation(),
        Arrays.asList(functions),
        List.of(),
        System::getenv);
  }
}
