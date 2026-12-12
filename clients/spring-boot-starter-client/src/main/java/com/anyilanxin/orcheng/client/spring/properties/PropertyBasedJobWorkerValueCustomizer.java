/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Software distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.orcheng.client.spring.properties;

import static com.anyilanxin.orcheng.client.OrchengClientBuilderImpl.DEFAULT_JOB_WORKER_NAME_VAR;
import static com.anyilanxin.orcheng.client.OrchengClientBuilderImpl.DEFAULT_JOB_WORKER_TENANT_IDS;
import static com.anyilanxin.orcheng.client.spring.annotation.AnnotationUtil.*;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import com.anyilanxin.orcheng.client.spring.annotation.customizer.JobWorkerValueCustomizer;
import com.anyilanxin.orcheng.client.spring.annotation.value.JobWorkerValue;
import com.anyilanxin.orcheng.client.spring.bean.MethodInfo;
import com.anyilanxin.orcheng.client.spring.bean.ParameterInfo;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.lang.reflect.Field;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.ReflectionUtils;

/**
 * 基于配置的 job worker 值定制器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class PropertyBasedJobWorkerValueCustomizer implements JobWorkerValueCustomizer {
  private static final Logger LOG =
      LoggerFactory.getLogger(PropertyBasedJobWorkerValueCustomizer.class);

  private final OrchengClientProperties orchengClientProperties;

  public PropertyBasedJobWorkerValueCustomizer(
      final OrchengClientProperties orchengClientProperties) {
    this.orchengClientProperties = orchengClientProperties;
  }

  @Override
  public void customize(final JobWorkerValue jobWorkerValue) {
    applyDefaultWorkerName(jobWorkerValue);
    applyDefaultJobWorkerType(jobWorkerValue);
    applyDefaultJobWorkerTenantIds(jobWorkerValue);
    applyFetchVariables(jobWorkerValue);
    applyOverrides(jobWorkerValue);
  }

  private void applyFetchVariables(final JobWorkerValue jobWorkerValue) {
    if (hasActivatedJobInjected(jobWorkerValue)) {
      LOG.debug(
          "Worker '{}': IncidentResolveCommand is injected, no variable filtering possible",
          jobWorkerValue.getName());
    } else if (jobWorkerValue.getForceFetchAllVariables() != null
        && jobWorkerValue.getForceFetchAllVariables()) {
      LOG.debug("Worker '{}': Force fetch all variables is enabled", jobWorkerValue.getName());
      jobWorkerValue.setFetchVariables(List.of());
    } else {
      final List<String> variables = new ArrayList<>();
      if (jobWorkerValue.getFetchVariables() != null) {
        variables.addAll(jobWorkerValue.getFetchVariables());
      }
      if (orchengClientProperties.getWorker().getDefaults().getFetchVariables() != null) {
        variables.addAll(orchengClientProperties.getWorker().getDefaults().getFetchVariables());
      }
      variables.addAll(
          readVariableParameters(jobWorkerValue.getMethodInfo()).stream()
              .map(this::extractVariableName)
              .toList());
      variables.addAll(readVariablesAsTypeParameters(jobWorkerValue.getMethodInfo()));
      jobWorkerValue.setFetchVariables(variables.stream().distinct().toList());
      LOG.debug(
          "Worker '{}': Fetching only required variables {}", jobWorkerValue.getName(), variables);
    }
  }

  private boolean hasActivatedJobInjected(final JobWorkerValue jobWorkerValue) {
    // 方向不能反：判定参数类型是否为 ActivatedJob（或其子类型），反转写法会让任意 Object 参数误判
    return jobWorkerValue.getMethodInfo().getParameters().stream()
        .anyMatch(p -> ActivatedJob.class.isAssignableFrom(p.getParameterInfo().getType()));
  }

  private List<ParameterInfo> readVariableParameters(final MethodInfo methodInfo) {
    return getVariableParameters(methodInfo);
  }

  private String extractVariableName(final ParameterInfo parameterInfo) {
    // get can be used here as the list is already filtered by readVariableParameters
    return getVariableValue(parameterInfo).get().getName();
  }

  private List<String> readVariablesAsTypeParameters(final MethodInfo methodInfo) {
    final List<String> result = new ArrayList<>();
    final List<ParameterInfo> parameters = getVariablesAsTypeParameters(methodInfo);
    parameters.forEach(
        pi ->
            ReflectionUtils.doWithFields(
                pi.getParameterInfo().getType(), f -> result.add(extractFieldName(f))));
    return result;
  }

  private String extractFieldName(final Field field) {
    if (field.isAnnotationPresent(JsonProperty.class)) {
      final String value = field.getAnnotation(JsonProperty.class).value();
      if (StringUtils.isNotBlank(value)) {
        return value;
      }
    }
    return field.getName();
  }

  private void applyOverrides(final JobWorkerValue editedJobWorkerValue) {
    final OrchengClientJobWorkerProperties defaults =
        orchengClientProperties.getWorker().getDefaults();
    if (defaults != null) {
      copyProperties(defaults, editedJobWorkerValue, OverrideSource.defaults);
    }
    final String workerType = editedJobWorkerValue.getType();
    findWorkerOverride(workerType)
        .ifPresent(
            jobWorkerValue -> {
              LOG.debug("Worker '{}': Applying overrides {}", workerType, jobWorkerValue);
              copyProperties(jobWorkerValue, editedJobWorkerValue, OverrideSource.worker);
            });
  }

  private Optional<OrchengClientJobWorkerProperties> findWorkerOverride(final String type) {
    return Optional.ofNullable(orchengClientProperties.getWorker().getOverride().get(type));
  }

  private void copyProperties(
      final OrchengClientJobWorkerProperties source,
      final JobWorkerValue target,
      final OverrideSource overrideSource) {
    if (overrideSource == OverrideSource.worker) {
      copyProperty(
          "fetchVariables", overrideSource, source::getFetchVariables, target::setFetchVariables);
      copyProperty("type", overrideSource, source::getType, target::setType);
      copyProperty("name", overrideSource, source::getName, target::setName);
      copyProperty("tenantIds", overrideSource, source::getTenantIds, target::setTenantIds);
    }
    copyProperty("timeout", overrideSource, source::getTimeout, target::setTimeout);
    copyProperty(
        "maxJobsActive", overrideSource, source::getMaxJobsActive, target::setMaxJobsActive);
    copyProperty(
        "requestTimeout", overrideSource, source::getRequestTimeout, target::setRequestTimeout);
    copyProperty("pollInterval", overrideSource, source::getPollInterval, target::setPollInterval);
    copyProperty("autoComplete", overrideSource, source::getAutoComplete, target::setAutoComplete);
    copyProperty("enabled", overrideSource, source::getEnabled, target::setEnabled);
    copyProperty(
        "streamEnabled", overrideSource, source::getStreamEnabled, target::setStreamEnabled);
    copyProperty(
        "streamTimeout", overrideSource, source::getStreamTimeout, target::setStreamTimeout);
    copyProperty(
        "forceFetchAllVariables",
        overrideSource,
        source::getForceFetchAllVariables,
        target::setForceFetchAllVariables);
    copyProperty("maxRetries", overrideSource, source::getMaxRetries, target::setMaxRetries);
  }

  private <T> void copyProperty(
      final String propertyName,
      final OverrideSource overrideSource,
      final Supplier<T> getter,
      final Consumer<T> setter) {
    final T value = getter.get();
    if (value != null) {
      LOG.debug("Overriding property '{}' from source {}", propertyName, overrideSource);
      setter.accept(value);
    }
  }

  private void applyDefaultWorkerName(final JobWorkerValue jobWorkerValue) {
    final String defaultJobWorkerName = orchengClientProperties.getWorker().getDefaults().getName();
    if (isBlank(jobWorkerValue.getName())) {
      if (isNotBlank(defaultJobWorkerName)
          && !DEFAULT_JOB_WORKER_NAME_VAR.equals(defaultJobWorkerName)) {
        LOG.debug(
            "Worker '{}': Setting name to default {}",
            jobWorkerValue.getName(),
            defaultJobWorkerName);
        jobWorkerValue.setName(defaultJobWorkerName);
      } else {
        final String generatedJobWorkerName =
            jobWorkerValue.getMethodInfo().getBeanName()
                + "#"
                + jobWorkerValue.getMethodInfo().getMethodName();
        LOG.debug(
            "Worker '{}': Setting name to generated {}",
            jobWorkerValue.getName(),
            generatedJobWorkerName);
        jobWorkerValue.setName(generatedJobWorkerName);
      }
    }
  }

  private void applyDefaultJobWorkerType(final JobWorkerValue jobWorkerValue) {
    final String defaultJobWorkerType = orchengClientProperties.getWorker().getDefaults().getType();
    if (isBlank(jobWorkerValue.getType())) {
      if (isNotBlank(defaultJobWorkerType)) {
        LOG.debug(
            "Worker '{}': Setting type to default {}",
            jobWorkerValue.getName(),
            defaultJobWorkerType);
        jobWorkerValue.setType(defaultJobWorkerType);
      } else {
        final String generatedJobWorkerType = jobWorkerValue.getMethodInfo().getMethodName();
        LOG.debug(
            "Worker '{}': Setting type to generated {}",
            jobWorkerValue.getName(),
            generatedJobWorkerType);
        jobWorkerValue.setType(generatedJobWorkerType);
      }
    }
  }

  private void applyDefaultJobWorkerTenantIds(final JobWorkerValue jobWorkerValue) {
    final Set<String> tenantIds = new HashSet<>();

    // we consider default worker tenant ids configurations first
    if (!DEFAULT_JOB_WORKER_TENANT_IDS.equals(
        orchengClientProperties.getWorker().getDefaults().getTenantIds())) {
      tenantIds.addAll(orchengClientProperties.getWorker().getDefaults().getTenantIds());
    } else {
      // the default tenant set on the client is included in the default if no other default is set
      tenantIds.add(orchengClientProperties.getTenantId());
    }

    // if set, worker annotation defaults get included as well
    if (jobWorkerValue.getTenantIds() != null) {
      tenantIds.addAll(jobWorkerValue.getTenantIds());
    }

    if (!tenantIds.isEmpty()) {
      LOG.debug("Worker '{}': Setting tenantIds to {}", jobWorkerValue.getName(), tenantIds);
      jobWorkerValue.setTenantIds(new ArrayList<>(tenantIds));
    }
  }

  private enum OverrideSource {
    defaults,
    worker
  }
}
