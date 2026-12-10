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
package com.anyilanxin.kunpeng.client.spring.annotation.processor;

import static com.anyilanxin.kunpeng.client.spring.annotation.AnnotationUtil.getJobWorkerValue;
import static com.anyilanxin.kunpeng.client.spring.annotation.AnnotationUtil.isJobWorker;
import static org.springframework.util.ReflectionUtils.doWithMethods;

import com.anyilanxin.kunpeng.client.KunpengClient;
import com.anyilanxin.kunpeng.client.spring.annotation.JobWorker;
import com.anyilanxin.kunpeng.client.spring.annotation.customizer.JobWorkerValueCustomizer;
import com.anyilanxin.kunpeng.client.spring.annotation.value.JobWorkerValue;
import com.anyilanxin.kunpeng.client.spring.bean.ClassInfo;
import com.anyilanxin.kunpeng.client.spring.configuration.AnnotationProcessorConfiguration;
import com.anyilanxin.kunpeng.client.spring.jobhandling.JobWorkerManager;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.ReflectionUtils;

/**
 * Always created by {@link AnnotationProcessorConfiguration}
 *
 * <p>Triggered by {@link AbstractKunpengAnnotationProcessor#onStart(KunpengClient)} to add Handler
 * subscriptions for {@link JobWorker} method-annotations.
 *
 * <p>Triggered by {@link AbstractKunpengAnnotationProcessor#onStop(KunpengClient)} to remove all
 * Handler subscriptions.
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class JobWorkerAnnotationProcessor extends AbstractKunpengAnnotationProcessor {

  private static final Logger LOGGER = LoggerFactory.getLogger(JobWorkerAnnotationProcessor.class);

  private final JobWorkerManager jobWorkerManager;

  private final List<JobWorkerValue> jobWorkerValues = new ArrayList<>();
  private final List<JobWorkerValueCustomizer> jobWorkerValueCustomizers;

  public JobWorkerAnnotationProcessor(
      final JobWorkerManager jobWorkerFactory,
      final List<JobWorkerValueCustomizer> jobWorkerValueCustomizers) {
    jobWorkerManager = jobWorkerFactory;
    this.jobWorkerValueCustomizers = jobWorkerValueCustomizers;
  }

  @Override
  public boolean isApplicableFor(final ClassInfo beanInfo) {
    return isJobWorker(beanInfo);
  }

  @Override
  public void configureFor(final ClassInfo beanInfo) {
    final List<JobWorkerValue> newJobWorkerValues = new ArrayList<>();

    doWithMethods(
        beanInfo.getTargetClass(),
        method ->
            getJobWorkerValue(beanInfo.toMethodInfo(method)).ifPresent(newJobWorkerValues::add),
        ReflectionUtils.USER_DECLARED_METHODS);

    LOGGER.info(
        "Configuring {} Job worker(s) of bean '{}': {}",
        newJobWorkerValues.size(),
        beanInfo.getBeanName(),
        newJobWorkerValues);
    jobWorkerValues.addAll(newJobWorkerValues);
  }

  @Override
  public void start(final KunpengClient client) {
    jobWorkerValues.stream()
        .peek(
            jobWorkerValue ->
                jobWorkerValueCustomizers.forEach(
                    customizer -> customizer.customize(jobWorkerValue)))
        .filter(JobWorkerValue::getEnabled)
        .forEach(
            jobWorkerValue -> {
              jobWorkerManager.openWorker(client, jobWorkerValue);
            });
  }

  @Override
  public void stop(final KunpengClient kunpengClient) {
    jobWorkerManager.closeAllOpenWorkers();
  }
}
