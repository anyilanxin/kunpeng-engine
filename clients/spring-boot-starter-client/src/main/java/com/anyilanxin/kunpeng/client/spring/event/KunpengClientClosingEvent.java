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
 * Emitted when the kunpengClient is about to close. Typically, during application shutdown, but
 * maybe more often in test case or never if the kunpengClient is disabled, see {@link
 * KunpengClientCreatedEvent} for more details
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientClosingEvent extends ApplicationEvent {

  public final KunpengClient client;

  public KunpengClientClosingEvent(final Object source, final KunpengClient client) {
    super(source);
    this.client = client;
  }

  public KunpengClient getClient() {
    return client;
  }
}
