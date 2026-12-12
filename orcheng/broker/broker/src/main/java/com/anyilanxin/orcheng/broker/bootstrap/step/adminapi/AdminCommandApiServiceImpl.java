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
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.broker.bootstrap.step.adminapi;

import com.anyilanxin.orcheng.actor.runtime.Actor;
import com.anyilanxin.orcheng.actor.runtime.future.ActorFuture;
import com.anyilanxin.orcheng.broker.bootstrap.step.idgenerator.NodeIdGeneratorService;
import com.anyilanxin.orcheng.broker.client.admin.commandapi.AdminCommandApiHandle;
import com.anyilanxin.orcheng.broker.client.admin.commandapi.AdminCommandApiService;
import com.anyilanxin.orcheng.cluster.cluster.messaging.MessagingService;
import com.anyilanxin.orcheng.eventlog.EventLog;

/**
 * 管理面命令 API 服务：actor 化的命令接收与处理器分发。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public class AdminCommandApiServiceImpl extends Actor implements AdminCommandApiService {
  private final AdminCommandApiHandleImpl handle;

  public AdminCommandApiServiceImpl(
      final MessagingService messagingService, final NodeIdGeneratorService idGenerator) {
    handle = new AdminCommandApiHandleImpl(messagingService, idGenerator, actor);
  }

  @Override
  public void onRecovered(final int partitionId) {}

  @Override
  public void onPaused(final int partitionId) {}

  @Override
  public void onRecoveredResource(final int resourceId) {}

  @Override
  public void onPausedResource(final int resourceId) {}

  @Override
  public AdminCommandApiHandle gettCommandApiHandle() {
    return handle;
  }

  @Override
  public ActorFuture<Void> registerHandlers(final EventLog logStream) {
    final var future = actor.<Void>createFuture();
    actor.run(
        () -> {
          final var logStreamWriter = logStream.newWriter();
          handle.registerHandlers(logStreamWriter);
          future.complete(null);
        });
    return future;
  }

  @Override
  public ActorFuture<Void> unregisterHandlers() {
    final var future = actor.<Void>createFuture();
    actor.run(
        () -> {
          handle.unregisterHandlers();
          future.complete(null);
        });
    return future;
  }

  @Override
  protected void onActorClosing() {
    // 关闭句柄：注销消息处理器并失败在途请求，避免关闭后请求悬挂
    handle.close();
  }
}
