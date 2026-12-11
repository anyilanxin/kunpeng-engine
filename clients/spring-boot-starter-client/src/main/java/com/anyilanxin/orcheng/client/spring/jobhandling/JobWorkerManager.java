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
package com.anyilanxin.orcheng.client.spring.jobhandling;

import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.command.job.worker.BackoffSupplier;
import com.anyilanxin.orcheng.client.command.job.worker.JobHandler;
import com.anyilanxin.orcheng.client.command.job.worker.JobWorker;
import com.anyilanxin.orcheng.client.command.job.worker.JobWorkerBuilderStep1;
import com.anyilanxin.orcheng.client.spring.annotation.value.JobWorkerValue;
import com.anyilanxin.orcheng.client.spring.jobhandling.parameter.ParameterResolver;
import com.anyilanxin.orcheng.client.spring.jobhandling.parameter.ParameterResolverStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.result.ResultProcessor;
import com.anyilanxin.orcheng.client.spring.jobhandling.result.ResultProcessorStrategy;
import com.anyilanxin.orcheng.client.spring.metrics.MetricsRecorder;
import com.anyilanxin.orcheng.client.spring.metrics.OrchengClientMetricsBridge;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * job worker 管理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class JobWorkerManager {

  private static final Logger LOGGER = LoggerFactory.getLogger(JobWorkerManager.class);

  private final CommandExceptionHandlingStrategy commandExceptionHandlingStrategy;
  private final MetricsRecorder metricsRecorder;
  private final ParameterResolverStrategy parameterResolverStrategy;
  private final ResultProcessorStrategy resultProcessorStrategy;
  private final BackoffSupplier backoffSupplier;
  private final JobExceptionHandlingStrategy jobExceptionHandlingStrategy;

  private final List<JobWorker> openedWorkers = new ArrayList<>();
  private final List<JobWorkerValue> workerValues = new ArrayList<>();

  public JobWorkerManager(
      final CommandExceptionHandlingStrategy commandExceptionHandlingStrategy,
      final MetricsRecorder metricsRecorder,
      final ParameterResolverStrategy parameterResolverStrategy,
      final ResultProcessorStrategy resultProcessorStrategy,
      final BackoffSupplier backoffSupplier,
      final JobExceptionHandlingStrategy jobExceptionHandlingStrategy) {
    this.commandExceptionHandlingStrategy = commandExceptionHandlingStrategy;
    this.metricsRecorder = metricsRecorder;
    this.parameterResolverStrategy = parameterResolverStrategy;
    this.resultProcessorStrategy = resultProcessorStrategy;
    this.backoffSupplier = backoffSupplier;
    this.jobExceptionHandlingStrategy = jobExceptionHandlingStrategy;
  }

  public JobWorker openWorker(final OrchengClient client, final JobWorkerValue jobWorkerValue) {
    final List<ParameterResolver> parameterResolvers =
        JobHandlingUtil.createParameterResolvers(parameterResolverStrategy, jobWorkerValue);
    final ResultProcessor resultProcessor =
        JobHandlingUtil.createResultProcessor(resultProcessorStrategy, jobWorkerValue);
    return openWorker(
        client,
        jobWorkerValue,
        new JobHandlerInvokingSpringBeans(
            jobWorkerValue,
            commandExceptionHandlingStrategy,
            metricsRecorder,
            parameterResolvers,
            resultProcessor,
            jobExceptionHandlingStrategy));
  }

  public JobWorker openWorker(
      final OrchengClient client, final JobWorkerValue jobWorkerValue, final JobHandler handler) {

    final JobWorkerBuilderStep1.JobWorkerBuilderStep3 builder =
        client
            .newWorker()
            .jobType(jobWorkerValue.getType())
            .handler(handler)
            .name(jobWorkerValue.getName())
            .backoffSupplier(backoffSupplier)
            .metrics(new OrchengClientMetricsBridge(metricsRecorder, jobWorkerValue.getType()));

    if (jobWorkerValue.getMaxJobsActive() != null && jobWorkerValue.getMaxJobsActive() > 0) {
      builder.maxJobsActive(jobWorkerValue.getMaxJobsActive());
    }
    if (isValidDuration(jobWorkerValue.getTimeout())) {
      builder.timeout(jobWorkerValue.getTimeout());
    }
    if (isValidDuration(jobWorkerValue.getPollInterval())) {
      builder.pollInterval(jobWorkerValue.getPollInterval());
    }
    if (isValidDuration(jobWorkerValue.getRequestTimeout())) {
      builder.requestTimeout(jobWorkerValue.getRequestTimeout());
    }
    if (jobWorkerValue.getFetchVariables() != null
        && !jobWorkerValue.getFetchVariables().isEmpty()) {
      builder.fetchVariables(jobWorkerValue.getFetchVariables());
    }
    if (jobWorkerValue.getTenantIds() != null && !jobWorkerValue.getTenantIds().isEmpty()) {
      builder.tenantIds(jobWorkerValue.getTenantIds());
    }
    if (jobWorkerValue.getStreamEnabled() != null) {
      builder.streamEnabled(jobWorkerValue.getStreamEnabled());
    }
    if (isValidDuration(jobWorkerValue.getStreamTimeout())) {
      builder.streamTimeout(jobWorkerValue.getStreamTimeout());
    }

    final JobWorker jobWorker = builder.open();
    openedWorkers.add(jobWorker);
    workerValues.add(jobWorkerValue);
    LOGGER.info(". Starting job worker: {}", jobWorkerValue);
    return jobWorker;
  }

  private boolean isValidDuration(final Duration duration) {
    return duration != null && !duration.isNegative();
  }

  public void closeAllOpenWorkers() {
    openedWorkers.forEach(JobWorker::close);
    openedWorkers.clear();
    workerValues.clear();
  }

  public void closeWorker(final JobWorker worker) {
    worker.close();
    final int i = openedWorkers.indexOf(worker);
    // indexOf 未命中返回 -1，直接 remove(-1) 会抛难定位的越界异常；未登记属调用方错误，明确抛出
    if (i < 0) {
      throw new IllegalStateException(
          "Cannot close worker that was not opened by this manager: " + worker);
    }
    openedWorkers.remove(i);
    workerValues.remove(i);
  }
}
