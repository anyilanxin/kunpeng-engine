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
package com.anyilanxin.connector.emailwatch;

import com.anyilanxin.connector.generator.java.annotation.FeelMode;
import com.anyilanxin.connector.generator.java.annotation.TemplateProperty;
import jakarta.validation.constraints.NotBlank;

/** Configuration properties for inbound Connector */
public record EmailWatchProperties(
    @TemplateProperty(id = "username", label = "Username", group = "auth", feel = FeelMode.optional)
        @NotBlank String username,
    @TemplateProperty(id = "password", label = "Password", group = "auth", feel = FeelMode.optional)
        @NotBlank String password,
    @TemplateProperty(
            id = "url",
            label = "IMAP protocol host URL",
            description = "URL to IMAP protocol email server",
            group = "config",
            feel = FeelMode.optional)
        @NotBlank String url,
    @TemplateProperty(
            id = "port",
            label = "Port",
            description = "Port used by IMAP protocol email server",
            group = "config",
            feel = FeelMode.optional)
        @NotBlank String port,
    @TemplateProperty(
            id = "timeout",
            label = "Connection timeout",
            description = "Connection timeout in milliseconds",
            group = "config",
            feel = FeelMode.optional)
        @NotBlank String timeout,
    @TemplateProperty(
            id = "folder",
            label = "Folder",
            description = "Folder to monitor, typically INBOX",
            group = "config",
            feel = FeelMode.optional)
        @NotBlank String folder,
    @TemplateProperty(
            id = "pollingInterval",
            label = "Polling interval",
            description = "Long polling interval, in seconds",
            group = "config",
            feel = FeelMode.optional)
        @NotBlank String pollingInterval) {

  /** Binds the {@code inbound.*} element properties to {@link EmailWatchProperties}. */
  public record EmailWatchPropertiesWrapper(EmailWatchProperties inbound) {}
}
