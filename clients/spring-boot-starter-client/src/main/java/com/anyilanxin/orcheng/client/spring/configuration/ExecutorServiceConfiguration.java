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

import com.anyilanxin.orcheng.client.spring.jobhandling.OrchengClientExecutorService;
import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.binder.MeterBinder;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import java.util.Collections;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 执行服务装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@ConditionalOnClass(MeterRegistry.class)
@ConditionalOnMissingBean(OrchengClientExecutorService.class)
public class ExecutorServiceConfiguration {

  private final OrchengClientProperties orchengClientProperties;

  public ExecutorServiceConfiguration(final OrchengClientProperties orchengClientProperties) {
    this.orchengClientProperties = orchengClientProperties;
  }

  @Bean
  public OrchengClientExecutorService orchengClientThreadPool(
      @Autowired(required = false) final MeterRegistry meterRegistry) {
    final int executionThreads = orchengClientProperties.getExecutionThreads();
    final ScheduledExecutorService threadPool = Executors.newScheduledThreadPool(executionThreads);
    if (meterRegistry != null) {
      final MeterBinder threadPoolMetrics =
          new ExecutorServiceMetrics(
              threadPool,
              "orchengClientExecutor",
              Collections.singleton(Tag.of("name", "orcheng_client_thread_pool")));
      threadPoolMetrics.bindTo(meterRegistry);
    }
    return new OrchengClientExecutorService(threadPool, true);
  }
}
