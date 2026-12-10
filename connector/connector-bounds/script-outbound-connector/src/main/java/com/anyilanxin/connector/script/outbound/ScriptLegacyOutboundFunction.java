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

import static java.util.Optional.*;

import com.anyilanxin.connector.api.annotation.OutboundConnector;
import com.anyilanxin.connector.api.outbound.OutboundConnectorContext;
import com.anyilanxin.connector.api.outbound.OutboundConnectorFunction;
import com.anyilanxin.connector.script.ScriptConnectorInput.Type.Embedded;
import com.anyilanxin.connector.script.ScriptEvaluator;
import java.util.Map;

@OutboundConnector(
    type = "script",
    name = "script-connector-legacy",
    inputVariables = {})
public class ScriptLegacyOutboundFunction implements OutboundConnectorFunction {
  private static final String PARAM_LANGUAGE = "language";
  private static final String PARAM_SCRIPT_FORMAT = "scriptFormat";
  private static final String PARAM_HEADER = "script";

  private final ScriptEvaluator scriptEvaluator = new ScriptEvaluator();

  @Override
  public Object execute(OutboundConnectorContext outboundConnectorContext) throws Exception {
    // do not leave behind the old party
    final Map<String, String> customHeaders =
        outboundConnectorContext.getJobContext().getCustomHeaders();
    final String language = getLanguage(customHeaders);
    final String script = getScript(customHeaders);

    final Map<String, Object> variables = getVariablesAsMap(outboundConnectorContext);

    return scriptEvaluator.evaluate(new Embedded(script, language), variables);
  }

  private String getLanguage(Map<String, String> customHeaders) {
    return ofNullable(customHeaders.get(PARAM_SCRIPT_FORMAT))
        .orElseGet(
            () ->
                ofNullable(customHeaders.get(PARAM_LANGUAGE))
                    .orElseThrow(
                        () ->
                            new RuntimeException(
                                String.format(
                                    "Missing required custom header '%s'", PARAM_LANGUAGE))));
  }

  private String getScript(Map<String, String> customHeaders) {
    return ofNullable(customHeaders.get(PARAM_HEADER))
        .orElseThrow(
            () ->
                new RuntimeException(
                    String.format("Missing required custom header '%s'", PARAM_HEADER)));
  }

  private Map<String, Object> getVariablesAsMap(OutboundConnectorContext outboundConnectorContext) {
    return (Map<String, Object>) outboundConnectorContext.bindVariables(Map.class);
  }
}
