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

import com.anyilanxin.kunpeng.client.spring.jobhandling.KunpengClientExecutorService;
import com.anyilanxin.kunpeng.client.spring.properties.KunpengClientProperties;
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
@ConditionalOnMissingBean(KunpengClientExecutorService.class)
public class ExecutorServiceConfiguration {

  private final KunpengClientProperties kunpengClientProperties;

  public ExecutorServiceConfiguration(final KunpengClientProperties kunpengClientProperties) {
    this.kunpengClientProperties = kunpengClientProperties;
  }

  @Bean
  public KunpengClientExecutorService kunpengClientThreadPool(
      @Autowired(required = false) final MeterRegistry meterRegistry) {
    final int executionThreads = kunpengClientProperties.getExecutionThreads();
    final ScheduledExecutorService threadPool = Executors.newScheduledThreadPool(executionThreads);
    if (meterRegistry != null) {
      final MeterBinder threadPoolMetrics =
          new ExecutorServiceMetrics(
              threadPool,
              "kunpengClientExecutor",
              Collections.singleton(Tag.of("name", "kunpeng_client_thread_pool")));
      threadPoolMetrics.bindTo(meterRegistry);
    }
    return new KunpengClientExecutorService(threadPool, true);
  }
}
