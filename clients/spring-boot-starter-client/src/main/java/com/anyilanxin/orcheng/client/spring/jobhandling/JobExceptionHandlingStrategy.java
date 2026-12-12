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
package com.anyilanxin.orcheng.client.spring.jobhandling;

import com.anyilanxin.orcheng.client.command.FinalCommandStep;
import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import com.anyilanxin.orcheng.client.command.job.worker.JobClient;
import com.anyilanxin.orcheng.client.spring.annotation.value.JobWorkerValue;

/**
 * job 异常处理策略接口。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface JobExceptionHandlingStrategy {
  void handleException(Exception exception, ExceptionHandlingContext context) throws Exception;

  record ExceptionHandlingContext(
      JobClient jobClient, ActivatedJob job, JobWorkerValue jobWorkerValue) {}

  interface CommandWrapperCreator {
    CommandWrapper create(FinalCommandStep<?> command);
  }
}
