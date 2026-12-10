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
package com.anyilanxin.connector.runtime.instances.reducer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import tools.jackson.core.type.TypeReference;
import com.anyilanxin.connector.runtime.metrics.OutboundConnectorMetrics;
import com.anyilanxin.connector.runtime.outbound.controller.OutboundConnectorResponse;
import java.util.List;
import org.junit.jupiter.api.Test;

public class ReducerRegistryTest {
  private final ReducerRegistry reducerRegistry = new ReducerRegistry();

  @Test
  public void shouldReturnReducer_forOutboundConnectorResponseList() {
    // given
    var targetClass = new TypeReference<List<OutboundConnectorResponse>>() {};

    // when
    var reducer = reducerRegistry.getReducer(targetClass);

    // then
    assertThat(reducer).isNotNull();
  }

  @Test
  public void shouldReturnReducer_forOutboundConnectorMetricsList() {
    var reducer =
        reducerRegistry.getReducer(new TypeReference<List<OutboundConnectorMetrics>>() {});
    assertThat(reducer).isNotNull();
  }

  @Test
  public void shouldThrow_forUnregisteredType() {
    var targetClass = new TypeReference<List<String>>() {};

    assertThatThrownBy(() -> reducerRegistry.getReducer(targetClass))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("No reducer found");
  }
}
