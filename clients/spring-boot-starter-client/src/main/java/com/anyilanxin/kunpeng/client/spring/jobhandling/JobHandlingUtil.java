/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Software distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.kunpeng.client.spring.jobhandling;

import com.anyilanxin.kunpeng.client.command.CommandWithVariables;
import com.anyilanxin.kunpeng.client.spring.annotation.value.JobWorkerValue;
import com.anyilanxin.kunpeng.client.spring.exception.JobError;
import com.anyilanxin.kunpeng.client.spring.jobhandling.parameter.ParameterResolver;
import com.anyilanxin.kunpeng.client.spring.jobhandling.parameter.ParameterResolverStrategy;
import com.anyilanxin.kunpeng.client.spring.jobhandling.result.ResultProcessor;
import com.anyilanxin.kunpeng.client.spring.jobhandling.result.ResultProcessorStrategy;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.apache.commons.lang3.exception.ExceptionUtils;

/**
 * job 处理工具类。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class JobHandlingUtil {

  private JobHandlingUtil() {}

  public static List<ParameterResolver> createParameterResolvers(
      final ParameterResolverStrategy parameterResolverStrategy, final JobWorkerValue workerValue) {
    return workerValue.getMethodInfo().getParameters().stream()
        .map(parameterResolverStrategy::createResolver)
        .toList();
  }

  public static ResultProcessor createResultProcessor(
      final ResultProcessorStrategy resultProcessorStrategy, final JobWorkerValue workerValue) {
    return resultProcessorStrategy.createProcessor(workerValue.getMethodInfo());
  }

  public static <T extends CommandWithVariables<T>> T applyVariables(
      final Object variables, final T command) {
    if (variables == null) {
      return command;
    } else if (variables.getClass().isAssignableFrom(Map.class)) {
      return command.variables((Map<String, Object>) variables);
    } else if (variables.getClass().isAssignableFrom(String.class)) {
      return command.variables((String) variables);
    } else if (variables.getClass().isAssignableFrom(InputStream.class)) {
      return command.variables((InputStream) variables);
    } else {
      return command.variables(variables);
    }
  }

  public static String createErrorMessage(final JobError jobError) {
    return ExceptionUtils.getStackTrace(jobError);
  }
}
