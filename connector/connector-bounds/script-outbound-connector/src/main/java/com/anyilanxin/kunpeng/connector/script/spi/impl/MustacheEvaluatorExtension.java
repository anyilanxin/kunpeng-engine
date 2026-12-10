package com.anyilanxin.kunpeng.connector.script.spi.impl;

import com.anyilanxin.kunpeng.connector.script.ScriptConnectorInput.Type;
import com.anyilanxin.kunpeng.connector.script.ScriptTypeUtil;
import com.anyilanxin.kunpeng.connector.script.spi.ScriptEvaluatorExtension;
import com.samskivert.mustache.Mustache;
import com.samskivert.mustache.Template;
import java.util.Map;
import java.util.Set;

public class MustacheEvaluatorExtension implements ScriptEvaluatorExtension {
  @Override
  public Set<String> getEvaluatedLanguage() {
    return Set.of("mustache");
  }

  @Override
  public Object evaluateScript(Type script, Map<String, Object> context) {
    String loadedScript = ScriptTypeUtil.extractScript(script);
    final Template template = Mustache.compiler().compile(loadedScript);
    return template.execute(context);
  }
}
