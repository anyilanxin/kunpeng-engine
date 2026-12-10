/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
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
package com.anyilanxin.kunpeng.client.command.expression;

import com.anyilanxin.kunpeng.client.KunpengClientConfiguration;
import com.anyilanxin.kunpeng.client.command.ArgumentUtil;
import com.anyilanxin.kunpeng.client.command.CommandWithVariables2;
import com.anyilanxin.kunpeng.client.command.CredentialsProvider;
import com.anyilanxin.kunpeng.client.command.FinalCommandStep;
import com.anyilanxin.kunpeng.client.command.JsonMapper;
import com.anyilanxin.kunpeng.client.command.KunpengFuture;
import com.anyilanxin.kunpeng.client.command.RetriableClientFutureImpl;
import com.anyilanxin.kunpeng.gateway.grpc.service.ExpressionServiceGrpc;
import com.anyilanxin.kunpeng.gateway.grpc.service.ExpressionServiceOuterClass;
import io.grpc.stub.StreamObserver;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

public final class EvaluateExpressionCommandImpl
    extends CommandWithVariables2<EvaluateExpressionCommandImpl>
    implements EvaluateExpressionCommand {

  private final ExpressionServiceGrpc.ExpressionServiceStub asyncStub;
  private final Predicate<CredentialsProvider.StatusCode> retryPredicate;
  private final ExpressionServiceOuterClass.EvaluateExpressionRequest.Builder requestBuilder;
  private Duration requestTimeout;

  public EvaluateExpressionCommandImpl(
      final ExpressionServiceGrpc.ExpressionServiceStub asyncStub,
      final KunpengClientConfiguration config,
      final JsonMapper jsonMapper,
      final Predicate<CredentialsProvider.StatusCode> retryPredicate) {
    super(jsonMapper);
    this.asyncStub = asyncStub;
    this.retryPredicate = retryPredicate;

    requestBuilder = ExpressionServiceOuterClass.EvaluateExpressionRequest.newBuilder();
    requestTimeout(config.getDefaultRequestTimeout());
  }

  @Override
  protected EvaluateExpressionCommandImpl setVariablesInternal(final String variables) {
    requestBuilder.setVariables(variables);
    return this;
  }

  @Override
  public FinalCommandStep<EvaluateExpressionCommandResponse> requestTimeout(
      final Duration requestTimeout) {
    this.requestTimeout = requestTimeout;
    return this;
  }

  @Override
  public KunpengFuture<EvaluateExpressionCommandResponse> send() {
    return sendGrpcRequest();
  }

  private KunpengFuture<EvaluateExpressionCommandResponse> sendGrpcRequest() {
    final ExpressionServiceOuterClass.EvaluateExpressionRequest request = requestBuilder.build();

    final RetriableClientFutureImpl<
            EvaluateExpressionCommandResponse,
            ExpressionServiceOuterClass.EvaluateExpressionResponse>
        future =
            new RetriableClientFutureImpl<>(
                response -> new EvaluateExpressionCommandResponseImpl(response, objectMapper),
                retryPredicate,
                streamObserver -> sendGrpcRequest(request, streamObserver));
    sendGrpcRequest(request, future);
    return future;
  }

  private void sendGrpcRequest(
      final ExpressionServiceOuterClass.EvaluateExpressionRequest request,
      final StreamObserver<ExpressionServiceOuterClass.EvaluateExpressionResponse> streamObserver) {
    asyncStub
        .withDeadlineAfter(requestTimeout.toMillis(), TimeUnit.MILLISECONDS)
        .evaluateExpression(request, streamObserver);
  }

  @Override
  public EvaluateExpressionCommand expression(final String expression) {
    ArgumentUtil.ensureNotNull("expression", expression);
    requestBuilder.setExpression(expression);
    return this;
  }

  @Override
  public EvaluateExpressionCommand tenantId(final String tenantId) {
    requestBuilder.setTenantId(tenantId);
    return this;
  }

  @Override
  public EvaluateExpressionCommand scopeKey(final Long scopeKey) {
    requestBuilder.setScopeKey(scopeKey == null ? 0L : scopeKey);
    return this;
  }
}
