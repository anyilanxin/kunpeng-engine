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
package com.anyilanxin.connector.generator.java.json;

import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

public class FeelModelSerializer extends ValueSerializer<FeelMode> {
  @Override
  public void serialize(
      FeelMode feelMode, JsonGenerator jsonGenerator, SerializationContext serializationContext) {
    if (feelMode == FeelMode.staticFeel) {
      // The Element Template specification expects "static" instead of "staticFeel" for the static
      // FEEL mode.
      // https://github.com/camunda/element-templates-json-schema/blob/ff13a03abd02bfb45a6fe495dd291c1d9ee61dbd/packages/zeebe-element-templates-json-schema/src/defs/properties.json#L1008
      jsonGenerator.writeString("static");
    } else {
      jsonGenerator.writeString(feelMode.name());
    }
  }

  @Override
  public Class<FeelMode> handledType() {
    return FeelMode.class;
  }
}
