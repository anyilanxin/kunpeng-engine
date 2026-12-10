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

import static org.assertj.core.api.Assertions.*;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ScriptResourceProviderTest {
  @Test
  void shouldLoadClasspathResource() {
    String scriptResource = "classpath:test-script.js";
    ScriptResourceProvider resourceProvider = new ScriptResourceProvider();
    String script = resourceProvider.provideScript(scriptResource);
    assertThat(script).isEqualTo("a + b;");
  }

  @Test
  void shouldLoadFileResource(@TempDir File directory) throws IOException {
    File scriptFile = new File(directory, "test-script.js");
    Files.writeString(scriptFile.toPath(), "a + b;");
    String scriptResource = "file:" + scriptFile;
    ScriptResourceProvider resourceProvider = new ScriptResourceProvider();
    String script = resourceProvider.provideScript(scriptResource);
    assertThat(script).isEqualTo("a + b;");
  }
}
