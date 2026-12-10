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
package com.anyilanxin.connector.feel.jackson;

import com.anyilanxin.connector.feel.FeelExpressionEvaluator;
import java.util.function.Supplier;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.ObjectReader;

/**
 * Shortcut builder-like API for configuring {@link ObjectMapper} instances to contain a Expression
 * context used for evaluating Expression expressions via {@link
 * com.anyilanxin.connector.feel.jackson.JacksonModuleFeelFunction}
 */
public class FeelContextAwareObjectReader {

  /**
   * Attribute name that is used to pass the Expression context supplier object to the deserializer
   */
  public static final String FEEL_CONTEXT_ATTRIBUTE = "FEEL_CONTEXT";

  /**
   * Attribute name used to inject a {@link FeelExpressionEvaluator} that overrides the evaluator
   * baked into the deserializer for the scope of a single {@link ObjectReader} call.
   */
  public static final String FEEL_EVALUATOR_ATTRIBUTE = "FEEL_EVALUATOR";

  private final ObjectMapper mapper;

  private FeelContextAwareObjectReader(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  public static FeelContextAwareObjectReader of(ObjectMapper mapper) {
    return new FeelContextAwareObjectReader(mapper);
  }

  /**
   * Creates a new {@link ObjectMapper} that contains the given Expression context supplier. This
   * allows to resolve the Expression context dynamically during deserialization.
   */
  public ObjectReader withContextSupplier(Supplier<?> supplier) {
    return mapper.reader().withAttribute(FEEL_CONTEXT_ATTRIBUTE, supplier);
  }

  /**
   * Creates a new {@link ObjectMapper} that contains the given Expression context object. This is
   * useful when the Expression context is static and can be resolved during object reader creation,
   * or in tests.
   */
  public ObjectReader withStaticContext(Object context) {
    Supplier<?> supplier = () -> context;
    return withContextSupplier(supplier);
  }

  /**
   * Returns a new {@link ObjectReader} carrying the given Expression expression evaluator as an
   * attribute. The {@code AbstractFeelDeserializer} picks it up and uses it instead of the
   * evaluator baked in at module-registration time. Jackson's {@link ObjectReader#withAttribute}
   * returns a new reader with the attribute added, so callers can chain with other {@code
   * withAttribute}/{@code withContextSupplier} calls.
   */
  public ObjectReader withEvaluator(FeelExpressionEvaluator evaluator) {
    return mapper.reader().withAttribute(FEEL_EVALUATOR_ATTRIBUTE, evaluator);
  }
}
