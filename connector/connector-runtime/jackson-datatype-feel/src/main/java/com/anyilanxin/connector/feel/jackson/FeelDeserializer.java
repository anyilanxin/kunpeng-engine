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
import com.anyilanxin.connector.feel.LocalFeelExpressionEvaluator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.BeanProperty;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.type.TypeFactory;

/**
 * A Jackson deserializer for Expression expressions. It can be used to deserialize a string that
 * contains a Expression expression, e.g. in inbound connector properties. NB: for outbound
 * connectors, Expression expressions in connector variables are evaluated by Zeebe, so this
 * deserializer is not needed.
 */
public class FeelDeserializer extends AbstractFeelDeserializer<Object> {

  private final JavaType outputType;
  private static final FeelExpressionEvaluator FALLBACK_EVALUATOR =
      new LocalFeelExpressionEvaluator();

  /**
   * Default constructor for use with @JsonDeserialize annotations. Uses local Expression engine.
   */
  public FeelDeserializer() {
    this(FALLBACK_EVALUATOR, TypeFactory.unknownType());
  }

  /**
   * Constructor with custom evaluator.
   *
   * @param evaluator the Expression expression evaluator to use
   */
  public FeelDeserializer(FeelExpressionEvaluator evaluator) {
    this(evaluator, TypeFactory.unknownType());
  }

  protected FeelDeserializer(FeelExpressionEvaluator evaluator, JavaType outputType) {
    super(evaluator, true);
    this.outputType = outputType;
  }

  @Override
  protected Object doDeserialize(
      JsonNode node, JsonNode feelContext, DeserializationContext jacksonCtx) {

    if (node.isTextual() && isFeelExpression(node.textValue())) {
      return evaluateFeelExpression(jacksonCtx, node.textValue(), outputType, feelContext);
    }

    if (node.isTextual()) {
      String textValue = node.textValue();
      if (outputType.isCollectionLikeType()
          && outputType.hasContentType()
          && !textValue.trim().startsWith("[")) {
        // Support legacy list like formats like: a,b,c | 1,2,3
        return handleListLikeFormat(textValue);
      } else if (outputType.isJavaLangObject()
          && ((textValue.startsWith("\"") && textValue.endsWith("\""))
              || (textValue.startsWith("'") && textValue.endsWith("'")))) {
        return handleNormalJsonNode(node, jacksonCtx);
      } else {
        try {
          // check if this string contains a JSON object/array/etc inside (i.e. it's not just a
          // string)
          JsonNode jsonNode = BLANK_OBJECT_MAPPER.readTree(textValue);
          if (jsonNode != null && !jsonNode.isNull() && !jsonNode.isMissingNode()) {
            return handleNormalJsonNode(jsonNode, jacksonCtx);
          }
        } catch (JacksonException e) {
          // ignore, this is just a string, we will take care of it below
        }
      }
    }
    return handleNormalJsonNode(node, jacksonCtx);
  }

  protected Object handleNormalJsonNode(JsonNode node, DeserializationContext context) {

    if (node == null || node.isNull()) {
      return null;
    }
    if (outputType.getRawClass() == String.class && node.isObject()) {
      return BLANK_OBJECT_MAPPER.writeValueAsString(node);
    }
    return context.readTreeAsValue(node, outputType);
  }

  protected Object handleListLikeFormat(String textValue) {
    if (outputType.getContentType().hasRawClass(Long.class)) {
      return convertStringToListOfLongs(textValue);
    } else if (outputType.getContentType().hasRawClass(Integer.class)) {
      return convertStringToListOfIntegers(textValue);
    } else if (outputType.getContentType().hasRawClass(String.class)) {
      return convertStringToListOfStrings(textValue);
    } else {
      throw new IllegalArgumentException("Unsupported output type: " + outputType);
    }
  }

  private static List<Long> convertStringToListOfLongs(String string) {
    var value = string.trim();
    if (value.isBlank()) {
      return new ArrayList<>();
    }
    return Arrays.stream(string.split(","))
        .map(s -> Long.parseLong(s.trim()))
        .collect(Collectors.toList());
  }

  private static List<Integer> convertStringToListOfIntegers(String string) {
    var value = string.trim();
    if (value.isBlank()) {
      return new ArrayList<>();
    }
    return Arrays.stream(string.split(","))
        .map(s -> Integer.parseInt(s.trim()))
        .collect(Collectors.toList());
  }

  private static List<String> convertStringToListOfStrings(String string) {
    var value = string.trim();
    if (value.isBlank()) {
      return new ArrayList<>();
    }
    return Arrays.stream(string.split(",")).map(String::trim).collect(Collectors.toList());
  }

  @Override
  public ValueDeserializer<?> createContextual(DeserializationContext ctxt, BeanProperty property) {
    return new FeelDeserializer(evaluator, property.getType());
  }
}
