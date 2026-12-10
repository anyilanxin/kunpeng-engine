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
package com.anyilanxin.kunpeng.client.spring.event;

import com.anyilanxin.kunpeng.client.KunpengClient;
import org.springframework.context.ApplicationEvent;

/**
 * Event which is triggered when the kunpengClient was created. This can be used to register further
 * work that should be done, like starting job workers or doing deployments.
 *
 * <p>In a normal production application this event is simply fired once during startup when the
 * kunpeng client 创建完成、可开始使用. However, in test cases it might be fired multiple times, as every test
 * case gets its own dedicated引擎 also leading to new kunpengClients being created (at least
 * logically, as the kunpengClient Spring bean might simply be a proxy always pointing to the right
 * client automatically to avoid problems with @Autowire).
 *
 * <p>Furthermore, when `camunda.client.enabled=false`, the event might not be fired ever
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientCreatedEvent extends ApplicationEvent {

  public final KunpengClient client;

  public KunpengClientCreatedEvent(final Object source, final KunpengClient client) {
    super(source);
    this.client = client;
  }

  public KunpengClient getClient() {
    return client;
  }
}
