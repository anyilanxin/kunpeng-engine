/*
 * Copyright camunda-community-hub contributors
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
package com.anyilanxin.connector.script.spi.impl;

import com.anyilanxin.connector.script.spi.LanguageProviderExtension;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public class DefaultLanguageProviderExtension implements LanguageProviderExtension {
  private static final String RESOURCE = "script-resource-extensions.properties";
  private Properties properties;

  @Override
  public Properties getLanguages() {
    if (properties == null) {
      loadProperties();
    }
    return properties;
  }

  private void loadProperties() {
    properties = new Properties();
    try (InputStream in = getClass().getClassLoader().getResourceAsStream(RESOURCE)) {
      properties.load(in);
    } catch (IOException e) {
      throw new RuntimeException(
          String.format("Unable to load '%s' from the classpath", RESOURCE), e);
    }
  }
}
