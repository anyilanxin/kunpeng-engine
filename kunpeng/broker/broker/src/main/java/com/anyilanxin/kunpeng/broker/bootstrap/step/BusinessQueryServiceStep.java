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
package com.anyilanxin.kunpeng.broker.bootstrap.step;

import com.anyilanxin.kunpeng.actor.runtime.ConcurrencyControl;
import com.anyilanxin.kunpeng.actor.runtime.future.ActorFuture;
import com.anyilanxin.kunpeng.broker.bootstrap.AbstractBrokerStartupStep;
import com.anyilanxin.kunpeng.broker.bootstrap.BrokerStartupContext;
import com.anyilanxin.kunpeng.broker.query.BusinessPartitionQueryExecutor;
import com.anyilanxin.kunpeng.engine.query.DefaultEngineQueryService;
import com.anyilanxin.kunpeng.engine.query.EngineQueryService;
import com.anyilanxin.kunpeng.engine.query.business.activityinstance.ActivityInstancePageProcessor;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionDetailProcessor;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessDefinitionPageProcessor;
import com.anyilanxin.kunpeng.engine.query.business.definition.ProcessElementPageProcessor;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstanceDetailProcessor;
import com.anyilanxin.kunpeng.engine.query.business.instance.ProcessInstancePageProcessor;
import com.anyilanxin.kunpeng.engine.query.business.job.JobPageProcessor;
import com.anyilanxin.kunpeng.engine.query.business.usertask.UserTaskPageProcessor;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 引擎查询服务的 broker 启动步骤：装配统一查询通道（单一 subject，八类查询处理器经引擎查询模块注入——新增查询即新增处理器并在本步骤登记一行），
 * 分区路由执行面由本步骤提供（分区归属是 broker 内部事实）。读路径经各分区 transition actor 串行，依赖分区启动后置本步骤 （ClusterRaftStep
 * 之后）；停机逆序先于分区停止，摘 subject 处理器时分区仓储仍可用，在途回包自然完成。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class BusinessQueryServiceStep extends AbstractBrokerStartupStep {

  private static final Logger LOGGER = LoggerFactory.getLogger(BusinessQueryServiceStep.class);

  private EngineQueryService queryService;

  @Override
  public String getName() {
    return "Business Query Service";
  }

  @Override
  protected void startupInternal(
      final BrokerStartupContext brokerStartupContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> startupFuture) {
    brokerStartupContext
        .getConcurrencyControl()
        .run(
            () -> {
              try {
                queryService =
                    new DefaultEngineQueryService(
                        List.of(
                            new ProcessDefinitionPageProcessor(),
                            new ProcessDefinitionDetailProcessor(),
                            new ProcessElementPageProcessor(),
                            new ProcessInstancePageProcessor(),
                            new ProcessInstanceDetailProcessor(),
                            new UserTaskPageProcessor(),
                            new JobPageProcessor(),
                            new ActivityInstancePageProcessor()),
                        new BusinessPartitionQueryExecutor(
                            brokerStartupContext.getClusterBusinessService()));
                queryService.register(brokerStartupContext.getAtomixCluster());
                LOGGER.info("Engine query service registered (subject: engine-query)");
                startupFuture.complete(brokerStartupContext);
              } catch (final Exception e) {
                startupFuture.completeExceptionally(e);
              }
            });
  }

  @Override
  protected void shutdownInternal(
      final BrokerStartupContext brokerShutdownContext,
      final ConcurrencyControl concurrencyControl,
      final ActorFuture<BrokerStartupContext> shutdownFuture) {
    brokerShutdownContext
        .getConcurrencyControl()
        .run(
            () -> {
              try {
                if (queryService != null) {
                  queryService.unregister(brokerShutdownContext.getAtomixCluster());
                  queryService = null;
                }
                shutdownFuture.complete(brokerShutdownContext);
              } catch (final Exception e) {
                shutdownFuture.completeExceptionally(e);
              }
            });
  }
}
