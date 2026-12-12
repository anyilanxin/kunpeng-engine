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

import com.anyilanxin.orcheng.client.spring.annotation.processor.OrchengClientLifecycleAware;
import java.util.Set;
import org.springframework.context.event.EventListener;

/**
 * 客户端事件监听器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class OrchengClientEventListener {

  private final Set<OrchengClientLifecycleAware> orchengClientLifecycleAwareSet;

  public OrchengClientEventListener(
      final Set<OrchengClientLifecycleAware> orchengClientLifecycleAwareSet) {
    this.orchengClientLifecycleAwareSet = orchengClientLifecycleAwareSet;
  }

  @EventListener
  public void handleStart(final OrchengClientCreatedEvent evt) {
    orchengClientLifecycleAwareSet.forEach(
        orchengClientLifecycleAware -> orchengClientLifecycleAware.onStart(evt.getClient()));
  }

  @EventListener
  public void handleStop(final OrchengClientClosingEvent evt) {
    orchengClientLifecycleAwareSet.forEach(
        orchengClientLifecycleAware -> orchengClientLifecycleAware.onStop(evt.getClient()));
  }
}
