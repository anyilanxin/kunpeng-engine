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
package com.anyilanxin.kunpeng.client.spring.jobhandling.parameter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anyilanxin.kunpeng.client.command.JsonMapper;
import com.anyilanxin.kunpeng.client.command.job.ActivatedJob;
import com.anyilanxin.kunpeng.client.command.job.worker.JobClient;
import com.anyilanxin.kunpeng.client.spring.annotation.CustomHeaders;
import com.anyilanxin.kunpeng.client.spring.annotation.Variable;
import com.anyilanxin.kunpeng.client.spring.annotation.VariablesAsType;
import com.anyilanxin.kunpeng.client.spring.bean.ClassInfo;
import com.anyilanxin.kunpeng.client.spring.bean.ParameterInfo;
import java.lang.reflect.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * {@link DefaultParameterResolverStrategy} 按参数类型/注解选择解析器测试
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class DefaultParameterResolverStrategyTest {

  @SuppressWarnings("unused")
  static class Fixture {
    public void withJobClient(final JobClient client) {}

    public void withActivatedJob(final ActivatedJob job) {}

    public void withVariable(@Variable(name = "orderId") final String orderId) {}

    public void withVariablesAsType(@VariablesAsType final OrderPojo pojo) {}

    public void withCustomHeaders(@CustomHeaders final java.util.Map<String, String> headers) {}

    public void withPlainParameter(final String plain) {}
  }

  record OrderPojo(String orderId, int amount) {}

  private DefaultParameterResolverStrategy strategy;

  @BeforeEach
  void setUp() {
    strategy = new DefaultParameterResolverStrategy(mockJsonMapper());
  }

  private static JsonMapper mockJsonMapper() {
    return org.mockito.Mockito.mock(JsonMapper.class);
  }

  private ParameterInfo parameterOf(final String methodName) throws Exception {
    final Method method = Fixture.class.getDeclaredMethod(methodName, parameterTypes(methodName));
    final var classInfo = ClassInfo.builder().bean(new Fixture()).beanName("fixture").build();
    return classInfo.toMethodInfo(method).getParameters().get(0);
  }

  private static Class<?>[] parameterTypes(final String methodName) throws Exception {
    for (final Method method : Fixture.class.getDeclaredMethods()) {
      if (method.getName().equals(methodName)) {
        return method.getParameterTypes();
      }
    }
    throw new NoSuchMethodException(methodName);
  }

  @Test
  void shouldResolveJobClientParameter() throws Exception {
    assertThat(strategy.createResolver(parameterOf("withJobClient")))
        .isInstanceOf(JobClientParameterResolver.class);
  }

  @Test
  void shouldResolveActivatedJobParameter() throws Exception {
    assertThat(strategy.createResolver(parameterOf("withActivatedJob")))
        .isInstanceOf(ActivatedJobParameterResolver.class);
  }

  @Test
  void shouldResolveAnnotatedVariableParameter() throws Exception {
    assertThat(strategy.createResolver(parameterOf("withVariable")))
        .isInstanceOf(VariableResolver.class);
  }

  @Test
  void shouldResolveVariablesAsTypeParameter() throws Exception {
    assertThat(strategy.createResolver(parameterOf("withVariablesAsType")))
        .isInstanceOf(VariablesAsTypeResolver.class);
  }

  @Test
  void shouldResolveCustomHeadersParameter() throws Exception {
    assertThat(strategy.createResolver(parameterOf("withCustomHeaders")))
        .isInstanceOf(CustomHeadersResolver.class);
  }

  @Test
  void shouldRejectPlainParameterWithoutAnnotation() throws Exception {
    assertThatThrownBy(() -> strategy.createResolver(parameterOf("withPlainParameter")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Could not create parameter resolver");
  }
}
