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

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;

/**
 * Wrapper bean for {@link ScheduledExecutorService} （Spring 装配的 job 处理所需）, Retry Management and so
 * on.
 *
 * <p>This is wrapped, so you can have multiple executor services in the Spring context and qualify
 * the right one.
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientExecutorService {

  private final ScheduledExecutorService scheduledExecutorService;
  private final boolean ownedByClient;

  public OrchengClientExecutorService(
      final ScheduledExecutorService scheduledExecutorService, final boolean ownedByClient) {
    this.scheduledExecutorService = scheduledExecutorService;
    this.ownedByClient = ownedByClient;
  }

  public boolean isOwnedByClient() {
    return ownedByClient;
  }

  public ScheduledExecutorService get() {
    return scheduledExecutorService;
  }

  public static OrchengClientExecutorService createDefault() {
    return createDefault(1);
  }

  public static OrchengClientExecutorService createDefault(final int threads) {
    final ScheduledExecutorService threadPool = Executors.newScheduledThreadPool(threads);
    return new OrchengClientExecutorService(threadPool, true);
  }
}
