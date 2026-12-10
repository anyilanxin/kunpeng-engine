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
package com.anyilanxin.kunpeng.client.spring.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link BpmnError} 值承载与消息格式测试
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class BpmnErrorTest {

  @Test
  void shouldCarryErrorCodeMessageAndVariables() {
    final var variables = Map.of("amount", 42);
    final var error = new BpmnError("ORDER-7", "order rejected", variables, null);

    assertThat(error.getErrorCode()).isEqualTo("ORDER-7");
    assertThat(error.getErrorMessage()).isEqualTo("order rejected");
    assertThat(error.getVariables()).isSameAs(variables);
  }

  @Test
  void shouldFormatMessageAsBracketedErrorCode() {
    final var error = new BpmnError("ORDER-7", "order rejected");

    assertThat(error.getMessage()).isEqualTo("[ORDER-7] order rejected");
    assertThat(error.getVariables()).isNull();
  }
}
