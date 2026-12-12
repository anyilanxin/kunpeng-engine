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
import com.anyilanxin.orcheng.client.spring.actuator.MicrometerMetricsRecorder;
import com.anyilanxin.orcheng.client.spring.actuator.OrchengClientHealthIndicator;
import com.anyilanxin.orcheng.client.spring.configuration.condition.ConditionalOnOrchengClientEnabled;
import com.anyilanxin.orcheng.client.spring.metrics.MetricsRecorder;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigureBefore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;

/**
 * actuator 指标装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@AutoConfigureBefore(MetricsDefaultConfiguration.class)
@ConditionalOnOrchengClientEnabled
@ConditionalOnClass({EndpointAutoConfiguration.class, MeterRegistry.class})
public class OrchengActuatorConfiguration {
  @Bean
  @ConditionalOnMissingBean
  public MetricsRecorder micrometerMetricsRecorder(@Lazy final MeterRegistry meterRegistry) {
    return new MicrometerMetricsRecorder(meterRegistry);
  }

  @Bean
  @ConditionalOnProperty(
      prefix = "management.health.orcheng",
      name = "enabled",
      matchIfMissing = true)
  @ConditionalOnClass(HealthIndicator.class)
  @ConditionalOnMissingBean(name = "orchengClientHealthIndicator")
  public OrchengClientHealthIndicator orchengClientHealthIndicator(final OrchengClient client) {
    return new OrchengClientHealthIndicator(client);
  }
}
