/*
 * Copyright camunda-community-hub contributors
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
package com.anyilanxin.connector.script.outbound;

import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.outbound.OutboundConnectorFunction;
import com.anyilanxin.connector.generator.java.annotation.ElementTemplate;
import com.anyilanxin.connector.script.ScriptConnectorInput;
import com.anyilanxin.connector.script.ScriptEvaluator;

@OutboundConnector(
    type = ScriptOutboundFunction.SCRIPT_CONNECTOR_TYPE,
    name = "script-connector",
    inputVariables = {"script", "context"})
@ElementTemplate(
    id = ScriptOutboundFunction.SCRIPT_CONNECTOR_ID,
    name = "Script Connector",
    version = 1,
    inputDataClass = ScriptConnectorInput.class,
    description = "A connector to execute a script",
    icon = "script.svg")
public class ScriptOutboundFunction implements OutboundConnectorFunction {
  public static final String SCRIPT_CONNECTOR_ID = "com.anyilanxin.connector:script-connector";
  public static final int SCRIPT_CONNECTOR_VERSION = 1;
  public static final String SCRIPT_CONNECTOR_TYPE =
      SCRIPT_CONNECTOR_ID + ":" + SCRIPT_CONNECTOR_VERSION;

  private final ScriptEvaluator scriptEvaluator;

  public ScriptOutboundFunction() {
    this(new ScriptEvaluator());
  }

  public ScriptOutboundFunction(ScriptEvaluator scriptEvaluator) {
    this.scriptEvaluator = scriptEvaluator;
  }

  @Override
  public Object execute(OutboundConnectorContext outboundConnectorContext) {
    ScriptConnectorInput scriptConnectorInput =
        outboundConnectorContext.bindVariables(ScriptConnectorInput.class);
    return scriptEvaluator.evaluate(scriptConnectorInput.script(), scriptConnectorInput.context());
  }
}
