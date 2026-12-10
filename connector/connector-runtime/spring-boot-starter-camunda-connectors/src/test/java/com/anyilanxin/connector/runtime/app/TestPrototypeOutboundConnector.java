/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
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
package com.anyilanxin.connector.runtime.app;

import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.outbound.OutboundConnectorFunction;
import org.springframework.context.annotation.Scope;

/**
 * A prototype-scoped outbound connector fixture used to verify (#6961) that {@code
 * beanFactory.getBean(name, type)}-backed instance suppliers yield a genuinely fresh instance on
 * every call, rather than always returning one globally shared instance.
 */
@OutboundConnector(
    name = "TEST_PROTOTYPE",
    type = TestPrototypeOutboundConnector.TYPE,
    inputVariables = {})
@Scope("prototype")
public class TestPrototypeOutboundConnector implements OutboundConnectorFunction {

  public static final String TYPE = "io.camunda:test-outbound-prototype:1";

  @Override
  public Object execute(OutboundConnectorContext context) {
    return null;
  }
}
