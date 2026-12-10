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
package com.anyilanxin.connector.runtime.outbound;

import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.connector.runtime.app.TestConnectorRuntimeApplication;
import com.anyilanxin.connector.runtime.app.TestSpringBasedOutboundConnector;
import com.anyilanxin.connector.runtime.core.outbound.OutboundConnectorFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    classes = {TestConnectorRuntimeApplication.class, TestSpringBasedOutboundConnector.class})
public class SpringBasedOutboundConnectorTest {

  @Autowired OutboundConnectorFactory outboundConnectorFactory;

  @Autowired TestSpringBasedOutboundConnector connector;

  @Test
  void springBasedConnectorPresent() throws Exception {
    var connectorConfig =
        outboundConnectorFactory.getActiveConfigurations().stream()
            .filter(c -> c.name().equals("TEST_SPRING"))
            .findFirst()
            .get();
    assertThat(connectorConfig).isNotNull();
    var connectorFromFactory = outboundConnectorFactory.getInstance(connectorConfig.type());
    // #6961: the factory now creates a fresh, autowired instance per call (via
    // AutowireCapableBeanFactory#createBean) rather than resolving the container-managed
    // singleton bean, so isolation does not depend on connector authors opting into prototype
    // scope. The autowired dependency (Environment) is still correctly injected though, as
    // verified by the successful execute() call below.
    assertThat(connectorFromFactory).isInstanceOf(TestSpringBasedOutboundConnector.class);
    assertThat(connectorFromFactory).isNotSameAs(connector);
    var result = connectorFromFactory.execute(null);
    assertThat(result).isNotNull();
  }
}
