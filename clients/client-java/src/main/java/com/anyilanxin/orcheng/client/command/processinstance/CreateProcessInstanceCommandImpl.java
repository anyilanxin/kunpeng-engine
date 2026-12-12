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
package com.anyilanxin.orcheng.client.command.processinstance;

import com.anyilanxin.orcheng.client.AuthorizationHeaders;
import com.anyilanxin.orcheng.client.OrchengClientConfiguration;
import com.anyilanxin.orcheng.client.command.*;
import com.anyilanxin.orcheng.gateway.grpc.service.ProcessInstanceServiceGrpc;
import com.anyilanxin.orcheng.gateway.grpc.service.ProcessInstanceServiceOuterClass;
import io.grpc.Metadata;
import io.grpc.stub.StreamObserver;
import java.time.Duration;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

public final class CreateProcessInstanceCommandImpl
    extends CommandWithVariables2<CreateProcessInstanceCommandImpl>
    implements CreateProcessInstanceCommand,
        CreateProcessInstanceCommand.CreateProcessInstanceCommandStep2,
        CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 {

  private static final Duration DEADLINE_OFFSET = Duration.ofSeconds(10);

  /** 标准 OAuth2 授权头，与网关 AuthorizationMetadataContext 同名契约 */
  private static final Metadata.Key<String> AUTHORIZATION_HEADER =
      Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);

  /** 授权元数据 JSON 头，与网关 AuthorizationMetadataContext 同名契约 */
  private static final Metadata.Key<String> AUTHORIZATION_METADATA_HEADER =
      Metadata.Key.of("x-authorization-metadata", Metadata.ASCII_STRING_MARSHALLER);

  private final ProcessInstanceServiceGrpc.ProcessInstanceServiceStub asyncStub;
  private final JsonMapper jsonMapper;
  private final Predicate<CredentialsProvider.StatusCode> retryPredicate;
  private final ProcessInstanceServiceOuterClass.CreateProcessInstanceRequest.Builder
      requestBuilder;
  private final OrchengClientConfiguration config;
  private Duration requestTimeout;
  private final Set<String> defaultTenantIds;
  private final Set<String> customTenantIds;
  private String authorizationToken;
  private Map<String, Object> authorizationMetadata;

  public CreateProcessInstanceCommandImpl(
      final ProcessInstanceServiceGrpc.ProcessInstanceServiceStub asyncStub,
      final OrchengClientConfiguration config,
      final JsonMapper jsonMapper,
      final Predicate<CredentialsProvider.StatusCode> retryPredicate) {
    super(jsonMapper);
    this.config = config;
    this.asyncStub = asyncStub;
    this.jsonMapper = jsonMapper;
    this.retryPredicate = retryPredicate;

    requestBuilder = ProcessInstanceServiceOuterClass.CreateProcessInstanceRequest.newBuilder();
    requestTimeout(config.getDefaultRequestTimeout());
    defaultTenantIds = new HashSet<>(config.getDefaultJobWorkerTenantIds());
    customTenantIds = new HashSet<>();
  }

  @Override
  public FinalCommandStep<CreateProcessInstanceCommandResponse> requestTimeout(
      final Duration requestTimeout) {
    this.requestTimeout = requestTimeout;
    return this;
  }

  @Override
  public OrchengFuture<CreateProcessInstanceCommandResponse> send() {
    return sendGrpcRequest();
  }

  private OrchengFuture<CreateProcessInstanceCommandResponse> sendGrpcRequest() {
    final ProcessInstanceServiceOuterClass.CreateProcessInstanceRequest request =
        requestBuilder.build();

    // 授权头在请求线程一次性物化到 stub：重试跑在 gRPC 回调线程，宿主 ThreadLocal 身份（如 SecurityContextHolder）不可见
    final ProcessInstanceServiceGrpc.ProcessInstanceServiceStub attached = authStub();

    final RetriableClientFutureImpl<
            CreateProcessInstanceCommandResponse,
            ProcessInstanceServiceOuterClass.CreateProcessInstanceResponse>
        future =
            new RetriableClientFutureImpl<>(
                CreateProcessInstanceCommandResponseImpl::new,
                retryPredicate,
                streamObserver -> sendGrpcRequest(attached, request, streamObserver));
    sendGrpcRequest(attached, request, future);
    return future;
  }

  private void sendGrpcRequest(
      final ProcessInstanceServiceGrpc.ProcessInstanceServiceStub attached,
      final ProcessInstanceServiceOuterClass.CreateProcessInstanceRequest request,
      final StreamObserver<ProcessInstanceServiceOuterClass.CreateProcessInstanceResponse>
          streamObserver) {
    attached
        .withDeadlineAfter(requestTimeout.toMillis(), TimeUnit.MILLISECONDS)
        .createProcessInstance(request, streamObserver);
  }

  /** 命令显式身份优先，缺省回落构建期注册的 provider（发送线程解析），两者皆无用裸 stub */
  private ProcessInstanceServiceGrpc.ProcessInstanceServiceStub authStub() {
    return AuthorizationHeaders.attach(
        asyncStub, authorizationToken, authorizationMetadata, config);
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 tenantId(
      final String tenantId) {
    requestBuilder.setTenantId(tenantId);
    return this;
  }

  @Override
  protected CreateProcessInstanceCommandImpl setVariablesInternal(final String variables) {
    requestBuilder.setVariable(variables);
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 authorization(
      final String token) {
    ArgumentUtil.ensureNotNull("token", token);
    this.authorizationToken = token;
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 authorizationMetadata(
      final Map<String, Object> authorizationMetadata) {
    ArgumentUtil.ensureNotNull("authorizationMetadata", authorizationMetadata);
    this.authorizationMetadata = authorizationMetadata;
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 version(final int version) {
    requestBuilder.setVersion(version);
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 latestVersion() {
    requestBuilder.setVersion(LATEST_VERSION);
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 startBeforeElement(
      final String activityDefinitionKey) {
    requestBuilder.addActivateActivityDefinitionKey(activityDefinitionKey);
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceCommandStep3 terminateAfterElement(
      final String activityDefinitionKey) {
    requestBuilder.addTerminateActivityDefinitionKey(activityDefinitionKey);
    return this;
  }

  @Override
  public CreateProcessInstanceCommand.CreateProcessInstanceWithResultCommandStep1 withResult() {
    return new CreateProcessInstanceWithResultCommandImpl(
        asyncStub, config, jsonMapper, retryPredicate, requestBuilder.build());
  }

  @Override
  public CreateProcessInstanceCommandStep2 processDefinitionKey(final String processDefinitionKey) {
    requestBuilder.setProcessDefinitionKey(processDefinitionKey);
    return this;
  }

  @Override
  public CreateProcessInstanceCommandStep3 processDefinitionId(final long processDefinitionId) {
    requestBuilder.setProcessDefinitionId(processDefinitionId);
    return this;
  }
}
