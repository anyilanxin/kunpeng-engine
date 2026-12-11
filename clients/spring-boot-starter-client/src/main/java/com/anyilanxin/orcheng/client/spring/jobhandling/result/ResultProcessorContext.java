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
package com.anyilanxin.orcheng.client.spring.jobhandling.result;

import com.anyilanxin.orcheng.client.command.job.ActivatedJob;

/**
 * 结果处理上下文。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class ResultProcessorContext {
  private final Object result;
  private final ActivatedJob job;

  public ResultProcessorContext(final Object result, final ActivatedJob job) {
    this.result = result;
    this.job = job;
  }

  public Object getResult() {
    return result;
  }

  public ActivatedJob getJob() {
    return job;
  }
}
