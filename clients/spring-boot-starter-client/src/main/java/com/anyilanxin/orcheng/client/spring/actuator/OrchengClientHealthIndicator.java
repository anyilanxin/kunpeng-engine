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
package com.anyilanxin.orcheng.client.spring.actuator;

import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.command.topology.TopologyCommandResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.contributor.AbstractHealthIndicator;
import org.springframework.boot.health.contributor.Health;

/**
 * 客户端健康检查指示器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientHealthIndicator extends AbstractHealthIndicator {

  private final OrchengClient client;

  @Autowired
  public OrchengClientHealthIndicator(final OrchengClient client) {
    this.client = client;
  }

  @Override
  protected void doHealthCheck(final Health.Builder builder) {
    final TopologyCommandResponse topology = client.newTopologyCommand().send().join();
    if (topology.getBrokers().isEmpty()) {
      builder.down();
    } else {
      builder.up();
    }
  }
}
