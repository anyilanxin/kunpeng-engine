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

import com.anyilanxin.connector.script.ScriptConnectorInput.Type;
import com.anyilanxin.connector.script.ScriptConnectorInput.Type.Embedded;
import com.anyilanxin.connector.script.ScriptConnectorInput.Type.Resource;

public class ScriptTypeUtil {

  public static String extractScript(Type script) {
    return extractScript(script, new ScriptResourceProvider());
  }

  public static String extractScript(Type script, ScriptResourceProvider scriptResourceProvider) {
    if (script instanceof Embedded e) {
      return e.embedded();
    } else if (script instanceof Resource(String resource)) {
      return scriptResourceProvider.provideScript(resource);
    } else {
      throw new IllegalStateException("No script or resource has been provided");
    }
  }

  public static String extractLanguage(Type script) {
    return extractLanguage(script, new LanguageProvider());
  }

  public static String extractLanguage(Type script, LanguageProvider languageProvider) {
    if (script instanceof Embedded e) {
      return e.language();
    } else if (script instanceof Resource(String resource)) {
      return languageProvider.getLanguageForScriptResource(resource);
    } else {
      throw new IllegalStateException("No script or resource has been provided");
    }
  }
}
