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
package com.anyilanxin.kunpeng.client.spring.configuration;

import com.anyilanxin.kunpeng.client.KunpengClient;
import com.anyilanxin.kunpeng.client.command.JsonMapper;
import com.anyilanxin.kunpeng.client.command.job.worker.BackoffSupplier;
import com.anyilanxin.kunpeng.client.spring.annotation.customizer.JobWorkerValueCustomizer;
import com.anyilanxin.kunpeng.client.spring.configuration.condition.ConditionalOnKunpengClientEnabled;
import com.anyilanxin.kunpeng.client.spring.jobhandling.*;
import com.anyilanxin.kunpeng.client.spring.jobhandling.CommandExceptionHandlingStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.DefaultCommandExceptionHandlingStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.parameter.DefaultParameterResolverStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.parameter.ParameterResolverStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.result.DefaultResultProcessorStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.result.ResultProcessorStrategy;
import com.anyilanxin.kunpeng.client.spring.metrics.MetricsRecorder;
import com.anyilanxin.kunpeng.client.spring.properties.KunpengClientProperties;
import com.anyilanxin.kunpeng.client.spring.properties.PropertyBasedJobWorkerValueCustomizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

@ConditionalOnKunpengClientEnabled
@Import({
  AnnotationProcessorConfiguration.class,
  JsonMapperConfiguration.class,
})
@EnableConfigurationProperties({KunpengClientProperties.class})
/**
 * 客户端全量自动装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientAllAutoConfiguration {

  private final KunpengClientProperties kunpengClientProperties;

  public KunpengClientAllAutoConfiguration(final KunpengClientProperties kunpengClientProperties) {
    this.kunpengClientProperties = kunpengClientProperties;
  }

  @Bean
  @ConditionalOnMissingBean
  public KunpengClientExecutorService kunpengClientExecutorService() {
    return KunpengClientExecutorService.createDefault(
        kunpengClientProperties.getExecutionThreads());
  }

  @Bean
  @ConditionalOnMissingBean
  public CommandExceptionHandlingStrategy commandExceptionHandlingStrategy(
      final KunpengClientExecutorService scheduledExecutorService) {
    return new DefaultCommandExceptionHandlingStrategy(
        backoffSupplier(), scheduledExecutorService.get());
  }

  @Bean
  @ConditionalOnMissingBean
  public ParameterResolverStrategy parameterResolverStrategy(
      final JsonMapper jsonMapper, @Autowired(required = false) final KunpengClient kunpengClient) {
    return new DefaultParameterResolverStrategy(jsonMapper, kunpengClient);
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
    return new PropertyBasedJobWorkerValueCustomizer(kunpengClientProperties);
  }
}
