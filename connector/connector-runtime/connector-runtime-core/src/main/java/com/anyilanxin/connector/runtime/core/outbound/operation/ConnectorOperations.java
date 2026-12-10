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
package com.anyilanxin.connector.runtime.core.outbound.operation;

import static com.anyilanxin.connector.util.reflection.ReflectionUtil.*;

import com.anyilanxin.connector.api.annotation.Header;
import com.anyilanxin.connector.api.annotation.Operation;
import com.anyilanxin.connector.api.annotation.Variable;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.runtime.core.outbound.operation.ParameterDescriptor.Context;
import com.anyilanxin.connector.util.reflection.ReflectionUtil.MethodWithAnnotation;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.ObjectMapper;

public record ConnectorOperations(Object connector, Map<String, OperationInvoker> operations) {

  public static ConnectorOperations from(
      Object connector, ObjectMapper objectMapper, ValidationProvider validationProvider) {
    Map<String, OperationInvoker> operations =
        getMethodsAnnotatedWith(connector.getClass(), Operation.class).stream()
            .map(MethodWithAnnotation::method)
            .map(method -> new OperationInvoker(objectMapper, validationProvider, map(method)))
            .collect(Collectors.toMap(invoker -> invoker.getDescriptor().id(), invoker -> invoker));
    if (operations.isEmpty()) {
      throw new IllegalArgumentException(
          "Connector class "
              + connector.getClass().getName()
              + " does not have any methods annotated with @Operation");
    }
    return new ConnectorOperations(connector, operations);
  }

  private static OperationDescriptor map(Method method) {
    Operation operationAnnotation = method.getAnnotation(Operation.class);
    String operationId = operationAnnotation.id();
    if (operationId == null || operationId.isEmpty()) {
      throw new IllegalArgumentException(
          "Operation method "
              + method.getName()
              + " must have a non-empty id specified in the @Operation annotation");
    }
    List<ParameterDescriptor> parameters =
        Arrays.stream(method.getParameters()).map(ConnectorOperations::map).toList();
    return new OperationDescriptor(operationId, method, parameters);
  }

  private static ParameterDescriptor map(Parameter parameter) {
    if (parameter.isAnnotationPresent(Variable.class)) {
      Variable variableAnnotation = parameter.getAnnotation(Variable.class);
      return new ParameterDescriptor.Variable<>(
          getVariableName(variableAnnotation),
          parameter.getParameterizedType(),
          variableAnnotation.required());
    } else if (parameter.getType().equals(OutboundConnectorContext.class)) {
      return new Context();
    } else if (parameter.isAnnotationPresent(Header.class)) {
      Header headerAnnotation = parameter.getAnnotation(Header.class);
      return new ParameterDescriptor.Header<>(
          getHeaderName(headerAnnotation), parameter.getType(), headerAnnotation.required());
    } else {
      throw new IllegalArgumentException("Unsupported parameter type: " + parameter.getType());
    }
  }
}
