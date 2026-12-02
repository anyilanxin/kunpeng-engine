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
package com.anyilanxin.kunpeng.engine.query;

/**
 * 引擎查询类型常量（信封路由键，处理器与消费方共用）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public final class QueryTypes {

  /** 流程定义分页（部署分区，定义 id 升序 cursor 续扫） */
  public static final String PROCESS_DEFINITION_PAGE = "process-definition-page";

  /** 流程定义详情（部署分区，含 BPMN XML） */
  public static final String PROCESS_DEFINITION_DETAIL = "process-definition-detail";

  /** 流程实例分页（显式分区；completed=true 历史归档 / false 运行中） */
  public static final String PROCESS_INSTANCE_PAGE = "process-instance-page";

  /** 流程实例详情（显式分区；先归档后活跃双来源） */
  public static final String PROCESS_INSTANCE_DETAIL = "process-instance-detail";

  /** 用户任务分页（显式分区，只查活跃任务） */
  public static final String USER_TASK_PAGE = "user-task-page";

  /** job 分页（显式分区，只查活跃 job） */
  public static final String JOB_PAGE = "job-page";

  private QueryTypes() {}
}
