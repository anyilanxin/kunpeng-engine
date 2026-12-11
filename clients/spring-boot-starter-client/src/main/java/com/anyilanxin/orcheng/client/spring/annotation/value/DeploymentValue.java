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
package com.anyilanxin.orcheng.client.spring.annotation.value;

import com.anyilanxin.orcheng.client.spring.bean.ClassInfo;
import java.util.List;
import java.util.Objects;

/**
 * 部署注解值信息。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class DeploymentValue implements OrchengAnnotationValue<ClassInfo> {

  private final List<String> resources;

  private final ClassInfo beanInfo;

  private DeploymentValue(final List<String> resources, final ClassInfo beanInfo) {
    this.resources = resources;
    this.beanInfo = beanInfo;
  }

  public List<String> getResources() {
    return resources;
  }

  @Override
  public ClassInfo getBeanInfo() {
    return beanInfo;
  }

  @Override
  public int hashCode() {
    return Objects.hash(resources, beanInfo);
  }

  @Override
  public boolean equals(final Object o) {
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    final DeploymentValue that = (DeploymentValue) o;
    return Objects.equals(resources, that.resources) && Objects.equals(beanInfo, that.beanInfo);
  }

  @Override
  public String toString() {
    return "DeploymentValue{" + "resources=" + resources + ", beanInfo=" + beanInfo + '}';
  }

  public static DeploymentValueBuilder builder() {
    return new DeploymentValueBuilder();
  }

  public static final class DeploymentValueBuilder {

    private List<String> resources;
    private ClassInfo beanInfo;

    private DeploymentValueBuilder() {}

    public DeploymentValueBuilder resources(final List<String> resources) {
      this.resources = resources;
      return this;
    }

    public DeploymentValueBuilder beanInfo(final ClassInfo beanInfo) {
      this.beanInfo = beanInfo;
      return this;
    }

    public DeploymentValue build() {
      return new DeploymentValue(resources, beanInfo);
    }
  }
}
