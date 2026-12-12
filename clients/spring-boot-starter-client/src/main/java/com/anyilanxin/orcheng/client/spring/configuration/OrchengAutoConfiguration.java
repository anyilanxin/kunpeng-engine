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
import com.anyilanxin.orcheng.client.spring.configuration.condition.ConditionalOnOrchengClientEnabled;
import com.anyilanxin.orcheng.client.spring.event.OrchengLifecycleEventProducer;
import com.anyilanxin.orcheng.client.spring.testsupport.OrchengSpringProcessTestContext;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Enabled by META-INF of Spring Boot Starter to provide beans for orcheng clients */
@Configuration
@ConditionalOnOrchengClientEnabled
@ImportAutoConfiguration({
  OrchengClientProdAutoConfiguration.class,
  OrchengClientAllAutoConfiguration.class,
  OrchengActuatorConfiguration.class,
  MetricsDefaultConfiguration.class,
  JsonMapperConfiguration.class,
})
// @AutoConfigureAfter(JacksonAutoConfiguration.class)
/**
 * 客户端自动装配入口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(
      OrchengSpringProcessTestContext
          .class) // only run if we are not running in a test case - as otherwise the lifecycle
  // is controlled by the test
  public OrchengLifecycleEventProducer orchengLifecycleEventProducer(
      final OrchengClient client, final ApplicationEventPublisher publisher) {
    return new OrchengLifecycleEventProducer(client, publisher);
  }
}
