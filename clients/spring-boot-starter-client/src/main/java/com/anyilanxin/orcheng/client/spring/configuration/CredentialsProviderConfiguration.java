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

import static java.util.Optional.ofNullable;

import com.anyilanxin.orcheng.client.command.CredentialsProvider;
import com.anyilanxin.orcheng.client.command.NoopCredentialsProvider;
import com.anyilanxin.orcheng.client.oauth.OAuthCredentialsProviderBuilder;
import com.anyilanxin.orcheng.client.spring.properties.OrchengClientProperties;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 凭据提供者装配配置。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@Configuration
public class CredentialsProviderConfiguration {
  private static final Logger LOG = LoggerFactory.getLogger(CredentialsProviderConfiguration.class);

  @Bean
  @ConditionalOnMissingBean
  public CredentialsProvider orchengClientCredentialsProvider(
      final OrchengClientProperties orchengClientProperties) {
    final var authMethod = orchengClientProperties.getAuth().getMethod();

    return authMethod == null
        ? new NoopCredentialsProvider()
        : switch (authMethod) {
          case oidc -> buildOAuthCredentialsProvider(orchengClientProperties);
          case none -> new NoopCredentialsProvider();
          // 本客户端未实现 basic 凭据提供者；静默降级为无认证会掩盖配置错误，明确失败
          case basic ->
              throw new IllegalStateException(
                  "Auth method 'basic' is not supported by this client; use 'oidc', 'none', or"
                      + " provide a custom CredentialsProvider bean");
        };
  }

  private CredentialsProvider buildOAuthCredentialsProvider(
      final OrchengClientProperties orchengClientProperties) {
    final OAuthCredentialsProviderBuilder credBuilder =
        CredentialsProvider.newCredentialsProviderBuilder()
            .applyEnvironmentOverrides(false)
            .clientId(orchengClientProperties.getAuth().getClientId())
            .clientSecret(orchengClientProperties.getAuth().getClientSecret())
            .audience(orchengClientProperties.getAuth().getAudience())
            .scope(orchengClientProperties.getAuth().getScope())
            .resource(orchengClientProperties.getAuth().getResource())
            .authorizationServerUrl(
                ofNullable(orchengClientProperties.getAuth().getTokenUrl())
                    .map(URI::toString)
                    .orElse(null))
            .credentialsCachePath(orchengClientProperties.getAuth().getCredentialsCachePath())
            .connectTimeout(orchengClientProperties.getAuth().getConnectTimeout())
            .readTimeout(orchengClientProperties.getAuth().getReadTimeout())
            .clientAssertionKeystorePath(
                orchengClientProperties.getAuth().getClientAssertion().getKeystorePath())
            .clientAssertionKeystorePassword(
                orchengClientProperties.getAuth().getClientAssertion().getKeystorePassword())
            .clientAssertionKeystoreKeyAlias(
                orchengClientProperties.getAuth().getClientAssertion().getKeystoreKeyAlias())
            .clientAssertionKeystoreKeyPassword(
                orchengClientProperties.getAuth().getClientAssertion().getKeystoreKeyPassword());

    maybeConfigureIdentityProviderSSLConfig(credBuilder, orchengClientProperties);
    return credBuilder.build();
  }

  private void maybeConfigureIdentityProviderSSLConfig(
      final OAuthCredentialsProviderBuilder builder,
      final OrchengClientProperties orchengClientProperties) {
    if (orchengClientProperties.getAuth().getKeystorePath() != null) {
      final Path keyStore = orchengClientProperties.getAuth().getKeystorePath();
      if (Files.exists(keyStore)) {
        LOG.debug("Using keystore {}", keyStore);
        builder.keystorePath(keyStore);
        builder.keystorePassword(orchengClientProperties.getAuth().getKeystorePassword());
        builder.keystoreKeyPassword(orchengClientProperties.getAuth().getKeystoreKeyPassword());
      } else {
        LOG.debug("Keystore {} not found", keyStore);
      }
    }

    if (orchengClientProperties.getAuth().getTruststorePath() != null) {
      final Path trustStore = orchengClientProperties.getAuth().getTruststorePath();
      if (Files.exists(trustStore)) {
        LOG.debug("Using truststore {}", trustStore);
        builder.truststorePath(trustStore);
        builder.truststorePassword(orchengClientProperties.getAuth().getTruststorePassword());
      } else {
        LOG.debug("Truststore {} not found", trustStore);
      }
    }
  }
}
