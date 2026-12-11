/*
 * Copyright © 2017 camunda services GmbH (info@camunda.com)
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.orcheng.client;

import com.anyilanxin.orcheng.client.command.CommandWithTenantStep;
import com.anyilanxin.orcheng.client.command.CredentialsProvider;
import com.anyilanxin.orcheng.client.command.JsonMapper;
import com.anyilanxin.orcheng.client.command.job.worker.JobHandler;
import com.anyilanxin.orcheng.protocol.common.LanguageType;
import io.grpc.ClientInterceptor;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ScheduledExecutorService;

/** A builder to create a {@link OrchengClient}. */
public interface OrchengClientBuilder {

  /**
   * Sets all the properties from a {@link Properties} object. Can be used to configure the client
   * from a properties file.
   *
   * <p>See {@link ClientProperties} for valid property names.
   */
  OrchengClientBuilder withProperties(Properties properties);

  /**
   * Allows to disable the mechanism to override some properties by ENVIRONMENT VARIABLES. This is
   * useful if a client shall be constructed for test cases or in an environment that wants to fully
   * control properties (like Spring Boot).
   *
   * <p>The default value is <code>true</code>.
   */
  OrchengClientBuilder applyEnvironmentVariableOverrides(
      final boolean applyEnvironmentVariableOverrides);

  /**
   * @param grpcAddress the gRPC address of a gateway that the client can connect to. The address
   *     must be an absolute URL, including the scheme.
   *     <p>The default value is {@code https://0.0.0.0:24108}.
   */
  OrchengClientBuilder grpcAddress(URI grpcAddress);

  /**
   * Period at which the client polls the gateway cluster for the current gateway list. Defaults to
   * 10 seconds. The first discovery fires immediately on channel startup.
   */
  OrchengClientBuilder gatewayDiscover(Duration gatewayDiscover);

  /**
   * Period at which the client polls each gateway for its active-connection count via the gateway
   * load RPC. Defaults to 10 seconds. The first poll fires immediately on channel startup and
   * whenever a new gateway is discovered.
   */
  OrchengClientBuilder gatewayLoadQuery(Duration gatewayLoadQuery);

  /**
   * @param tenantId the tenant identifier which is used for tenant-aware commands when no tenant
   *     identifier is set. The default value is {@link
   *     CommandWithTenantStep#DEFAULT_TENANT_IDENTIFIER}.
   */
  OrchengClientBuilder defaultTenantId(String tenantId);

  /**
   * @param tenantIds the tenant identifiers which are used for job-activation commands when no
   *     tenant identifiers are set. The default value contains only {@link
   *     CommandWithTenantStep#DEFAULT_TENANT_IDENTIFIER}.
   */
  OrchengClientBuilder defaultJobWorkerTenantIds(List<String> tenantIds);

  /**
   * @param maxJobsActive Default value for {@link JobWorkerBuilderStep3#maxJobsActive(int)}.
   *     Default value is 32.
   */
  OrchengClientBuilder defaultJobWorkerMaxJobsActive(int maxJobsActive);

  /**
   * @param numThreads The number of threads for invocation of job workers. Setting this value to 0
   *     effectively disables subscriptions and workers. Default value is 1.
   */
  OrchengClientBuilder numJobWorkerExecutionThreads(int numThreads);

  /**
   * Identical behavior as {@link #jobWorkerExecutor(ScheduledExecutorService, boolean)}, but taking
   * ownership of the executor by default. This means the given executor is closed when the client
   * is closed.
   *
   * @param executor an executor service to use when invoking job workers
   * @see #jobWorkerExecutor(ScheduledExecutorService, boolean)
   */
  default OrchengClientBuilder jobWorkerExecutor(final ScheduledExecutorService executor) {
    return jobWorkerExecutor(executor, true);
  }

  /**
   * Allows passing a custom executor service that will be shared by all job workers created via
   * this client.
   *
   * <p>Polling and handling jobs (e.g. via {@link JobHandler} will all be invoked on this executor.
   *
   * <p>When non-null, this setting override {@link #numJobWorkerExecutionThreads(int)}.
   *
   * @param executor an executor service to use when invoking job workers
   * @param takeOwnership if true, the executor will be closed when the client is closed. otherwise,
   *     it's up to the caller to manage its lifecycle
   */
  OrchengClientBuilder jobWorkerExecutor(
      final ScheduledExecutorService executor, final boolean takeOwnership);

  /**
   * The name of the worker which is used when none is set for a job worker. Default is 'default'.
   */
  OrchengClientBuilder defaultJobWorkerName(String workerName);

  /** The timeout which is used when none is provided for a job worker. Default is 5 minutes. */
  OrchengClientBuilder defaultJobTimeout(Duration timeout);

  /**
   * The interval which a job worker is periodically polling for new jobs. Default is 100
   * milliseconds.
   */
  OrchengClientBuilder defaultJobPollInterval(Duration pollInterval);

  /** The request timeout used if not overridden by the command. Default is 10 seconds. */
  OrchengClientBuilder defaultRequestTimeout(Duration requestTimeout);

  /** Use a plaintext connection between the client and the gateway. */
  OrchengClientBuilder usePlaintext();

  /**
   * Path to a root CA certificate to be used instead of the certificate in the default default
   * store.
   */
  OrchengClientBuilder caCertificatePath(String certificatePath);

  /**
   * A custom {@link CredentialsProvider} which will be used to apply authentication credentials to
   * requests.
   */
  OrchengClientBuilder credentialsProvider(CredentialsProvider credentialsProvider);

  /**
   * Registers the authorization metadata provider, resolved and attached as the {@code
   * x-authorization-metadata} header on every command send (in the sending thread).
   *
   * @param authorizationMetadataProvider the provider for per-call operator identity
   * @return the builder for this client
   */
  OrchengClientBuilder authorizationMetadataProvider(
      AuthorizationMetadataProvider authorizationMetadataProvider);

  /**
   * Registers the OAuth2 token provider, resolved and attached as the {@code Authorization: Bearer}
   * header on every command send; token-to-identity conversion happens gateway-side.
   *
   * @param authorizationTokenProvider the provider for per-call bearer token
   * @return the builder for this client
   */
  OrchengClientBuilder authorizationTokenProvider(
      AuthorizationTokenProvider authorizationTokenProvider);

  /**
   * 客户端全局请求语言：构建后经 channel 级拦截器把 {@code x-orcheng-language} 头附着到本客户端发出的每个 gRPC
   * 调用（全部命令与未来命令零改动覆盖），网关转写进命令元数据随日志流转；不设置（或 UNSET）不发头，消费端按集群兜底语言处理。
   *
   * @param language the request language for every call of this client
   * @return the builder for this client
   */
  OrchengClientBuilder language(LanguageType language);

  /** Time interval between keep alive messages sent to the gateway. The default is 45 seconds. */
  OrchengClientBuilder keepAlive(Duration keepAlive);

  /**
   * Custom implementations of the gRPC {@code ClientInterceptor} middleware API. The interceptors
   * will be applied to every gRPC call that the client makes. More details can be found at {@link
   * https://grpc.io/docs/guides/interceptors/}.
   */
  OrchengClientBuilder withInterceptors(ClientInterceptor... interceptor);

  OrchengClientBuilder withJsonMapper(JsonMapper jsonMapper);

  /**
   * Overrides the authority used with TLS virtual hosting. Specifically, to override hostname
   * verification in the TLS handshake. It does not change what host is actually connected to.
   *
   * <p>This method is intended for testing, but may safely be used outside of tests as an
   * alternative to DNS overrides.
   *
   * <p>This setting does nothing if a {@link #usePlaintext() plaintext} connection is used.
   *
   * @param authority The alternative authority to use, commonly in the form <code>host</code> or
   *     <code>host:port</code>
   * @apiNote For the full definition of authority see [RFC 2396: Uniform Resource Identifiers
   *     (URI): Generic Syntax](http://www.ietf.org/rfc/rfc2396.txt)
   */
  OrchengClientBuilder overrideAuthority(String authority);

  /**
   * A custom maxMessageSize allows the client to receive larger or smaller responses from orcheng.
   * Technically, it specifies the maxInboundMessageSize of the gRPC channel. The default is 5242880
   * = 5MB.
   */
  OrchengClientBuilder maxMessageSize(int maxSize);

  /**
   * A custom maxMetadataSize allows the client to receive larger or smaller response headers from
   * orcheng。技术上说, it specifies the maxInboundMetadataSize of the gRPC channel. The default is 16384
   * = 16KB .
   */
  OrchengClientBuilder maxMetadataSize(int maxSize);

  /**
   * A custom streamEnabled allows the client to use job stream instead of job poll. The default
   * value is set as enabled.
   */
  OrchengClientBuilder defaultJobWorkerStreamEnabled(boolean streamEnabled);

  /**
   * If enabled, the client will make use of the default retry policy defined. False by default.
   *
   * <p>NOTE: the default retry policy is taken from the {@code gateway-service-config.json} in the
   * orcheng gateway 协议包内的 {@code gateway-service-config.json}.
   */
  OrchengClientBuilder useDefaultRetryPolicy(final boolean useDefaultRetryPolicy);

  /**
   * @return a new {@link OrchengClient} with the provided configuration options.
   */
  OrchengClient build();
}
