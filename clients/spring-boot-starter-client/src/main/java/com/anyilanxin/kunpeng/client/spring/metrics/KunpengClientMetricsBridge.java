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
package com.anyilanxin.kunpeng.client.spring.metrics;

import com.anyilanxin.kunpeng.client.command.job.worker.JobWorkerMetrics;

/**
 * spring-sdk 指标与客户端指标的桥接：客户端 worker 指标单向传播到 Spring 的 MetricsRecorder。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientMetricsBridge implements JobWorkerMetrics {

  private static final String METRIC_NAME_WORKER_JOB = "kunpeng.client.worker.job";
  private final MetricsRecorder metricsRecorder;
  private final String jobType;

  public KunpengClientMetricsBridge(final MetricsRecorder metricsRecorder, final String jobType) {
    this.metricsRecorder = metricsRecorder;
    this.jobType = jobType;
  }

  @Override
  public void jobActivated(final int count) {
    metricsRecorder.increase(METRIC_NAME_WORKER_JOB, "activated", jobType, count);
  }

  @Override
  public void jobHandled(final int count) {
    metricsRecorder.increase(METRIC_NAME_WORKER_JOB, "handled", jobType, count);
  }
}
