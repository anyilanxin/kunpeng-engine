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
package com.anyilanxin.connector.filewatch.inbound;

import com.anyilanxin.connector.api.annotation.InboundConnector;
import com.anyilanxin.connector.api.inbound.CorrelationRequest;
import com.anyilanxin.connector.api.inbound.InboundConnectorContext;
import com.anyilanxin.connector.api.inbound.InboundConnectorExecutable;
import com.anyilanxin.connector.filewatch.FileWatchEvent;
import com.anyilanxin.connector.filewatch.FileWatchProperties;
import com.anyilanxin.connector.filewatch.subscription.WatchServiceSubscription;
import com.anyilanxin.connector.filewatch.subscription.WatchServiceSubscriptionEvent;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate.ConnectorElementType;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate.PropertyGroup;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@InboundConnector(
    name = "WATCHSERVICEINBOUNDCONNECTOR",
    type = "com.anyilanxin.connector:watchserviceinbound:1")
@ElementTemplate(
    id = "com.anyilanxin.connector:watch-service",
    name = "File Watch Inbound Connector",
    description = "Listen for Create, Modify, and Delete file events",
    version = 1,
    inputDataClass = FileWatchProperties.FileWatchPropertiesWrapper.class,
    icon = "icon.svg",
    propertyGroups = {
      @PropertyGroup(id = "config", label = "Connector Configuration"),
    },
    elementTypes = {
      @ConnectorElementType(
          appliesTo = BpmnType.START_EVENT,
          elementType = BpmnType.START_EVENT,
          templateIdOverride = "com.anyilanxin.connector:watch-service-start",
          templateNameOverride = "File Watch Inbound Connector"),
      @ConnectorElementType(
          appliesTo = {BpmnType.INTERMEDIATE_CATCH_EVENT, BpmnType.INTERMEDIATE_THROW_EVENT},
          elementType = BpmnType.INTERMEDIATE_CATCH_EVENT,
          templateIdOverride = "com.anyilanxin.connector:watch-service-intermediate",
          templateNameOverride = "File Watch Intermediate Connector")
    })
public class FileWatchInboundFunction implements InboundConnectorExecutable {

  private WatchServiceSubscription subscription;
  private InboundConnectorContext connectorContext;
  private ExecutorService executorService;
  public CompletableFuture<?> future;

  @Override
  public void activate(InboundConnectorContext connectorContext) {
    FileWatchProperties props =
        connectorContext
            .bindProperties(FileWatchProperties.FileWatchPropertiesWrapper.class)
            .inbound();
    this.connectorContext = connectorContext;
    this.executorService = Executors.newSingleThreadExecutor();

    this.future =
        CompletableFuture.runAsync(
            () -> {
              new WatchServiceSubscription(
                  props.eventToMonitor(),
                  props.directory(),
                  props.pollingInterval(),
                  this::onEvent);
            },
            this.executorService);
  }

  @Override
  public void deactivate() {
    subscription.stop();
  }

  private void onEvent(WatchServiceSubscriptionEvent rawEvent) {
    FileWatchEvent connectorEvent = new FileWatchEvent(rawEvent);
    connectorContext.correlate(CorrelationRequest.builder().variables(connectorEvent).build());
  }
}
