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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ClientLoggers {

  public static final Logger JOB_POLLER_LOGGER =
      LoggerFactory.getLogger("com.anyilanxin.orcheng.client.job.poller");
  public static final Logger JOB_WORKER_LOGGER =
      LoggerFactory.getLogger("com.anyilanxin.orcheng.client.job.worker");
  public static final Logger LOGGER = LoggerFactory.getLogger("com.anyilanxin.orcheng.client");
  public static final Logger GATEWAY_DISCOVER_LOGGER =
      LoggerFactory.getLogger("com.anyilanxin.orcheng.client.gateway.discover");
}
