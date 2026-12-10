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

import com.anyilanxin.kunpeng.client.spring.annotation.customizer.JobWorkerValueCustomizer;
import com.anyilanxin.kunpeng.client.spring.annotation.processor.DeploymentAnnotationProcessor;
import com.anyilanxin.kunpeng.client.spring.annotation.processor.JobWorkerAnnotationProcessor;
import com.anyilanxin.kunpeng.client.spring.annotation.processor.KunpengClientLifecycleAware;
import com.anyilanxin.kunpeng.client.spring.event.KunpengClientEventListener;
import com.anyilanxin.kunpeng.client.spring.jobhandling.JobWorkerManager;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;

/**
 * 注解处理器装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class AnnotationProcessorConfiguration {

  @Bean
  public KunpengClientEventListener kunpengClientEventListener(
      final Set<KunpengClientLifecycleAware> kunpengClientLifecycleAwareSet) {
    return new KunpengClientEventListener(kunpengClientLifecycleAwareSet);
  }

  @Bean
  @ConditionalOnProperty(value = "kunpeng.client.deployment.enabled", matchIfMissing = true)
  public DeploymentAnnotationProcessor deploymentPostProcessor(
      final ApplicationEventPublisher publisher) {
    return new DeploymentAnnotationProcessor(publisher);
  }

  @Bean
  public JobWorkerAnnotationProcessor jobWorkerPostProcessor(
      final JobWorkerManager jobWorkerManager,
      final List<JobWorkerValueCustomizer> jobWorkerValueCustomizers) {
    return new JobWorkerAnnotationProcessor(jobWorkerManager, jobWorkerValueCustomizers);
  }
}
