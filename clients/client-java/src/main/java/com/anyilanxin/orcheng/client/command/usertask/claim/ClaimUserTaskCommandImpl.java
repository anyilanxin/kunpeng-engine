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
package com.anyilanxin.orcheng.client.command.usertask.claim;

import com.anyilanxin.orcheng.client.AuthorizationHeaders;
import com.anyilanxin.orcheng.client.OrchengClientConfiguration;
import com.anyilanxin.orcheng.client.command.*;
import com.anyilanxin.orcheng.gateway.grpc.service.UserTaskServiceGrpc;
import com.anyilanxin.orcheng.gateway.grpc.service.UserTaskServiceOuterClass;
import io.grpc.stub.StreamObserver;
import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

/**
 * 签收用户任务命令实现：授权头经 AuthorizationHeaders 注入（显式/provider，发送线程解析）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class ClaimUserTaskCommandImpl implements ClaimUserTaskCommand {
  private final UserTaskServiceGrpc.UserTaskServiceStub asyncStub;
  private final OrchengClientConfiguration config;
  private final Predicate<CredentialsProvider.StatusCode> retryPredicate;
  private final UserTaskServiceOuterClass.ClaimUserTaskRequest.Builder requestBuilder;
  private final Set<String> defaultTenantIds;
  private final Set<String> customTenantIds;
  private Duration requestTimeout;

  public ClaimUserTaskCommandImpl(
      final UserTaskServiceGrpc.UserTaskServiceStub asyncStub,
      final OrchengClientConfiguration config,
      final Predicate<CredentialsProvider.StatusCode> retryPredicate) {
    this.config = config;
    this.asyncStub = asyncStub;
    this.retryPredicate = retryPredicate;
    requestBuilder = UserTaskServiceOuterClass.ClaimUserTaskRequest.newBuilder();
    requestTimeout(config.getDefaultRequestTimeout());
    defaultTenantIds = new HashSet<>(config.getDefaultJobWorkerTenantIds());
    customTenantIds = new HashSet<>();
  }

  @Override
  public FinalCommandStep<ClaimUserTaskCommandResponse> requestTimeout(
      final Duration requestTimeout) {
    this.requestTimeout = requestTimeout;
    return this;
  }

  @Override
  public OrchengFuture<ClaimUserTaskCommandResponse> send() {
    final UserTaskServiceOuterClass.ClaimUserTaskRequest request = requestBuilder.build();
    // 授权头在请求线程一次性物化到 stub：重试跑在 gRPC 回调线程，宿主 ThreadLocal 身份（如 SecurityContextHolder）不可见
    final UserTaskServiceGrpc.UserTaskServiceStub attached =
        AuthorizationHeaders.attach(asyncStub, null, null, config);

    final RetriableClientFutureImpl<
            ClaimUserTaskCommandResponse, UserTaskServiceOuterClass.ClaimUserTaskResponse>
        future =
            new RetriableClientFutureImpl<>(
                ClaimUserTaskCommandResponseImpl::new,
                retryPredicate,
                streamObserver -> sendGrpcRequest(attached, request, streamObserver));
    sendGrpcRequest(attached, request, future);
    return future;
  }

  private void sendGrpcRequest(
      final UserTaskServiceGrpc.UserTaskServiceStub attached,
      final UserTaskServiceOuterClass.ClaimUserTaskRequest request,
      final StreamObserver<UserTaskServiceOuterClass.ClaimUserTaskResponse> streamObserver) {
    attached
        .withDeadlineAfter(requestTimeout.toMillis(), TimeUnit.MILLISECONDS)
        .claimUserTask(request, streamObserver);
  }

  @Override
  public ClaimUserTaskCommand taskId(final long userTaskId) {
    requestBuilder.setUserTaskId(userTaskId);
    return this;
  }

  @Override
  public ClaimUserTaskCommand tenantId(final String tenantId) {
    requestBuilder.setTenantId(tenantId);
    return this;
  }
}
