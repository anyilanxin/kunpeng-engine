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
package com.anyilanxin.connector.runtime.core.outbound;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import tools.jackson.databind.ObjectMapper;
import com.anyilanxin.kunpeng.client.command.job.ActivatedJob;
import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.error.ConnectorInputException;
import com.anyilanxin.connector.api.error.ConnectorRetryException;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.runtime.core.ConnectorConfigurationUtil;
import com.anyilanxin.connector.runtime.core.NoOpSecretProvider;
import com.anyilanxin.connector.runtime.core.TestObjectMapperSupplier;
import com.anyilanxin.connector.runtime.core.outbound.operation.ConnectorOperations;
import com.anyilanxin.connector.runtime.core.outbound.operation.OutboundConnectorOperationFunction;
import com.anyilanxin.connector.runtime.core.secret.SecretFilter;
import com.anyilanxin.connector.validation.impl.DefaultValidationProvider;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

public class AnnotatedOperationTests {

  ValidationProvider validationProvider = new DefaultValidationProvider();
  ObjectMapper objectMapper = TestObjectMapperSupplier.INSTANCE;
  AnnotatedOperationConnector connector = new AnnotatedOperationConnector();
  ConnectorOperations connectorOperations =
      ConnectorOperations.from(connector, objectMapper, validationProvider);
  OutboundConnectorOperationFunction invoker =
      new OutboundConnectorOperationFunction(connectorOperations);

  String json =
      """
        {
          "myStringParam": "World",
          "myObjectParam": {"name": "Test", "value": 42}
        }
      """;

  @Test
  public void shouldInvokeAnnotatedOperation() throws Exception {
    var result = invoker.execute(createMockContext(json, "myOperation"));
    assert "Hello, World!".equals(result);
  }

  @Test
  public void shouldInvokeAnnotatedOperation2() throws Exception {
    var result = invoker.execute(createMockContext(json, "myOperation2"));
    assertNotNull(result);
  }

  @Test
  public void shouldThrowExceptionForMissingRequiredVar() {
    assertThrows(
        ConnectorInputException.class,
        () -> {
          invoker.execute(createMockContext("{}", "myOperation"));
        });
  }

  @Test
  public void shouldFailValidation() {
    assertThrows(
        ConnectorInputException.class,
        () -> invoker.execute(createMockContext("{}", "myOperation3")));
  }

  @Test
  public void testHeaderVariableResolution() {
    var result =
        invoker.execute(createMockContext(json, "myOperation4", Map.of("myHeader", "myValue")));
    assert "myValue".equals(result);
  }

  @Test
  public void testHeaderVariableResolutionWithComplexType() {
    var result =
        invoker.execute(
            createMockContext("{\"x\": 10}", "myOperation5", Map.of("myFeelFunction", "=x+2")));
    assertEquals(12, result);
  }

  @Test
  public void shouldThrowExceptionForMissingRequiredHeader() {
    assertThrows(
        ConnectorInputException.class,
        () -> {
          invoker.execute(createMockContext("{}", "myOperation4"));
        });
  }

  @Test
  public void testJobActivationVariable() {
    var variables =
        Arrays.stream(
                ConnectorConfigurationUtil.getInputVariables(
                    AnnotatedOperationConnector.class,
                    AnnotatedOperationConnector.class.getAnnotation(OutboundConnector.class)))
            .toList();
    Assertions.assertThatCollection(variables)
        .containsExactlyInAnyOrder(
            "myStringParam",
            "myObjectParam",
            "nullObjectParam",
            "name",
            "value",
            "validatingName",
            "spans");
  }

  @Test
  public void shouldThrowRetryException() {
    assertThrows(
        ConnectorRetryException.class,
        () -> {
          invoker.execute(createMockContext("{}", "myOperation6"));
        });
  }

  JobHandlerContext createMockContext(String json, String operation) {
    return this.createMockContext(json, operation, null);
  }

  JobHandlerContext createMockContext(String json, String operation, Map<String, String> headers) {
    return this.createMockContext(json, operation, headers, objectMapper);
  }

  JobHandlerContext createMockContext(
      String json,
      String operation,
      Map<String, String> headers,
      ObjectMapper contextObjectMapper) {
    var activatedJob = mock(ActivatedJob.class);
    var operationHeader = Map.of("operation", operation);
    Map<String, String> customHeaders;
    if (headers == null) {
      customHeaders = operationHeader;
    } else {
      customHeaders = new HashMap<>(headers);
      customHeaders.putAll(operationHeader);
    }
    when(activatedJob.getCustomHeaders()).thenReturn(customHeaders);
    when(activatedJob.getVariables()).thenReturn(json);
    return new JobHandlerContext(
        activatedJob,
        new NoOpSecretProvider(),
        validationProvider,
        contextObjectMapper,
        SecretFilter.allowAll());
  }

  @Test
  public void shouldDeserializeGenericListVariable() {
    var json =
        """
          {
            "spans": [
              {"start": 1, "end": 3},
              {"start": 5, "end": 7}
            ]
          }
        """;

    var result = invoker.execute(createMockContext(json, "myOperation7"));

    assertEquals(6, result);
  }

  /**
   * #6961: {@link com.anyilanxin.connector.runtime.core.outbound.operation.OperationInvoker} must use
   * the {@link ObjectMapper} carried by the runtime {@link JobHandlerContext} (the correct
   * per-physical-tenant mapper) rather than the mapper captured once when the operation-based
   * connector was registered — otherwise a connector registered against one tenant's mapper would
   * silently use that tenant's {@code DocumentFactory}/settings for every other tenant's jobs.
   * These tests use deliberately mismatched mappers — a strict, bare {@link ObjectMapper} at
   * registration time that would fail on this operation's input, and the fully-configured {@link
   * TestObjectMapperSupplier#INSTANCE} on the context — so they only pass if the context's mapper
   * is actually the one used.
   */
  @Test
  public void shouldUseContextObjectMapper_notRegistrationTimeMapper_forVariableResolution() {
    var strictRegistrationMapper = new ObjectMapper();
    var mismatchedInvoker =
        new OutboundConnectorOperationFunction(
            ConnectorOperations.from(connector, strictRegistrationMapper, validationProvider));

    // myOperation's unnamed `nestedObjectWithoutName` @Variable parameter deserializes the whole
    // JSON root document, which has additional unrelated properties (myStringParam, myObjectParam)
    // that strictRegistrationMapper would reject (FAIL_ON_UNKNOWN_PROPERTIES enabled by default),
    // but TestObjectMapperSupplier.INSTANCE (used here as the context's mapper) tolerates.
    var result =
        mismatchedInvoker.execute(
            createMockContext(json, "myOperation", null, TestObjectMapperSupplier.INSTANCE));

    assertEquals("Hello, World!", result);
  }

  @Test
  public void shouldUseContextObjectMapper_notRegistrationTimeMapper_forHeaderResolution() {
    // a bare ObjectMapper has no Expression support, so it cannot convert the "=x+2" header string into
    // the Function<Map<String, Integer>, Integer> parameter type that myOperation5 expects.
    var registrationMapperWithoutFeelSupport = new ObjectMapper();
    var mismatchedInvoker =
        new OutboundConnectorOperationFunction(
            ConnectorOperations.from(
                connector, registrationMapperWithoutFeelSupport, validationProvider));

    var result =
        mismatchedInvoker.execute(
            createMockContext(
                "{\"x\": 10}",
                "myOperation5",
                Map.of("myFeelFunction", "=x+2"),
                TestObjectMapperSupplier.INSTANCE));

    assertEquals(12, result);
  }
}
