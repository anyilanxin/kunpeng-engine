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
package com.anyilanxin.connector.runtime.secret;

import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.connector.runtime.app.TestConnectorRuntimeApplication;
import com.anyilanxin.connector.runtime.core.secret.SecretProviderAggregator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(
    classes = {TestConnectorRuntimeApplication.class},
    properties = {"kunpeng.connector.secretprovider.environment.enabled=false"})
public class SPISecretProviderTest {

  @Autowired SecretProviderAggregator secretProviderAggregator;

  @Test
  void secretProviderIsLoadedFromServiceLoader() {
    // given only the SPI secret provider is defined and no spring beans secret providers
    // then it should be discovered
    assertThat(secretProviderAggregator.getSecretProviders().size()).isEqualTo(1);
    assertThat(secretProviderAggregator.getSecret("SPI", null)).isEqualTo("SPI");
  }
}
