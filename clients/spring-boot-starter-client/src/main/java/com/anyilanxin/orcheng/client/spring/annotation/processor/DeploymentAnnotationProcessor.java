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
package com.anyilanxin.orcheng.client.spring.annotation.processor;

import static com.anyilanxin.orcheng.client.spring.annotation.AnnotationUtil.getDeploymentValue;
import static com.anyilanxin.orcheng.client.spring.annotation.AnnotationUtil.isDeployment;

import com.anyilanxin.orcheng.client.OrchengClient;
import com.anyilanxin.orcheng.client.command.deployment.DeployResourceCommand;
import com.anyilanxin.orcheng.client.command.deployment.DeployResourceCommandResponse;
import com.anyilanxin.orcheng.client.spring.annotation.value.DeploymentValue;
import com.anyilanxin.orcheng.client.spring.bean.ClassInfo;
import com.anyilanxin.orcheng.client.spring.event.OrchengPostDeploymentEvent;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.core.io.support.ResourcePatternResolver;

/**
 * 部署注解处理器。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class DeploymentAnnotationProcessor extends AbstractOrchengAnnotationProcessor {

  private static final Logger LOGGER = LoggerFactory.getLogger(DeploymentAnnotationProcessor.class);

  private static final ResourcePatternResolver RESOURCE_RESOLVER =
      new PathMatchingResourcePatternResolver();

  private final List<DeploymentValue> deploymentValues = new ArrayList<>();
  private final ApplicationEventPublisher publisher;

  public DeploymentAnnotationProcessor(final ApplicationEventPublisher publisher) {
    this.publisher = publisher;
  }

  @Override
  public boolean isApplicableFor(final ClassInfo beanInfo) {
    return isDeployment(beanInfo);
  }

  @Override
  public void configureFor(final ClassInfo beanInfo) {
    final Optional<DeploymentValue> orchengDeploymentValue = getDeploymentValue(beanInfo);
    if (orchengDeploymentValue.isPresent()) {
      LOGGER.info("Configuring deployment: {}", orchengDeploymentValue.get());
      deploymentValues.add(orchengDeploymentValue.get());
    }
  }

  @Override
  public void start(final OrchengClient client) {
    final List<Resource> resources =
        deploymentValues.stream()
            .flatMap(d -> d.getResources().stream())
            .flatMap(r -> Arrays.stream(getResources(r)))
            .distinct()
            .toList();
    if (resources.isEmpty()) {
      if (deploymentValues.isEmpty()) {
        return;
      }
      throw new IllegalArgumentException("No resources found to deploy");
    }

    final DeployResourceCommand command = client.newDeployResourceCommand();
    DeployResourceCommand.DeployResourceCommandStep2 commandStep2 = null;
    for (final Resource resource : resources) {
      try (final InputStream inputStream = resource.getInputStream()) {
        if (commandStep2 == null) {
          commandStep2 = command.addResourceStream(inputStream, resource.getFilename());
        } else {
          commandStep2 = commandStep2.addResourceStream(inputStream, resource.getFilename());
        }
      } catch (final IOException e) {
        throw new RuntimeException("Error reading resource: " + e.getMessage(), e);
      }
    }
    final DeployResourceCommandResponse deployment = commandStep2.send().join();
    LOGGER.info(
        "Deployed: {}",
        Stream.concat(
                deployment.getDecisionRequirements().stream()
                    .map(
                        wf ->
                            String.format(
                                "<%s:%d>", wf.getDmnDecisionRequirementsId(), wf.getVersion())),
                deployment.getProcessDefinitions().stream()
                    .map(
                        wf ->
                            String.format(
                                "<%s:%d>",
                                wf.getProcessDefinitionId(), wf.getProcessDefinitionVersion())))
            .collect(Collectors.joining(",")));
    publisher.publishEvent(new OrchengPostDeploymentEvent(this, deployment));
  }

  @Override
  public void stop(final OrchengClient client) {
    // noop for deployment
  }

  public Resource[] getResources(final String resources) {
    try {
      return RESOURCE_RESOLVER.getResources(resources);
    } catch (final IOException e) {
      return new Resource[0];
    }
  }
}
