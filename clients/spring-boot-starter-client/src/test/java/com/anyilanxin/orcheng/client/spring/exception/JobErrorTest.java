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
package com.anyilanxin.orcheng.client.spring.exception;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * {@link JobError} 值承载测试
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class JobErrorTest {

  @Test
  void shouldCarryRetriesBackoffAndVariables() {
    final var variables = Map.of("attempt", 3);
    final var cause = new IllegalStateException("boom");
    final var error =
        new JobError("job failed", variables, 5, Duration.ofSeconds(30), cause);

    assertThat(error.getErrorMessage()).isEqualTo("job failed");
    assertThat(error.getVariables()).isSameAs(variables);
    assertThat(error.getRetries()).isEqualTo(5);
    assertThat(error.getRetryBackoff()).isEqualTo(Duration.ofSeconds(30));
    assertThat(error.getCause()).isSameAs(cause);
  }

  @Test
  void shouldDefaultOptionalPayloadsToNull() {
    final var error = new JobError("job failed");

    assertThat(error.getErrorMessage()).isEqualTo("job failed");
    assertThat(error.getVariables()).isNull();
    assertThat(error.getRetries()).isNull();
    assertThat(error.getRetryBackoff()).isNull();
    assertThat(error.getMessage()).isEqualTo("job failed");
  }
}
