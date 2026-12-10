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

import com.anyilanxin.kunpeng.client.spring.annotation.processor.KunpengClientLifecycleAware;
import java.util.Set;
import org.springframework.context.event.EventListener;

/**
 * 客户端事件监听器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientEventListener {

  private final Set<KunpengClientLifecycleAware> kunpengClientLifecycleAwareSet;

  public KunpengClientEventListener(
      final Set<KunpengClientLifecycleAware> kunpengClientLifecycleAwareSet) {
    this.kunpengClientLifecycleAwareSet = kunpengClientLifecycleAwareSet;
  }

  @EventListener
  public void handleStart(final KunpengClientCreatedEvent evt) {
    kunpengClientLifecycleAwareSet.forEach(
        kunpengClientLifecycleAware -> kunpengClientLifecycleAware.onStart(evt.getClient()));
  }

  @EventListener
  public void handleStop(final KunpengClientClosingEvent evt) {
    kunpengClientLifecycleAwareSet.forEach(
        kunpengClientLifecycleAware -> kunpengClientLifecycleAware.onStop(evt.getClient()));
  }
}
