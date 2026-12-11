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
package com.anyilanxin.connector.runtime.instances;

import com.anyilanxin.connector.runtime.instances.service.DefaultInstanceForwardingService;
import com.anyilanxin.connector.runtime.instances.service.ForwardingInstanceForwardingRouter;
import com.anyilanxin.connector.runtime.instances.service.InstanceForwardingRouter;
import com.anyilanxin.connector.runtime.instances.service.InstanceForwardingService;
import com.anyilanxin.connector.runtime.instances.service.LocalInstanceForwardingRouter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class InstanceForwardingConfiguration {

  @Value("${server.port:8080}")
  private int appPort;

  @Value("${orcheng.connector.headless.serviceurl:}")
  private String headlessServiceUrl;

  @Value("${orcheng.connector.hostname:${HOSTNAME:localhost}}")
  private String hostname;

  @Bean
  @ConditionalOnProperty(name = "orcheng.connector.headless.serviceurl")
  @ConditionalOnMissingBean
  public InstanceForwardingService instanceForwardingService(ObjectMapper objectMapper) {
    return new DefaultInstanceForwardingService(
        appPort, headlessServiceUrl, hostname, objectMapper);
  }

  @Bean
  @ConditionalOnBean(InstanceForwardingService.class)
  @ConditionalOnMissingBean(InstanceForwardingRouter.class)
  public InstanceForwardingRouter forwardingInstanceForwardingRouter(
      InstanceForwardingService instanceForwardingService) {
    return new ForwardingInstanceForwardingRouter(instanceForwardingService);
  }

  @Bean
  @ConditionalOnMissingBean(InstanceForwardingRouter.class)
  public InstanceForwardingRouter localInstanceForwardingRouter() {
    return new LocalInstanceForwardingRouter();
  }
}
