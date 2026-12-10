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
import com.anyilanxin.kunpeng.client.spring.configuration.condition.ConditionalOnKunpengClientEnabled;
import com.anyilanxin.kunpeng.client.spring.event.KunpengLifecycleEventProducer;
import com.anyilanxin.kunpeng.client.spring.testsupport.KunpengSpringProcessTestContext;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Enabled by META-INF of Spring Boot Starter to provide beans for kunpeng clients */
@Configuration
@ConditionalOnKunpengClientEnabled
@ImportAutoConfiguration({
  KunpengClientProdAutoConfiguration.class,
  KunpengClientAllAutoConfiguration.class,
  KunpengActuatorConfiguration.class,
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
public class KunpengAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(
      KunpengSpringProcessTestContext
          .class) // only run if we are not running in a test case - as otherwise the lifecycle
  // is controlled by the test
  public KunpengLifecycleEventProducer kunpengLifecycleEventProducer(
      final KunpengClient client, final ApplicationEventPublisher publisher) {
    return new KunpengLifecycleEventProducer(client, publisher);
  }
}
