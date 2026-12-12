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
package com.anyilanxin.orcheng.client.spring.annotation.processor;

import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.spring.bean.ClassInfo;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

/**
 * 注解处理器抽象基类。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public abstract class AbstractOrchengAnnotationProcessor
    implements ApplicationContextAware, OrchengClientLifecycleAware {
  private ApplicationContext applicationContext;

  @Override
  public void setApplicationContext(final ApplicationContext applicationContext) {
    this.applicationContext = applicationContext;
  }

  protected abstract boolean isApplicableFor(ClassInfo beanInfo);

  protected abstract void configureFor(final ClassInfo beanInfo);

  protected abstract void start(OrchengClient client);

  protected abstract void stop(OrchengClient client);

  @Override
  public void onStart(final OrchengClient client) {
    for (final String beanName : applicationContext.getBeanDefinitionNames()) {
      final Object bean = applicationContext.getBean(beanName);
      final ClassInfo classInfo = ClassInfo.builder().beanName(beanName).bean(bean).build();
      if (isApplicableFor(classInfo)) {
        configureFor(classInfo);
      }
    }
    start(client);
  }

  @Override
  public void onStop(final OrchengClient client) {
    stop(client);
  }
}
