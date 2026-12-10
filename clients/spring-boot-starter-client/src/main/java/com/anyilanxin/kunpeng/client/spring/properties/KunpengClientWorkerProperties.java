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
package com.anyilanxin.kunpeng.client.spring.properties;

import java.util.HashMap;
import java.util.Map;
import org.springframework.boot.context.properties.NestedConfigurationProperty;

/**
 * worker 配置属性。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class KunpengClientWorkerProperties {
  @NestedConfigurationProperty
  private KunpengClientJobWorkerProperties defaults = new KunpengClientJobWorkerProperties(true);

  @NestedConfigurationProperty
  private Map<String, KunpengClientJobWorkerProperties> override = new HashMap<>();

  public KunpengClientJobWorkerProperties getDefaults() {
    return defaults;
  }

  public void setDefaults(final KunpengClientJobWorkerProperties defaults) {
    this.defaults = defaults;
  }

  public Map<String, KunpengClientJobWorkerProperties> getOverride() {
    return override;
  }

  public void setOverride(final Map<String, KunpengClientJobWorkerProperties> override) {
    this.override = override;
  }

  @Override
  public String toString() {
    return "KunpengClientWorkerProperties{"
        + "defaults="
        + defaults
        + ", override="
        + override
        + '}';
  }
}
