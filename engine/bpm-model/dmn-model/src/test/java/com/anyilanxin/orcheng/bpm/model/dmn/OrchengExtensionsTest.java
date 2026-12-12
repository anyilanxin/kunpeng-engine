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
package com.anyilanxin.orcheng.bpm.model.dmn;

import com.anyilanxin.orcheng.bpm.model.dmn.instance.Decision;
import com.anyilanxin.orcheng.bpm.model.dmn.instance.Input;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import java.util.Arrays;
import java.util.Collection;

import static org.assertj.core.api.Assertions.assertThat;

@RunWith(Parameterized.class)
public class OrchengExtensionsTest {

  private final DmnModelInstance originalModelInstance;
  private DmnModelInstance modelInstance;

   @Parameters(name="Namespace: {0}")
   public static Collection<Object[]> parameters(){
     return Arrays.asList(new Object[][]{
         {Dmn.readModelFromStream(OrchengExtensionsTest.class.getResourceAsStream("OrchengExtensionsTest.dmn"))},
         // for compatibility reasons we gotta check the old namespace, too
         {Dmn.readModelFromStream(OrchengExtensionsTest.class.getResourceAsStream("OrchengExtensionsCompatibilityTest.dmn"))}
     });
   }

  public OrchengExtensionsTest(final DmnModelInstance originalModelInstance) {
    this.originalModelInstance = originalModelInstance;
  }

  @Before
  public void parseModel() {
    modelInstance = originalModelInstance.clone();

  }

  @Test
  public void testOrchengClauseOutput() {
    final Input input = modelInstance.getModelElementById("input");
    assertThat(input.getOrchengInputVariable()).isEqualTo("myVariable");
    input.setOrchengInputVariable("foo");
    assertThat(input.getOrchengInputVariable()).isEqualTo("foo");
  }

  @Test
  public void testOrchengHistoryTimeToLive() {
    final Decision decision = modelInstance.getModelElementById("decision");
    assertThat(decision.getOrchengHistoryTimeToLiveString()).isEqualTo("5");
    decision.setOrchengHistoryTimeToLiveString("6");
    assertThat(decision.getOrchengHistoryTimeToLiveString()).isEqualTo("6");
  }

  @Test
  public void testOrchengVersionTag() {
    final Decision decision = modelInstance.getModelElementById("decision");
    assertThat(decision.getVersionTag()).isEqualTo("1.0.0");
    decision.setVersionTag("1.1.0");
    assertThat(decision.getVersionTag()).isEqualTo("1.1.0");
  }

  @After
  public void validateModel() {
    Dmn.validateModel(modelInstance);
  }

}
