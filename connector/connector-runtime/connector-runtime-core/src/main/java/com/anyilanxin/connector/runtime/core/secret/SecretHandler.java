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
package com.anyilanxin.connector.runtime.core.secret;

import com.anyilanxin.connector.api.error.ConnectorInputException;
import com.anyilanxin.connector.api.secret.SecretContext;
import com.anyilanxin.connector.api.secret.SecretProvider;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class SecretHandler {

  private static final Logger LOG = LoggerFactory.getLogger(SecretHandler.class);

  protected final SecretProvider secretProvider;

  protected SecretReplacer secretReplacer;

  public SecretHandler(final SecretProvider secretProvider, SecretFilter secretFilter) {
    this.secretProvider = secretProvider;
    secretReplacer =
        (name, context) -> {
          if (secretFilter.isAllowed(name)) {
            return Optional.ofNullable(secretProvider.getSecret(name, context))
                .orElseThrow(
                    () ->
                        new ConnectorInputException(
                            String.format("Secret with name '%s' is not available", name)));
          }
          LOG.debug("Secret '{}' not in allow-list — placeholder left unreplaced", name);
          return null;
        };
  }

  public String replaceSecrets(String input, SecretContext context) {
    return SecretUtil.replaceSecrets(input, context, secretReplacer);
  }
}
