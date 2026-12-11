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
package com.anyilanxin.connector.emailwatch.inbound;

import com.anyilanxin.connector.api.annotation.InboundConnector;
import com.anyilanxin.connector.api.inbound.InboundConnectorContext;
import com.anyilanxin.connector.api.inbound.InboundConnectorExecutable;
import com.anyilanxin.connector.emailwatch.EmailWatchEvent;
import com.anyilanxin.connector.emailwatch.EmailWatchProperties;
import com.anyilanxin.connector.emailwatch.subscription.EmailWatchServiceSubscription;
import com.anyilanxin.connector.emailwatch.subscription.EmailWatchServiceSubscriptionEvent;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate.ConnectorElementType;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate.PropertyGroup;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@InboundConnector(
    name = "EMAILWATCHINBOUNDCONNECTOR",
    type = "com.anyilanxin.connector:emailwatchserviceinbound:1")
@ElementTemplate(
    id = "com.anyilanxin.connector:email-watch-service",
    name = "Email Watch Inbound Connector",
    description = "Listen for new emails to start a process",
    version = 1,
    inputDataClass = EmailWatchProperties.EmailWatchPropertiesWrapper.class,
    icon = "icon.svg",
    propertyGroups = {
      @PropertyGroup(id = "auth", label = "Authentication"),
      @PropertyGroup(id = "config", label = "Email server configuration")
    },
    elementTypes = {
      @ConnectorElementType(
          appliesTo = BpmnType.START_EVENT,
          elementType = BpmnType.START_EVENT,
          templateIdOverride = "com.anyilanxin.connector:email-watch-service-start",
          templateNameOverride = "Email Watch Inbound Connector"),
      @ConnectorElementType(
          appliesTo = {BpmnType.INTERMEDIATE_CATCH_EVENT, BpmnType.INTERMEDIATE_THROW_EVENT},
          elementType = BpmnType.INTERMEDIATE_CATCH_EVENT,
          templateIdOverride = "com.anyilanxin.connector:email-watch-service-intermediate",
          templateNameOverride = "Email Watch Intermediate Connector")
    })
public class EmailWatchInboundFunction implements InboundConnectorExecutable {

  private EmailWatchServiceSubscription subscription;
  private InboundConnectorContext connectorContext;
  private ExecutorService executorService;
  public CompletableFuture<?> future;

  @Override
  public void activate(InboundConnectorContext connectorContext) {
    EmailWatchProperties props =
        connectorContext
            .bindProperties(EmailWatchProperties.EmailWatchPropertiesWrapper.class)
            .inbound();
    this.connectorContext = connectorContext;
    this.executorService = Executors.newSingleThreadExecutor();

    this.future =
        CompletableFuture.runAsync(
            () -> {
              new EmailWatchServiceSubscription(
                  props.username(),
                  props.password(),
                  props.url(),
                  props.port(),
                  props.timeout(),
                  props.folder(),
                  props.pollingInterval(),
                  this::onEvent);
            },
            this.executorService);
  }

  @Override
  public void deactivate() {
    subscription.stop();
  }

  private void onEvent(EmailWatchServiceSubscriptionEvent rawEvent) {
    EmailWatchEvent connectorEvent = new EmailWatchEvent(rawEvent);
    connectorContext.correlateWithResult(connectorEvent);
  }
}
