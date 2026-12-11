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
package com.anyilanxin.connector.generator.openapi;

import static com.anyilanxin.connector.generator.openapi.util.SecurityUtil.parseAuthentication;

import com.anyilanxin.connector.generator.api.CliCompatibleTemplateGenerator;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorElementType;
import com.anyilanxin.connector.generator.api.GeneratorConfiguration.ConnectorMode;
import com.anyilanxin.connector.generator.api.RestTemplateGenerator;
import com.anyilanxin.connector.generator.dsl.ElementTemplate;
import com.anyilanxin.connector.generator.dsl.PropertyBinding.KunpengTaskDefinition;
import com.anyilanxin.connector.generator.dsl.http.FactoryUtils;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication;
import com.anyilanxin.connector.generator.dsl.http.HttpAuthentication.NoAuth;
import com.anyilanxin.connector.generator.dsl.http.HttpOperationBuilder;
import com.anyilanxin.connector.generator.dsl.http.HttpOutboundElementTemplateBuilder;
import com.anyilanxin.connector.generator.dsl.http.HttpServerData;
import com.anyilanxin.connector.generator.dsl.http.OperationParseResult;
import com.anyilanxin.connector.generator.java.annotation.BpmnType;
import com.anyilanxin.connector.generator.openapi.util.OperationUtil;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.servers.Server;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OpenApiOutboundTemplateGenerator
    implements CliCompatibleTemplateGenerator<OpenApiGenerationSource>,
        RestTemplateGenerator<OpenApiGenerationSource> {

  private static final Set<BpmnType> SUPPORTED_ELEMENT_TYPES =
      Set.of(BpmnType.SERVICE_TASK, BpmnType.INTERMEDIATE_THROW_EVENT);
  private static final ConnectorElementType DEFAULT_ELEMENT_TYPE =
      new ConnectorElementType(Set.of(BpmnType.TASK), BpmnType.SERVICE_TASK, null, null);

  private final boolean resolveExternalRefs;

  /**
   * Default constructor. External {@code $ref} resolution is <strong>enabled</strong> to preserve
   * backward compatibility.
   */
  public OpenApiOutboundTemplateGenerator() {
    this(true);
  }

  /**
   * @param resolveExternalRefs When {@code false}, the parser will not follow external {@code $ref}
   *     references (remote URLs or local files). Set to {@code false} when processing untrusted
   *     specs to prevent unintended network or filesystem access.
   */
  public OpenApiOutboundTemplateGenerator(final boolean resolveExternalRefs) {
    super();
    this.resolveExternalRefs = resolveExternalRefs;
    // workaround for https://github.com/swagger-api/swagger-parser/issues/1857 (large yaml files)
    System.setProperty("maxYamlCodePoints", String.valueOf(Integer.MAX_VALUE));
  }

  private static final Logger LOG = LoggerFactory.getLogger(OpenApiOutboundTemplateGenerator.class);

  @Override
  public String getGeneratorId() {
    return "openapi-outbound";
  }

  @Override
  public OpenApiGenerationSource prepareInput(final List<String> parameters) {
    final var params = new ArrayList<>(parameters);
    if (!resolveExternalRefs && !params.contains("--no-resolve-refs")) {
      params.add("--no-resolve-refs");
    }
    return new OpenApiGenerationSource(params);
  }

  @Override
  public String getUsage() {
    return OpenApiGenerationSource.USAGE;
  }

  private List<OperationParseResult> extractOperations(final OpenApiGenerationSource input) {
    return OperationUtil.extractOperations(
        input.openAPI(), input.includeOperations(), input.options());
  }

  @Override
  public List<RestTemplateGenerator.Operation> operations(final OpenApiGenerationSource input) {
    final var operations = extractOperations(input);
    return FactoryUtils.transformOperationParseResults(operations);
  }

  @Override
  public ScanResult scan(final OpenApiGenerationSource input) {
    final var operations = extractOperations(input);
    final var supportedOperations =
        operations.stream()
            .filter(OperationParseResult::supported)
            .map(OperationParseResult::builder)
            .toList();
    final var templates =
        buildTemplates(input.openAPI(), supportedOperations, GeneratorConfiguration.DEFAULT);
    if (templates.isEmpty()) {
      throw new IllegalArgumentException("No operations found in OpenAPI document");
    }
    final var template = templates.getFirst();
    return new ScanResult(
        template.id(),
        template.name(),
        template.version(),
        (String)
            template.properties().stream()
                .filter(p -> p.getBinding().equals(KunpengTaskDefinition.TYPE))
                .findFirst()
                .orElseThrow()
                .getValue(),
        operations);
  }

  @Override
  public List<ElementTemplate> generate(
      final OpenApiGenerationSource source, final GeneratorConfiguration configuration) {

    final var operations =
        OperationUtil.extractOperations(
            source.openAPI(), source.includeOperations(), source.options());
    if (operations.isEmpty()) {
      throw new IllegalArgumentException("No operations found in OpenAPI document");
    }
    final var supportedOperations =
        operations.stream()
            .filter(
                op -> {
                  if (op.supported()) {
                    return true;
                  }
                  LOG.warn(
                      "Operation {} is not supported, reason: {}. It will be skipped",
                      op.id(),
                      op.info());
                  return false;
                })
            .map(OperationParseResult::builder)
            .toList();

    return buildTemplates(source.openAPI(), supportedOperations, configuration);
  }

  private List<ElementTemplate> buildTemplates(
      final OpenAPI openAPI,
      final List<HttpOperationBuilder> operationBuilders,
      GeneratorConfiguration configuration) {

    if (configuration == null) {
      configuration = GeneratorConfiguration.DEFAULT;
    }

    var authentication = parseAuthentication(openAPI.getSecurity(), openAPI.getComponents());
    if (authentication.isEmpty()) {
      authentication = List.of(NoAuth.INSTANCE);
    }

    var elementTypes = configuration.elementTypes();
    if (elementTypes == null) {
      elementTypes = Set.of(DEFAULT_ELEMENT_TYPE);
    }
    elementTypes.stream()
        .filter(t -> !SUPPORTED_ELEMENT_TYPES.contains(t.elementType()))
        .findFirst()
        .ifPresent(
            t -> {
              throw new IllegalArgumentException(
                  String.format("Unsupported element type '%s'", t.elementType().getName())
                      + " for OpenAPI generator. Supported element types: "
                      + SUPPORTED_ELEMENT_TYPES.stream()
                          .map(BpmnType::getName)
                          .collect(Collectors.joining(", ")));
            });
    if (elementTypes.isEmpty()) {
      elementTypes = Set.of(DEFAULT_ELEMENT_TYPE);
    }

    final List<ElementTemplate> templates = new ArrayList<>();
    for (final var elementType : elementTypes) {
      final var template = buildTemplate(openAPI, operationBuilders, configuration, authentication);
      template.elementType(elementType);
      templates.add(template.build());
    }
    return templates;
  }

  private HttpOutboundElementTemplateBuilder buildTemplate(
      final OpenAPI openAPI,
      final List<HttpOperationBuilder> operationBuilders,
      final GeneratorConfiguration configuration,
      final List<HttpAuthentication> authentication) {
    final var info = openAPI.getInfo();
    return HttpOutboundElementTemplateBuilder.create(
            ConnectorMode.HYBRID.equals(configuration.connectorMode()))
        .id(
            configuration.templateId() != null
                ? configuration.templateId()
                : getIdFromApiTitle(info.getTitle()))
        .name(configuration.templateName() != null ? configuration.templateName() : info.getTitle())
        .version(
            processVersion(
                configuration.templateVersion() != null
                    ? configuration.templateVersion().toString()
                    : info.getVersion()))
        .operations(
            operationBuilders.stream()
                .map(HttpOperationBuilder::build)
                .collect(Collectors.toList()))
        .servers(extractServers(openAPI.getServers()))
        .authentication(authentication);
  }

  private String getIdFromApiTitle(final String title) {
    return title.trim().replace(" ", "-");
  }

  private int processVersion(final String openAPIDocVersion) {
    // open API doc version is a string, usually a semantic version, but it's not guaranteed
    // if it contains numbers and no letters, we only keep the numbers and parse as int
    // otherwise we transform characters to their ascii value and sum them up

    final String onlyNumbers = openAPIDocVersion.replaceAll("[^0-9]", "");
    if (!onlyNumbers.isEmpty()) {
      return Integer.parseInt(onlyNumbers);
    } else {
      return openAPIDocVersion.chars().sum();
    }
  }

  private List<HttpServerData> extractServers(final List<Server> servers) {
    if (servers == null) {
      return Collections.emptyList();
    }
    return servers.stream()
        .map(server -> new HttpServerData(server.getUrl(), getServerLabel(server)))
        .collect(Collectors.toList());
  }

  private String getServerLabel(final Server server) {
    return Optional.ofNullable(server.getDescription()).orElse(server.getUrl());
  }
}
