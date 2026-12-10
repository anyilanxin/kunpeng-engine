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
package com.anyilanxin.connector.generator.dsl;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import java.util.List;

/**
 * Intermediate step node grouping a set of nested steps. Emitted by {@code StepTreeWalker} for
 * every intermediate level of the discriminator/sealed-type hierarchy.
 */
@JsonInclude(Include.NON_NULL)
public record GroupStep(String name, String description, List<Step> steps) implements Step {

  public GroupStep {
    if (name == null || name.isBlank()) {
      throw new IllegalArgumentException("GroupStep name must be non-blank");
    }
    if (steps == null || steps.isEmpty()) {
      throw new IllegalArgumentException(
          "GroupStep \"" + name + "\" must have a non-empty nested steps list");
    }
  }
}
