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
package com.anyilanxin.connector.filewatch;

import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty.PropertyType;

/** Configuration properties for inbound Connector */
public record FileWatchProperties(
    @TemplateProperty(
            id = "eventToMonitor",
            label = "Event to monitor",
            description = "Select type of file event to monitor",
            group = "config",
            type = PropertyType.Dropdown,
            choices = {
              @TemplateProperty.DropdownPropertyChoice(label = "Create", value = "ENTRY_CREATE"),
              @TemplateProperty.DropdownPropertyChoice(label = "Modify", value = "ENTRY_MODIFY"),
              @TemplateProperty.DropdownPropertyChoice(label = "Delete", value = "ENTRY_DELETE")
            })
        String eventToMonitor,
    @TemplateProperty(
            id = "directory",
            label = "Directory to monitor",
            description = "Directory to monitor for file events",
            group = "config",
            feel = FeelMode.optional)
        String directory,
    @TemplateProperty(
            id = "pollingInterval",
            label = "Polling interval in seconds",
            description = "Long polling interval",
            group = "config",
            feel = FeelMode.optional)
        String pollingInterval) {

  /** Binds the {@code inbound.*} element properties to {@link FileWatchProperties}. */
  public record FileWatchPropertiesWrapper(FileWatchProperties inbound) {}
}
