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
package com.anyilanxin.connector.runtime.core.inbound;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.ObjectMapper;
import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.connector.api.inbound.InboundConnectorContext;
import com.anyilanxin.connector.api.inbound.InboundConnectorExecutable;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.runtime.core.inbound.activitylog.ActivityLogRegistry;
import com.anyilanxin.connector.runtime.core.inbound.correlation.InboundCorrelationHandler;
import com.anyilanxin.connector.runtime.core.inbound.details.InboundConnectorDetails.ValidInboundConnectorDetails;
import com.anyilanxin.connector.runtime.core.secret.SecretProviderAggregator;
import java.util.function.Consumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DefaultInboundConnectorContextFactoryTest {

  @Mock private ObjectMapper objectMapper;
  @Mock private InboundCorrelationHandler correlationHandler;
  @Mock private SecretProviderAggregator secretProviderAggregator;
  @Mock private ValidationProvider validationProvider;
  @Mock private Consumer<Throwable> cancellationCallback;
  @Mock private ValidInboundConnectorDetails newConnector;
  @Mock private OrchengClient client;
  private DefaultInboundConnectorContextFactory factory;
  private final ActivityLogRegistry activityLogRegistry = new ActivityLogRegistry();

  @BeforeEach
  void setUp() {
    factory =
        new DefaultInboundConnectorContextFactory(
            objectMapper, correlationHandler, secretProviderAggregator, validationProvider, client);
  }

  @Test
  void shouldCreateInboundConnectorContext() {
    InboundConnectorContext result =
        factory.createContext(newConnector, cancellationCallback, activityLogRegistry);

    assertThat(result).isExactlyInstanceOf(InboundConnectorContextImpl.class);
  }
}
