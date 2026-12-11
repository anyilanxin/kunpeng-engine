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
package com.anyilanxin.connector.script;

import com.anyilanxin.connector.script.spi.LanguageProviderExtension;
import java.util.Properties;

public class LanguageProvider {

  private final Properties properties;

  public LanguageProvider() {
    properties = new Properties();
    LanguageProviderExtension.load().forEach(e -> properties.putAll(e.getLanguages()));
  }

  public LanguageProvider(Properties properties) {
    this();
    this.properties.putAll(properties);
  }

  public String getLanguageForScriptResource(String scriptResource) {
    String fileExtension = scriptResource.substring(scriptResource.lastIndexOf(".") + 1);
    String language = properties.getProperty(fileExtension);
    if (language == null) {
      throw new IllegalStateException(
          String.format(
              "Could not determine script language from file suffix '%s'", fileExtension));
    }
    return language;
  }
}
