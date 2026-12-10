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
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.SmartLifecycle;

/**
 * 客户端生命周期事件发布器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengLifecycleEventProducer implements SmartLifecycle {

  protected boolean running = false;

  private final ApplicationEventPublisher publisher;

  private final KunpengClient client;

  public KunpengLifecycleEventProducer(
      final KunpengClient client, final ApplicationEventPublisher publisher) {
    this.client = client;
    this.publisher = publisher;
  }

  @Override
  public void start() {
    publisher.publishEvent(new KunpengClientCreatedEvent(this, client));
    running = true;
  }

  @Override
  public void stop() {
    publisher.publishEvent(new KunpengClientClosingEvent(this, client));
    running = false;
  }

  @Override
  public boolean isRunning() {
    return running;
  }
}
