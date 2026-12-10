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
package com.anyilanxin.kunpeng.client.spring.annotation.customizer;

import com.anyilanxin.kunpeng.client.spring.annotation.JobWorker;
import com.anyilanxin.kunpeng.client.spring.annotation.value.JobWorkerValue;
import com.anyilanxin.kunpeng.client.spring.properties.PropertyBasedJobWorkerValueCustomizer;

/**
 * This interface could be used to customize the {@link JobWorker} annotation's values. Just
 * implement it and put it into to the {@link org.springframework.context.ApplicationContext} to
 * make it work. But be careful: these customizers are applied sequentially and if you need to
 * change the order of these customizers use the {@link org.springframework.core.annotation.Order}
 * annotation or the {@link org.springframework.core.Ordered} interface.
 *
 * @see PropertyBasedJobWorkerValueCustomizer
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface JobWorkerValueCustomizer {

  void customize(final JobWorkerValue jobWorkerValue);
}
