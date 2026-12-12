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
package com.anyilanxin.orcheng.client.spring.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/**
 * 连接安全模式推导测试：显式 {@code orcheng.client.plaintext} 属性最高优先，未配置时按
 * {@code grpc-address} 的 scheme 推导（http 明文 / https TLS）。
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
class SpringOrchengClientConfigurationPlaintextTest {

  private static SpringOrchengClientConfiguration configuration(
      final OrchengClientProperties properties) {
    return new SpringOrchengClientConfiguration(
        properties, null, java.util.List.of(), null, null, emptyProvider(), emptyProvider());
  }

  @SuppressWarnings("unchecked")
  private static <T> ObjectProvider<T> emptyProvider() {
    // mock 默认对 getIfAvailable() 返回 null，恰好模拟"无该 bean"
    return org.mockito.Mockito.mock(ObjectProvider.class);
  }

  @Test
  void shouldUsePlaintextForHttpSchemeWhenPropertyNotConfigured() {
    final var properties = new OrchengClientProperties();
    properties.setGrpcAddress(URI.create("http://127.0.0.1:24108"));

    assertThat(configuration(properties).isPlaintextConnectionEnabled()).isTrue();
  }

  @Test
  void shouldUseTlsForHttpsSchemeWhenPropertyNotConfigured() {
    final var properties = new OrchengClientProperties();
    properties.setGrpcAddress(URI.create("https://127.0.0.1:24108"));

    assertThat(configuration(properties).isPlaintextConnectionEnabled()).isFalse();
  }

  @Test
  void shouldFallBackToTlsWhenAddressNotConfigured() {
    assertThat(configuration(new OrchengClientProperties()).isPlaintextConnectionEnabled())
        .isFalse();
  }

  @Test
  void shouldLetExplicitPropertyOverrideScheme() {
    final var tlsOverHttp = new OrchengClientProperties();
    tlsOverHttp.setGrpcAddress(URI.create("http://127.0.0.1:24108"));
    tlsOverHttp.setPlaintext(false);

    final var plaintextOverHttps = new OrchengClientProperties();
    plaintextOverHttps.setGrpcAddress(URI.create("https://127.0.0.1:24108"));
    plaintextOverHttps.setPlaintext(true);

    assertThat(configuration(tlsOverHttp).isPlaintextConnectionEnabled()).isFalse();
    assertThat(configuration(plaintextOverHttps).isPlaintextConnectionEnabled()).isTrue();
  }

  @Test
  void shouldRejectUnknownSchemeAtConstruction() {
    final var properties = new OrchengClientProperties();
    properties.setGrpcAddress(URI.create("tcp://127.0.0.1:24108"));

    assertThatThrownBy(() -> configuration(properties))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("scheme must be http or https");
  }
}
