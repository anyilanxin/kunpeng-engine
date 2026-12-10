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

import com.anyilanxin.connector.runtime.metrics.OutboundConnectorMetrics;
import com.anyilanxin.connector.runtime.outbound.controller.OutboundConnectorResponse;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.core.type.TypeReference;

public class ReducerRegistry {
  private final Map<Type, Reducer<?>> reducers;

  public ReducerRegistry() {
    reducers = new HashMap<>();
    reducers.put(
        new TypeReference<List<OutboundConnectorResponse>>() {}.getType(),
        Reducers.mergeListsReducer());
    reducers.put(
        new TypeReference<List<OutboundConnectorMetrics>>() {}.getType(),
        Reducers.mergeListsReducer());
  }

  @SuppressWarnings("unchecked")
  public <T> Reducer<T> getReducer(TypeReference<T> typeRef) {
    Reducer<?> reducer = reducers.get(typeRef.getType());
    if (reducer == null) {
      throw new IllegalArgumentException(
          "No reducer found for type: " + typeRef.getType() + ". Did you register it?");
    }
    return (Reducer<T>) reducer;
  }
}
