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

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import com.anyilanxin.connector.api.error.ConnectorInputException;
import com.anyilanxin.connector.api.secret.SecretContext;
import com.anyilanxin.connector.api.secret.SecretProvider;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.runtime.core.secret.SecretFilter;
import com.anyilanxin.connector.runtime.core.testutil.classexample.TestClass;
import com.anyilanxin.connector.runtime.core.testutil.classexample.TestClassString;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JobHandlerContextTest {

  @Mock private ActivatedJob activatedJob;
  @Mock private SecretProvider secretProvider;
  @Mock private ValidationProvider validationProvider;

  // Jackson 3 no longer fails on unknown properties by default; these tests rely on strict
  // binding to exercise JobHandlerContext's error formatting
  private final ObjectMapper objectMapper =
      JsonMapper.builder().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES).build();
  private JobHandlerContext jobHandlerContext;

  @BeforeEach
  void setUp() {
    jobHandlerContext =
        new JobHandlerContext(
            activatedJob, secretProvider, validationProvider, objectMapper, SecretFilter.allowAll());
  }

  @Test
  void getVariables() {
    when(activatedJob.getVariables()).thenReturn("{}");
    jobHandlerContext.getJobContext().getVariables();
    verify(activatedJob).getVariables();
  }

  @Test
  void bindVariables_success() {
    String json = "{ \"integer\": 3}";
    when(activatedJob.getVariables()).thenReturn(json);
    assertThat(jobHandlerContext.bindVariables(TestClass.class).integer).isEqualTo(3);
  }

  @Test
  void bindVariables_failedSecretAreBounded() {
    String json = "{ \"integer\": \"{{secrets.FOO}}\"";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("secret");
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));
    assertThat(thrown.getMessage())
        .isEqualTo("Json object contains an invalid field: integer. It Must be `Integer`");
  }

  @Test
  void bindVariables_successSecretAreBounded() {
    String json = "{ \"integer\": {{secrets.FOO}} }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("1");
    assertThat(jobHandlerContext.bindVariables(TestClass.class).integer).isEqualTo(1);
  }

  @Test
  void bindVariables_secretContextCarriesTheJobsTenantAndProcess() {
    when(activatedJob.getVariables()).thenReturn("{ \"integer\": {{secrets.FOO}} }");
    when(activatedJob.getTenantId()).thenReturn("my-tenant");
    when(activatedJob.getProcessDefinitionKey()).thenReturn("my-process");
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("1");

    jobHandlerContext.bindVariables(TestClass.class);

    var secretContext = ArgumentCaptor.forClass(SecretContext.class);
    verify(secretProvider).getSecret(eq("FOO"), secretContext.capture());
    assertThat(secretContext.getValue())
        .isEqualTo(new SecretContext("my-tenant", "my-process", null));
  }

  @Test
  void bindVariables_successJsonSecretAreEscaped() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("{\"key\": \"secret\"}");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("{\"key\": \"secret\"}");
  }

  @Test
  void bindVariables_successJsonSecretAreEscapedAndCarriageReturnEscaped() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("{\"key\": \n\"secret\"}");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("{\"key\": \n\"secret\"}");
  }

  @Test
  void bindVariables_successJsonSecretAreEscapedAndNullByteRemoved() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("{\"key\": \"sec\0ret\"}");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("{\"key\": \"sec\0ret\"}");
  }

  @Test
  void bindVariables_secretIsNotAvailable() {
    String json = "{ \"integer\": {{secrets.FOO2}} }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO2"), any())).thenReturn(null);
    assertThrows(
        ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));
  }

  @Test
  void bindVariables_successStringSecretAreEscapedAndCarriageReturnEscaped() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("Hello \n World");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("Hello \n World");
  }

  @Test
  void bindVariables_successStringSecretAreEscapedAndQuoteEscaped() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("Hello \" World");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("Hello \" World");
  }

  @Test
  void bindVariables_successStringSecretAreEscapedAndNullByteEscaped() {
    String json = "{ \"value\": \"{{secrets.FOO}}\" }";
    when(activatedJob.getVariables()).thenReturn(json);
    when(secretProvider.getSecret(eq("FOO"), any())).thenReturn("Hello \0 World");
    assertThat(jobHandlerContext.bindVariables(TestClassString.class).value)
        .isEqualTo("Hello \0 World");
  }

  @Test
  void bindVariables_nullValue() {
    String json = "{ \"integer\": null}";
    when(activatedJob.getVariables()).thenReturn(json);
    assertThat(jobHandlerContext.bindVariables(TestClass.class).integer).isEqualTo(null);
  }

  @Test
  void bindVariables_invalidFormat() {
    String json = "{ \"integer\": \"hello\"}";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage())
        .isEqualTo("Json object contains an invalid field: integer. It Must be `Integer`");
  }

  @Test
  void bindVariables_invalidFormatNull() {
    String json = "{ \"invalid\": null }";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage()).isEqualTo("Json object contains an invalid field: invalid");
  }

  @Test
  void bindVariables_invalidParsing() {
    String json = "{ \"integer\" hello\"}";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage()).isEqualTo("This is not a JSON object");
  }

  @Test
  void bindVariables_invalidFormatObject() {
    String json = "{ \"integer\": \"{ \"hello\" : 3\"}";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage())
        .isEqualTo("Json object contains an invalid field: integer. It Must be `Integer`");
  }

  @Test
  void bindVariables_emptyString() {
    String json = "";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage()).isEqualTo("No content to map due to end-of-input");
  }

  @Test
  void bindVariables_emptyArray() {
    String json = "[]";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage())
        .isEqualTo(
            "Cannot deserialize value of type `com.anyilanxin.connector.runtime.core.testutil.classexample.TestClass` from Array value (token `JsonToken.START_ARRAY`)");
  }

  @Test
  void bindVariables_invalidFormatArray() {
    String json = "{ \"integer\": [\"hello\"] }";
    when(activatedJob.getVariables()).thenReturn(json);
    Exception thrown =
        assertThrows(
            ConnectorInputException.class, () -> jobHandlerContext.bindVariables(TestClass.class));

    assertThat(thrown.getMessage())
        .isEqualTo(
            "Cannot deserialize value of type `java.lang.Integer` from Array value (token `JsonToken.START_ARRAY`)");
  }
}
