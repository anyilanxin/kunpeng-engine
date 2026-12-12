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

import com.anyilanxin.orcheng.client.AuthorizationMetadataProvider;
import com.anyilanxin.orcheng.client.AuthorizationTokenProvider;
import com.anyilanxin.orcheng.client.ExecutorResource;
import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.OrchengClientConfiguration;
import com.anyilanxin.orcheng.client.OrchengClientImpl;
import com.anyilanxin.orcheng.client.command.CredentialsProvider;
import com.anyilanxin.orcheng.client.command.JsonMapper;
import com.anyilanxin.orcheng.client.spring.configuration.condition.ConditionalOnOrchengClientEnabled;
import com.anyilanxin.orcheng.client.spring.jobhandling.OrchengClientExecutorService;
import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import com.anyilanxin.orcheng.client.spring.testsupport.OrchengSpringProcessTestContext;
import io.grpc.ClientInterceptor;
import io.grpc.ManagedChannel;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/*
 * All configurations that will only be used in production code - meaning NO TEST cases
 */
@ConditionalOnOrchengClientEnabled
@ConditionalOnMissingBean(OrchengSpringProcessTestContext.class)
@ImportAutoConfiguration({
  ExecutorServiceConfiguration.class,
  OrchengActuatorConfiguration.class,
  JsonMapperConfiguration.class,
  CredentialsProviderConfiguration.class
})
@AutoConfigureBefore(OrchengClientAllAutoConfiguration.class)
@EnableConfigurationProperties(OrchengClientProperties.class)
/**
 * 客户端生产环境自动装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientProdAutoConfiguration {

  private static final Logger LOG =
      LoggerFactory.getLogger(OrchengClientProdAutoConfiguration.class);

  @Bean
  public OrchengClientConfiguration orchengClientConfiguration(
      final OrchengClientProperties orchengClientProperties,
      @Qualifier(value = "orchengJsonMapper") final JsonMapper jsonMapper,
      final List<ClientInterceptor> interceptors,
      final OrchengClientExecutorService orchengClientExecutorService,
      final CredentialsProvider orchengClientCredentialsProvider,
      final org.springframework.beans.factory.ObjectProvider<AuthorizationMetadataProvider>
          authorizationMetadataProvider,
      final org.springframework.beans.factory.ObjectProvider<AuthorizationTokenProvider>
          authorizationTokenProvider) {
    return new SpringOrchengClientConfiguration(
        orchengClientProperties,
        jsonMapper,
        interceptors,
        orchengClientExecutorService,
        orchengClientCredentialsProvider,
        authorizationMetadataProvider,
        authorizationTokenProvider);
  }

  @Bean(destroyMethod = "close")
  public OrchengClient orchengClient(final OrchengClientConfiguration configuration) {
    LOG.debug("Creating orchengClient using {}", configuration);
    final ScheduledExecutorService jobWorkerExecutor = configuration.jobWorkerExecutor();
    if (jobWorkerExecutor != null) {
      final ManagedChannel managedChannel = OrchengClientImpl.buildChannel(configuration);
      final ExecutorResource executorResource =
          new ExecutorResource(jobWorkerExecutor, configuration.ownsJobWorkerExecutor());
      return new OrchengClientImpl(configuration, managedChannel, executorResource);
    } else {
      return new OrchengClientImpl(configuration);
    }
  }
}
