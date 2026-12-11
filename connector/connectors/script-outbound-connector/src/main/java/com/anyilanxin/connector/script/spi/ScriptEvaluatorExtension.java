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
package com.anyilanxin.connector.script.spi;

import com.anyilanxin.connector.script.ScriptConnectorInput.Type;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.ServiceLoader.Provider;
import java.util.Set;

public interface ScriptEvaluatorExtension {
  static List<ScriptEvaluatorExtension> load() {
    return ServiceLoader.load(ScriptEvaluatorExtension.class).stream().map(Provider::get).toList();
  }

  Set<String> getEvaluatedLanguage();

  Object evaluateScript(Type script, Map<String, Object> context);
}
