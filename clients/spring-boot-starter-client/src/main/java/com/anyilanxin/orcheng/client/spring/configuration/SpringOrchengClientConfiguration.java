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

import com.anyilanxin.orcheng.client.AuthorizationMetadataProvider;
import com.anyilanxin.orcheng.client.AuthorizationTokenProvider;
import com.anyilanxin.orcheng.client.OrchengClientBuilderImpl;
import com.anyilanxin.orcheng.client.OrchengClientConfiguration;
import com.anyilanxin.orcheng.client.command.CredentialsProvider;
import com.anyilanxin.orcheng.client.command.JsonMapper;
import com.anyilanxin.orcheng.client.spring.jobhandling.OrchengClientExecutorService;
import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import com.anyilanxin.orcheng.protocol.common.LanguageType;
import io.grpc.ClientInterceptor;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ScheduledExecutorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;

/**
 * Spring 客户端配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class SpringOrchengClientConfiguration implements OrchengClientConfiguration {
  public static final OrchengClientBuilderImpl DEFAULT =
      (OrchengClientBuilderImpl) new OrchengClientBuilderImpl().withProperties(new Properties());
  private static final Logger LOG = LoggerFactory.getLogger(SpringOrchengClientConfiguration.class);
  private final OrchengClientProperties orchengClientProperties;
  private final JsonMapper jsonMapper;
  private final List<ClientInterceptor> interceptors;
  private final OrchengClientExecutorService orchengClientExecutorService;
  private final CredentialsProvider credentialsProvider;
  private final AuthorizationMetadataProvider authorizationMetadataProvider;
  private final AuthorizationTokenProvider authorizationTokenProvider;
  private final boolean plaintext;

  public SpringOrchengClientConfiguration(
      final OrchengClientProperties orchengClientProperties,
      final JsonMapper jsonMapper,
      final List<ClientInterceptor> interceptors,
      final OrchengClientExecutorService orchengClientExecutorService,
      final CredentialsProvider credentialsProvider,
      final ObjectProvider<AuthorizationMetadataProvider> authorizationMetadataProvider,
      final ObjectProvider<AuthorizationTokenProvider> authorizationTokenProvider) {
    this.orchengClientProperties = orchengClientProperties;
    this.jsonMapper = jsonMapper;
    this.interceptors = interceptors;
    this.orchengClientExecutorService = orchengClientExecutorService;
    this.credentialsProvider = credentialsProvider;
    this.authorizationMetadataProvider = authorizationMetadataProvider.getIfAvailable();
    this.authorizationTokenProvider = authorizationTokenProvider.getIfAvailable();
    plaintext = resolvePlaintext(orchengClientProperties);
  }

  private static <T> T propertyOrDefault(final T property, final T defaultValue) {
    if (property == null) {
      return defaultValue;
    }
    return property;
  }

  /**
   * 连接安全模式解析：显式 {@code orcheng.client.plaintext} 属性最高优先；未配置时按 {@code grpc-address} 的 scheme
   * 推导——{@code http} 明文、{@code https} TLS（地址未配置时回落 默认地址 {@code https}）。其余 scheme 直接拒绝，不在建链后才暴露。
   */
  private static boolean resolvePlaintext(final OrchengClientProperties properties) {
    final Boolean explicit = properties.getPlaintext();
    if (explicit != null) {
      return explicit;
    }
    final URI grpcAddress =
        propertyOrDefault(properties.getGrpcAddress(), DEFAULT.getGrpcAddress());
    final String scheme = grpcAddress.getScheme();
    if ("https".equalsIgnoreCase(scheme)) {
      return false;
    }
    if ("http".equalsIgnoreCase(scheme)) {
      return true;
    }
    throw new IllegalArgumentException(
        "orcheng.client.grpc-address scheme must be http or https but was: " + grpcAddress);
  }

  @Override
  public URI getGrpcAddress() {
    return propertyOrDefault(orchengClientProperties.getGrpcAddress(), DEFAULT.getGrpcAddress());
  }

  @Override
  public Duration getGatewayDiscover() {
    return propertyOrDefault(
        orchengClientProperties.getGatewayDiscover(), DEFAULT.getGatewayDiscover());
  }

  @Override
  public Duration getGatewayLoadQuery() {
    return propertyOrDefault(
        orchengClientProperties.getGatewayLoadQuery(), DEFAULT.getGatewayLoadQuery());
  }

  @Override
  public String getDefaultTenantId() {
    return orchengClientProperties.getTenantId();
  }

  @Override
  public List<String> getDefaultJobWorkerTenantIds() {
    return orchengClientProperties.getWorker().getDefaults().getTenantIds();
  }

  @Override
  public int getNumJobWorkerExecutionThreads() {
    return orchengClientProperties.getExecutionThreads();
  }

  @Override
  public int getDefaultJobWorkerMaxJobsActive() {
    return orchengClientProperties.getWorker().getDefaults().getMaxJobsActive();
  }

  @Override
  public String getDefaultJobWorkerName() {
    return orchengClientProperties.getWorker().getDefaults().getName();
  }

  @Override
  public Duration getDefaultJobTimeout() {
    return orchengClientProperties.getWorker().getDefaults().getTimeout();
  }

  @Override
  public Duration getDefaultJobPollInterval() {
    return orchengClientProperties.getWorker().getDefaults().getPollInterval();
  }

  @Override
  public Duration getDefaultRequestTimeout() {
    return orchengClientProperties.getRequestTimeout();
  }

  @Override
  public boolean isPlaintextConnectionEnabled() {
    return plaintext;
  }

  @Override
  public String getCaCertificatePath() {
    return orchengClientProperties.getCaCertificatePath();
  }

  @Override
  public CredentialsProvider getCredentialsProvider() {
    return credentialsProvider;
  }

  @Override
  public AuthorizationMetadataProvider getAuthorizationMetadataProvider() {
    return authorizationMetadataProvider;
  }

  @Override
  public AuthorizationTokenProvider getAuthorizationTokenProvider() {
    return authorizationTokenProvider;
  }

  @Override
  public LanguageType getLanguage() {
    // 属性值即语言 tag（zh-CN/zh-TW/en），非法值启动即失败（不静默兜底）；未配置为 UNSET（不发头）
    final String language = orchengClientProperties.getLanguage();
    return language == null || language.isBlank()
        ? LanguageType.UNSET
        : LanguageType.fromTag(language);
  }

  @Override
  public Duration getKeepAlive() {
    return orchengClientProperties.getKeepAlive();
  }

  @Override
  public List<ClientInterceptor> getInterceptors() {
    return interceptors;
  }

  @Override
  public JsonMapper getJsonMapper() {
    return jsonMapper;
  }

  @Override
  public String getOverrideAuthority() {
    return orchengClientProperties.getOverrideAuthority();
  }

  @Override
  public int getMaxMessageSize() {
    return Math.toIntExact(orchengClientProperties.getMaxMessageSize().toBytes());
  }

  @Override
  public int getMaxMetadataSize() {
    return Math.toIntExact(orchengClientProperties.getMaxMetadataSize().toBytes());
  }

  @Override
  public ScheduledExecutorService jobWorkerExecutor() {
    return orchengClientExecutorService.get();
  }

  @Override
  public boolean ownsJobWorkerExecutor() {
    return orchengClientExecutorService.isOwnedByClient();
  }

  @Override
  public boolean getDefaultJobWorkerStreamEnabled() {
    // 三态解析: 属性未配置时 defaults 保持 null（注解显式声明放行不被覆盖）, 此处回落客户端级默认
    final Boolean configured = orchengClientProperties.getWorker().getDefaults().getStreamEnabled();
    return configured != null ? configured : OrchengClientBuilderImpl.DEFAULT_STREAM_ENABLED;
  }

  @Override
  public boolean useDefaultRetryPolicy() {
    return false;
  }

  @Override
  public String toString() {
    return "OrchengClientConfigurationImpl{"
        + "orchengClientProperties="
        + orchengClientProperties
        + ", jsonMapper="
        + jsonMapper
        + ", interceptors="
        + interceptors
        + ", orchengClientExecutorService="
        + orchengClientExecutorService
        + ", credentialsProvider="
        + (credentialsProvider == null ? "null" : credentialsProvider.getClass())
        + ", plaintext="
        + plaintext
        + '}';
  }
}
