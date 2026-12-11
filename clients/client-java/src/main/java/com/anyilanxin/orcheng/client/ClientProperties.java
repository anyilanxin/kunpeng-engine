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

import java.net.URI;
import java.time.Duration;
import java.util.List;

public final class ClientProperties {

  /**
   * @see OrchengClientBuilder#applyEnvironmentVariableOverrides(boolean)
   */
  public static final String APPLY_ENVIRONMENT_VARIABLES_OVERRIDES =
      "orcheng.client.applyEnvironmentVariableOverrides";

  /**
   * @see OrchengClientBuilder#grpcAddress(URI)
   */
  public static final String GRPC_ADDRESS = "orcheng.client.gateway.grpc.address";

  /**
   * @see OrchengClientBuilder#gatewayDiscover(Duration)
   */
  public static final String GATEWAY_DISCOVER = "orcheng.client.gateway.discover";

  /**
   * @see OrchengClientBuilder#gatewayLoadQuery(Duration)
   */
  public static final String GATEWAY_LOAD_QUERY = "orcheng.client.gateway.loadQuery";

  /**
   * @see OrchengClientBuilder#defaultTenantId(String)
   */
  public static final String DEFAULT_TENANT_ID = "orcheng.client.tenantId";

  /**
   * @see OrchengClientBuilder#language(com.anyilanxin.orcheng.protocol.common.LanguageType)
   */
  public static final String LANGUAGE = "orcheng.client.language";

  /**
   * @see OrchengClientBuilder#defaultJobWorkerTenantIds(List)
   */
  public static final String DEFAULT_JOB_WORKER_TENANT_IDS = "orcheng.client.worker.tenantIds";

  /**
   * @see OrchengClientBuilder#numJobWorkerExecutionThreads(int)
   */
  public static final String JOB_WORKER_EXECUTION_THREADS = "orcheng.client.worker.threads";

  /**
   * @see OrchengClientBuilder#defaultJobWorkerMaxJobsActive(int)
   */
  public static final String JOB_WORKER_MAX_JOBS_ACTIVE = "orcheng.client.worker.maxJobsActive";

  /**
   * @see OrchengClientBuilder#defaultJobWorkerName(String)
   */
  public static final String DEFAULT_JOB_WORKER_NAME = "orcheng.client.worker.name";

  /**
   * @see OrchengClientBuilder#defaultJobTimeout(Duration)
   */
  public static final String DEFAULT_JOB_TIMEOUT = "orcheng.client.job.timeout";

  /**
   * @see OrchengClientBuilder#defaultJobPollInterval(Duration)
   */
  public static final String DEFAULT_JOB_POLL_INTERVAL = "orcheng.client.job.pollinterval";

  /**
   * @see OrchengClientBuilder#defaultRequestTimeout(Duration)
   */
  public static final String DEFAULT_REQUEST_TIMEOUT = "orcheng.client.requestTimeout";

  /**
   * @see OrchengClientBuilder#usePlaintext()
   */
  public static final String USE_PLAINTEXT_CONNECTION = "orcheng.client.security.plaintext";

  /**
   * @see OrchengClientBuilder#caCertificatePath(String)
   */
  public static final String CA_CERTIFICATE_PATH = "orcheng.client.security.certpath";

  /**
   * @see OrchengClientBuilder#keepAlive(Duration)
   */
  public static final String KEEP_ALIVE = "orcheng.client.keepalive";

  /**
   * @see OrchengClientBuilder#overrideAuthority(String)
   */
  public static final String OVERRIDE_AUTHORITY = "orcheng.client.overrideauthority";

  /**
   * @see OrchengClientBuilder#maxMessageSize(int) (String)
   */
  public static final String MAX_MESSAGE_SIZE = "orcheng.client.maxMessageSize";

  /**
   * @see OrchengClientBuilder#maxMetadataSize(int)
   */
  public static final String MAX_METADATA_SIZE = "orcheng.client.maxMetadataSize";

  /**
   * @see OrchengClientBuilder#defaultJobWorkerStreamEnabled(boolean)
   */
  public static final String STREAM_ENABLED = "orcheng.client.worker.stream.enabled";

  /**
   * @see OrchengClientBuilder#useDefaultRetryPolicy(boolean)
   */
  public static final String USE_DEFAULT_RETRY_POLICY = "orcheng.client.useDefaultRetryPolicy";

  private ClientProperties() {}
}
