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

import com.anyilanxin.orcheng.client.command.CredentialsProvider;
import com.anyilanxin.orcheng.client.command.JsonMapper;
import com.anyilanxin.orcheng.protocol.common.LanguageType;
import io.grpc.ClientInterceptor;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;

public interface OrchengClientConfiguration {
  URI getGrpcAddress();

  Duration getGatewayDiscover();

  /**
   * Period at which the client polls each discovered gateway for its active-connection count via
   * the {@code QueryGatewayLoad} RPC. The first poll fires immediately on channel startup and
   * whenever a new gateway is discovered. Defaults to 10 seconds.
   */
  Duration getGatewayLoadQuery();

  boolean isPlaintextConnectionEnabled();

  String getCaCertificatePath();

  Duration getKeepAlive();

  JsonMapper getJsonMapper();

  /**
   * @see OrchengClientBuilder#credentialsProvider(CredentialsProvider)
   */
  CredentialsProvider getCredentialsProvider();

  /**
   * @see OrchengClientBuilder#authorizationMetadataProvider(AuthorizationMetadataProvider)
   */
  AuthorizationMetadataProvider getAuthorizationMetadataProvider();

  /**
   * @see OrchengClientBuilder#authorizationTokenProvider(AuthorizationTokenProvider)
   */
  AuthorizationTokenProvider getAuthorizationTokenProvider();

  /**
   * @see OrchengClientBuilder#language(LanguageType)
   */
  LanguageType getLanguage();

  /**
   * @see OrchengClientBuilder#defaultTenantId(String)
   */
  String getDefaultTenantId();

  String getOverrideAuthority();

  /**
   * @see OrchengClientBuilder#defaultRequestTimeout(Duration)
   */
  Duration getDefaultRequestTimeout();

  /**
   * @see OrchengClientBuilder#withInterceptors(ClientInterceptor...)
   */
  List<ClientInterceptor> getInterceptors();

  int getMaxMessageSize();

  int getMaxMetadataSize();

  boolean useDefaultRetryPolicy();

  /**
   * @see OrchengClientBuilder#defaultJobWorkerTenantIds(List)
   */
  List<String> getDefaultJobWorkerTenantIds();

  /**
   * @see OrchengClientBuilder#numJobWorkerExecutionThreads(int)
   */
  int getNumJobWorkerExecutionThreads();

  /**
   * @see OrchengClientBuilder#defaultJobWorkerMaxJobsActive(int)
   */
  int getDefaultJobWorkerMaxJobsActive();

  /**
   * @see OrchengClientBuilder#jobWorkerExecutor(ScheduledExecutorService)
   */
  ScheduledExecutorService jobWorkerExecutor();

  /**
   * @see OrchengClientBuilder#jobWorkerExecutor(ScheduledExecutorService, boolean)
   */
  boolean ownsJobWorkerExecutor();

  /**
   * @see OrchengClientBuilder#defaultJobWorkerName(String)
   */
  String getDefaultJobWorkerName();

  /**
   * @see OrchengClientBuilder#defaultJobWorkerStreamEnabled(boolean)
   */
  boolean getDefaultJobWorkerStreamEnabled();

  /**
   * @see OrchengClientBuilder#defaultJobTimeout(Duration)
   */
  Duration getDefaultJobTimeout();

  /**
   * @see OrchengClientBuilder#defaultJobPollInterval(Duration)
   */
  Duration getDefaultJobPollInterval();
}
