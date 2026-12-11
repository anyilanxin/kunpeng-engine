/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.broker.client.business.client.impl;

import com.anyilanxin.orcheng.broker.client.business.client.UserTaskClient;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.AddSignAfterRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.AddSignBeforeRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskAssigneeRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskCancelRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskClaimRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskCompleteRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskDelegateUserRequest;
import com.anyilanxin.orcheng.broker.client.business.commandapi.usertask.request.UserTaskUnclaimRequest;
import com.anyilanxin.orcheng.broker.client.core.BrokerClient;
import com.anyilanxin.orcheng.broker.client.core.BrokerResponse;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.addsign.AddSignAfterResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.addsign.AddSignBeforeResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.assignee.UserTaskAssigneeResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.cancel.UserTaskCancelResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.claim.UserTaskClaimResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.complete.UserTaskCompleteResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.delegateuser.UserTaskDelegateUserResponseRecord;
import com.anyilanxin.orcheng.protocol.business.impl.record.commandapi.usertask.unclaim.UserTaskUnclaimResponseRecord;
import java.util.concurrent.CompletableFuture;

/**
 * 用户任务域命令客户端实现。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class DefaultUserTaskClient implements UserTaskClient {
  private final BrokerClient brokerClient;

  public DefaultUserTaskClient(final BrokerClient brokerClient) {
    this.brokerClient = brokerClient;
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskCompleteResponseRecord>> completeUserTask(
      final UserTaskCompleteRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskCancelResponseRecord>> cancelUserTask(
      final UserTaskCancelRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskClaimResponseRecord>> claimUserTask(
      final UserTaskClaimRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskUnclaimResponseRecord>> unclaimUserTask(
      final UserTaskUnclaimRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskAssigneeResponseRecord>> assignUserTask(
      final UserTaskAssigneeRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<UserTaskDelegateUserResponseRecord>> setUserTaskDelegate(
      final UserTaskDelegateUserRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<AddSignBeforeResponseRecord>> addSignBeforeUserTask(
      final AddSignBeforeRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }

  @Override
  public CompletableFuture<BrokerResponse<AddSignAfterResponseRecord>> addSignAfterUserTask(
      final AddSignAfterRequest request) {
    return brokerClient.sendRequestWithRetry(request);
  }
}
