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

import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty.PropertyType;
import com.anyilanxin.connector.script.ScriptConnectorInput.Type.Embedded;
import com.anyilanxin.connector.script.ScriptConnectorInput.Type.Resource;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.annotation.JsonTypeInfo.Id;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

@JsonIgnoreProperties(ignoreUnknown = true)
public record ScriptConnectorInput(
    @TemplateProperty(label = "Script description", description = "How the script is implemented")
        @NotNull @Valid ScriptConnectorInput.Type script,
    @TemplateProperty(
            label = "Script context",
            feel = FeelMode.required,
            description = "The context that is available to the script")
        Map<String, Object> context) {

  @JsonTypeInfo(use = Id.NAME, property = "type")
  @JsonSubTypes({
    @JsonSubTypes.Type(value = Embedded.class, name = "embedded"),
    @JsonSubTypes.Type(value = Resource.class, name = "resource")
  })
  public sealed interface Type {
    record Embedded(
        @TemplateProperty(
                label = "Script",
                description = "The script to be executed",
                type = PropertyType.Text)
            @NotNull String embedded,
        @TemplateProperty(
                label = "Script Language",
                description =
                    "The language the script uses. By default, the ones available are: javascript, groovy, kotlin, mustache")
            @NotNull String language)
        implements Type {}

    record Resource(
        @TemplateProperty(
                label = "Script resource",
                description =
                    "The resource that should be executed. Should be prefixed with 'classpath:' for a classpath resource, 'file:' for a file system resource. If none of these prefixes matches, it will attempt to load the provided resource as URL.")
            @NotNull String resource)
        implements Type {}
  }
}
