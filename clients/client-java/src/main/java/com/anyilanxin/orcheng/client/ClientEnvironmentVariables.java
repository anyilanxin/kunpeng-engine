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

public final class ClientEnvironmentVariables {
  public static final String PLAINTEXT_CONNECTION_VAR = "ORCHENG_INSECURE_CONNECTION";
  public static final String CA_CERTIFICATE_VAR = "ORCHENG_CA_CERTIFICATE_PATH";
  public static final String KEEP_ALIVE_VAR = "ORCHENG_KEEP_ALIVE";
  public static final String OVERRIDE_AUTHORITY_VAR = "ORCHENG_OVERRIDE_AUTHORITY";
  public static final String GATEWAY_DISCOVER_VAR = "ORCHENG_GATEWAY_DISCOVER";
  public static final String GATEWAY_LOAD_QUERY_VAR = "ORCHENG_GATEWAY_LOAD_QUERY";

  public static final String ORCHENG_CLIENT_WORKER_STREAM_ENABLED =
      "ORCHENG_CLIENT_WORKER_STREAM_ENABLED";
  public static final String REST_ADDRESS_VAR = "ORCHENG_REST_ADDRESS";
  public static final String GRPC_ADDRESS_VAR = "ORCHENG_GRPC_ADDRESS";
  public static final String PREFER_REST_VAR = "ORCHENG_PREFER_REST";
  public static final String DEFAULT_TENANT_ID_VAR = "ORCHENG_DEFAULT_TENANT_ID";
  public static final String LANGUAGE_VAR = "ORCHENG_CLIENT_LANGUAGE";
  public static final String DEFAULT_JOB_WORKER_TENANT_IDS_VAR =
      "ORCHENG_DEFAULT_JOB_WORKER_TENANT_IDS";
  public static final String USE_DEFAULT_RETRY_POLICY_VAR =
      "ORCHENG_CLIENT_USE_DEFAULT_RETRY_POLICY";

  /** OAuth Environment Variables */
  public static final String OAUTH_ENV_CLIENT_ID = "ORCHENG_CLIENT_ID";

  public static final String OAUTH_ENV_CLIENT_SECRET = "ORCHENG_CLIENT_SECRET";
  public static final String OAUTH_ENV_TOKEN_AUDIENCE = "ORCHENG_TOKEN_AUDIENCE";
  public static final String OAUTH_ENV_TOKEN_SCOPE = "ORCHENG_TOKEN_SCOPE";
  public static final String OAUTH_ENV_TOKEN_RESOURCE = "ORCHENG_TOKEN_RESOURCE";
  public static final String OAUTH_ENV_AUTHORIZATION_SERVER = "ORCHENG_AUTHORIZATION_SERVER_URL";
  public static final String OAUTH_ENV_SSL_CLIENT_KEYSTORE_PATH =
      "ORCHENG_SSL_CLIENT_KEYSTORE_PATH";
  public static final String OAUTH_ENV_SSL_CLIENT_KEYSTORE_SECRET =
      "ORCHENG_SSL_CLIENT_KEYSTORE_SECRET";
  public static final String OAUTH_ENV_SSL_CLIENT_KEYSTORE_KEY_SECRET =
      "ORCHENG_SSL_CLIENT_KEYSTORE_KEY_SECRET";
  public static final String OAUTH_ENV_SSL_CLIENT_TRUSTSTORE_PATH =
      "ORCHENG_SSL_CLIENT_TRUSTSTORE_PATH";
  public static final String OAUTH_ENV_SSL_CLIENT_TRUSTSTORE_SECRET =
      "ORCHENG_SSL_CLIENT_TRUSTSTORE_SECRET";
  public static final String OAUTH_ENV_CACHE_PATH = "ORCHENG_CLIENT_CONFIG_PATH";
  public static final String OAUTH_ENV_CONNECT_TIMEOUT = "ORCHENG_AUTH_CONNECT_TIMEOUT";
  public static final String OAUTH_ENV_READ_TIMEOUT = "ORCHENG_AUTH_READ_TIMEOUT";

  private ClientEnvironmentVariables() {}
}
