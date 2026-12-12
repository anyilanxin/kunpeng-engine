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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.anyilanxin.orcheng.client.command.job.ActivatedJob;
import com.anyilanxin.orcheng.client.spring.bean.MethodInfo;
import org.junit.jupiter.api.Test;

/**
 * {@link DefaultResultProcessor} 透传行为测试
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class DefaultResultProcessorTest {

  @Test
  void shouldReturnContextResultUnmodified() {
    final var result = "worker-result";
    final var context = new ResultProcessorContext(result, mock(ActivatedJob.class));

    assertThat(new DefaultResultProcessor().process(context)).isSameAs(result);
  }

  @Test
  void shouldCreateDefaultProcessorFromStrategy() {
    final var processor =
        new DefaultResultProcessorStrategy().createProcessor((MethodInfo) null);

    assertThat(processor).isInstanceOf(DefaultResultProcessor.class);
  }
}
