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

import com.anyilanxin.connector.api.error.ConnectorInputException;
import com.anyilanxin.connector.api.outbound.JobContext;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.secret.SecretContext;
import com.anyilanxin.connector.api.secret.SecretProvider;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.runtime.core.AbstractConnectorContext;
import com.anyilanxin.connector.runtime.core.secret.SecretFilter;
import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import tools.jackson.core.JacksonException;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.*;

/**
 * Implementation of {@link com.anyilanxin.connector.api.outbound.OutboundConnectorContext} passed
 * on to a {@link com.anyilanxin.connector.api.outbound.OutboundConnectorFunction} when called from
 * the JobHandler, e.g. SpringConnectorJobHandler.
 */
public class JobHandlerContext extends AbstractConnectorContext
    implements OutboundConnectorContext {

  private final ActivatedJob job;

  private final ObjectMapper objectMapper;
  private final JobContext jobContext;
  private @Nullable String jsonWithSecrets = null;

  public JobHandlerContext(
      final ActivatedJob job,
      final SecretProvider secretProvider,
      final ValidationProvider validationProvider,
      final ObjectMapper objectMapper,
      final SecretFilter secretFilter) {
    super(secretProvider, secretFilter, validationProvider);
    this.job = job;
    this.objectMapper = objectMapper;
    this.jobContext = new ActivatedJobContext(job, this::getJsonReplacedWithSecrets);
  }

  @Override
  public <T> T bindVariables(Class<T> cls) {
    var mappedObject = mapJson(cls);
    getValidationProvider().validate(mappedObject);
    return mappedObject;
  }

  /**
   * Exposes the {@link ObjectMapper} this context was built with (i.e. the correct per-physical-
   * tenant mapper selected by {@code OutboundConnectorManager}), so that {@link
   * com.anyilanxin.connector.runtime.core.outbound.operation.OperationInvoker} can deserialize
   * {@code @Variable}/{@code @Header} parameters with it instead of a mapper captured once at
   * connector registration time.
   */
  public ObjectMapper getObjectMapper() {
    return objectMapper;
  }

  private String getJsonReplacedWithSecrets() {
    if (jsonWithSecrets == null) {
      jsonWithSecrets =
          getSecretHandler()
              .replaceSecrets(
                  job.getVariables(),
                  new SecretContext(job.getTenantId(), job.getProcessDefinitionKey(), null));
    }
    return jsonWithSecrets;
  }

  private <T> T mapJson(Class<T> cls) {
    var jsonWithSecrets = getJsonReplacedWithSecrets();
    try {
      return objectMapper.readValue(jsonWithSecrets, cls);
    } catch (StreamReadException e) {
      throw new ConnectorInputException("This is not a JSON object", e);
    } catch (InvalidFormatException
        | InvalidNullException
        | InvalidTypeIdException
        | PropertyBindingException e) {
      String errorMessage =
          e.getPath().stream()
              .map(JacksonException.Reference::getPropertyName)
              .reduce((s, s2) -> s.concat(", ").concat(s2))
              .map("Json object contains an invalid field: "::concat)
              .map(
                  s ->
                      e.getTargetType() == null
                          ? s
                          : s.concat(". It Must be `")
                              .concat(e.getTargetType().getSimpleName())
                              .concat("`"))
              .orElse("Unexpected Error, Further investigation is needed");

      throw new ConnectorInputException(errorMessage, e);
    } catch (JacksonException e) {
      throw new ConnectorInputException(e.getOriginalMessage(), e);
    }
  }

  @Override
  public JobContext getJobContext() {
    return jobContext;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    JobHandlerContext that = (JobHandlerContext) o;
    return Objects.equals(job, that.job);
  }

  @Override
  public int hashCode() {
    return Objects.hash(job);
  }
}
