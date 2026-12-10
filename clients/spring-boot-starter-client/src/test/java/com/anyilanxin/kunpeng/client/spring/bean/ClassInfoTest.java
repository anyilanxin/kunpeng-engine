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
package com.anyilanxin.kunpeng.client.spring.bean;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.stereotype.Component;

/**
 * {@link ClassInfo} 与 {@link MethodInfo} 基础行为测试
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class ClassInfoTest {

  @Component("myBean")
  static class Fixture {
    public void handle() {}
  }

  @Test
  void shouldExposeBeanAndBeanName() {
    final var fixture = new Fixture();
    final var classInfo = ClassInfo.builder().bean(fixture).beanName("myBean").build();

    assertThat(classInfo.getBean()).isSameAs(fixture);
    assertThat(classInfo.getBeanName()).isEqualTo("myBean");
  }

  @Test
  void shouldFindClassAnnotation() {
    final var classInfo =
        ClassInfo.builder().bean(new Fixture()).beanName("myBean").build();

    assertThat(classInfo.getAnnotation(Component.class))
        .hasValueSatisfying(component -> assertThat(component.value()).isEqualTo("myBean"));
    assertThat(classInfo.getAnnotation(Deprecated.class)).isEmpty();
  }

  @Test
  void shouldBuildMethodInfoWithParameters() throws Exception {
    final var classInfo =
        ClassInfo.builder().bean(new Fixture()).beanName("myBean").build();
    final var method = Fixture.class.getDeclaredMethod("handle");

    final var methodInfo = classInfo.toMethodInfo(method);

    assertThat(methodInfo.getBeanName()).isEqualTo("myBean");
    assertThat(methodInfo.getMethodName()).isEqualTo("handle");
    assertThat(methodInfo.getParameters()).isEmpty();
  }
}
