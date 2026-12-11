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
package com.anyilanxin.orcheng.client.spring.metrics;

/**
 * Default implementation for MetricsRecorder simply ignoring the counts. Typically, you will
 * replace this by a proper Micrometer implementation as you can find in the starter module
 * (activated if Actuator is on the classpath)
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class DefaultNoopMetricsRecorder implements MetricsRecorder {

  @Override
  public void increase(
      final String metricName, final String action, final String type, final int count) {
    // ignore
  }

  @Override
  public void executeWithTimer(
      final String metricName, final String jobType, final Runnable methodToExecute) {
    methodToExecute.run();
  }
}
