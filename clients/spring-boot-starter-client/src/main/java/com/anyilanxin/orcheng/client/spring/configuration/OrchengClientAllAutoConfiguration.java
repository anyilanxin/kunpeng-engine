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
package com.anyilanxin.orcheng.client.spring.configuration;

import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.command.JsonMapper;
import com.anyilanxin.orcheng.client.command.job.worker.BackoffSupplier;
import com.anyilanxin.orcheng.client.spring.annotation.customizer.JobWorkerValueCustomizer;
import com.anyilanxin.orcheng.client.spring.configuration.condition.ConditionalOnOrchengClientEnabled;
import com.anyilanxin.orcheng.client.spring.jobhandling.*;
import com.anyilanxin.orcheng.client.spring.jobhandling.CommandExceptionHandlingStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.DefaultCommandExceptionHandlingStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.parameter.DefaultParameterResolverStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.parameter.ParameterResolverStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.result.DefaultResultProcessorStrategy;
import com.anyilanxin.orcheng.client.spring.jobhandling.result.ResultProcessorStrategy;
import com.anyilanxin.orcheng.client.spring.metrics.MetricsRecorder;
import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import com.anyilanxin.orcheng.client.spring.properties.PropertyBasedJobWorkerValueCustomizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@ConditionalOnOrchengClientEnabled
@Import({
  AnnotationProcessorConfiguration.class,
  JsonMapperConfiguration.class,
})
@EnableConfigurationProperties({OrchengClientProperties.class})
/**
 * 客户端全量自动装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientAllAutoConfiguration {

  private final OrchengClientProperties orchengClientProperties;

  public OrchengClientAllAutoConfiguration(final OrchengClientProperties orchengClientProperties) {
    this.orchengClientProperties = orchengClientProperties;
  }

  @Bean
  @ConditionalOnMissingBean
  public OrchengClientExecutorService orchengClientExecutorService() {
    return OrchengClientExecutorService.createDefault(
        orchengClientProperties.getExecutionThreads());
  }

  @Bean
  @ConditionalOnMissingBean
  public CommandExceptionHandlingStrategy commandExceptionHandlingStrategy(
      final OrchengClientExecutorService scheduledExecutorService) {
    return new DefaultCommandExceptionHandlingStrategy(
        backoffSupplier(), scheduledExecutorService.get());
  }

  @Bean
  @ConditionalOnMissingBean
  public ParameterResolverStrategy parameterResolverStrategy(
      final JsonMapper jsonMapper, @Autowired(required = false) final OrchengClient orchengClient) {
    return new DefaultParameterResolverStrategy(jsonMapper, orchengClient);
  }

  @Bean
  @ConditionalOnMissingBean
  public ResultProcessorStrategy resultProcessorStrategy() {
    return new DefaultResultProcessorStrategy();
  }

  @Bean
  @ConditionalOnMissingBean
  public JobExceptionHandlingStrategy jobExceptionHandlingStrategy(
      final CommandExceptionHandlingStrategy commandExceptionHandlingStrategy,
      final MetricsRecorder metricsRecorder) {
    return new DefaultJobExceptionHandlingStrategy(
        commandExceptionHandlingStrategy, metricsRecorder);
  }

  @Bean
  public JobWorkerManager jobWorkerManager(
      final CommandExceptionHandlingStrategy commandExceptionHandlingStrategy,
      final MetricsRecorder metricsRecorder,
      final ParameterResolverStrategy parameterResolverStrategy,
      final ResultProcessorStrategy resultProcessorStrategy,
      final BackoffSupplier backoffSupplier,
      final JobExceptionHandlingStrategy jobExceptionHandlingStrategy) {
    return new JobWorkerManager(
        commandExceptionHandlingStrategy,
        metricsRecorder,
        parameterResolverStrategy,
        resultProcessorStrategy,
        backoffSupplier,
        jobExceptionHandlingStrategy);
  }

  @Bean
  @ConditionalOnMissingBean
  public BackoffSupplier backoffSupplier() {
    return BackoffSupplier.newBackoffBuilder().build();
  }

  @Bean("propertyBasedJobWorkerValueCustomizer")
  @ConditionalOnMissingBean(name = "propertyBasedJobWorkerValueCustomizer")
  public JobWorkerValueCustomizer propertyBasedJobWorkerValueCustomizer() {
    return new PropertyBasedJobWorkerValueCustomizer(orchengClientProperties);
  }
}
