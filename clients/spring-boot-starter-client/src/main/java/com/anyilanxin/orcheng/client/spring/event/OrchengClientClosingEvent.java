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
package com.anyilanxin.orcheng.client.spring.event;

import com.anyilanxin.orcheng.client.OrchengClient;
import org.springframework.context.ApplicationEvent;

/**
 * Emitted when the orchengClient is about to close. Typically, during application shutdown, but
 * maybe more often in test case or never if the orchengClient is disabled, see {@link
 * OrchengClientCreatedEvent} for more details
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientClosingEvent extends ApplicationEvent {

  public final OrchengClient client;

  public OrchengClientClosingEvent(final Object source, final OrchengClient client) {
    super(source);
    this.client = client;
  }

  public OrchengClient getClient() {
    return client;
  }
}
