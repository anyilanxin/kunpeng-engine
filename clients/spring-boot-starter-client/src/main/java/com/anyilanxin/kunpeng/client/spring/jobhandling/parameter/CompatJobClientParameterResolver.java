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
package com.anyilanxin.kunpeng.client.spring.jobhandling.parameter;

import com.anyilanxin.kunpeng.client.command.job.ActivatedJob;
import com.anyilanxin.kunpeng.client.command.job.worker.JobClient;

/**
 * 兼容模式的 JobClient 参数解析器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class CompatJobClientParameterResolver implements ParameterResolver {
  private final JobClient jobClient;

  public CompatJobClientParameterResolver(final JobClient jobClient) {
    this.jobClient = jobClient;
  }

  @Override
  public Object resolve(final JobClient jobClient, final ActivatedJob job) {
    return this.jobClient;
  }
}
