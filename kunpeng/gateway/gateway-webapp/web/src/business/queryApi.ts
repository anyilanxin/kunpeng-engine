/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU Affero General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even the implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
import { api } from '../api';
import type { Broker } from '../types/cluster';

/** 流程定义分页查询请求（字段名与引擎查询处理器请求体一致） */
export interface DefinitionQuery {
  partitionId: number;
  afterDefinitionId: number;
  limit: number;
  tenantId?: string;
  definitionKey?: string;
}

export interface DefinitionRow {
  id: number;
  key: string;
  name: string;
  version: number;
  versionTag: string | null;
  tenantId: string | null;
  deploymentId: number;
  historyTimeToTtl: number;
}

export interface DefinitionPage {
  rows: DefinitionRow[];
  nextCursor: number | null;
}

export interface DefinitionDetail {
  id: number;
  key: string;
  name: string;
  version: number;
  versionTag: string | null;
  tenantId: string | null;
  deploymentId: number;
  historyTimeToTtl: number;
  resourceXml: string;
}

/** 流程实例分页查询请求 */
export interface InstanceQuery {
  partitionId: number;
  completed: boolean;
  afterInstanceId: number;
  limit: number;
  state?: string;
  definitionKey?: string;
  tenantId?: string;
}

export interface InstanceRow {
  id: number;
  definitionKey: string | null;
  definitionName: string | null;
  state: string;
  startTime: number;
  endTime: number;
  businessKey: string | null;
  startUser: string | null;
  tenantId: string | null;
}

export interface InstancePage {
  rows: InstanceRow[];
  nextCursor: number | null;
}

export interface InstanceDetail {
  id: number;
  definitionKey: string | null;
  definitionName: string | null;
  definitionId: number;
  state: string;
  completed: boolean;
  startTime: number;
  endTime: number;
  businessKey: string | null;
  startUser: string | null;
  tenantId: string | null;
  variables: VariableScope[];
  activities: ActivityRow[];
}

export interface VariableScope {
  scopeId: number;
  variables: Record<string, unknown>;
}

export interface ActivityRow {
  id: number;
  activityDefinitionKey: string;
  activityDefinitionName: string | null;
  activityType: string;
  parentActivityInstanceId: number;
  state: string;
  startTime: number;
  endTime: number;
}

/** 用户任务分页查询请求 */
export interface UserTaskQuery {
  partitionId: number;
  afterTaskId: number;
  limit: number;
  state?: string;
  assignee?: string;
  definitionKey?: string;
  tenantId?: string;
}

export interface UserTaskRow {
  id: number;
  processInstanceId: number;
  definitionKey: string | null;
  taskDefinitionKey: string | null;
  taskDefinitionName: string | null;
  assignee: string | null;
  owner: string | null;
  state: string;
  priority: number;
  dueDate: number;
  followUpDate: number;
  startTime: number;
  endTime: number;
  tenantId: string | null;
}

export interface UserTaskPage {
  rows: UserTaskRow[];
  nextCursor: number | null;
}

/** job 分页查询请求 */
export interface JobQuery {
  partitionId: number;
  afterJobId: number;
  limit: number;
  state?: string;
  jobType?: string;
  lockOwner?: string;
  tenantId?: string;
}

export interface JobRow {
  id: number;
  jobType: string | null;
  state: string;
  retries: number;
  dueDate: number;
  lockExpireTime: number;
  lockOwner: string | null;
  processInstanceId: number;
  activityDefinitionKey: string | null;
  startTime: number;
  deniedReason: string | null;
  tenantId: string | null;
}

export interface JobPage {
  rows: JobRow[];
  nextCursor: number | null;
}

const QUERY_PARAMS: Record<string, string> = {
  tenantId: 'tenantId',
  definitionKey: 'definitionKey',
  state: 'state',
  assignee: 'assignee',
  jobType: 'jobType',
  lockOwner: 'lockOwner',
};

/** 过滤字段 → 查询串（空值剔除） */
function filterString(filters: Record<string, string | undefined>): string {
  const params = new URLSearchParams();
  for (const [key, alias] of Object.entries(QUERY_PARAMS)) {
    const value = filters[key]?.trim();
    if (value) {
      params.set(alias, value);
    }
  }
  return params.toString();
}

/** 流程定义分页（部署分区，定义 id 升序 cursor 续扫） */
export function queryDefinitions(query: Omit<DefinitionQuery, 'partitionId'>): Promise<DefinitionPage> {
  return api<DefinitionPage>(`/business/definitions?after=${query.afterDefinitionId}&limit=${query.limit}&${filterString({ tenantId: query.tenantId, definitionKey: query.definitionKey })}`);
}

/** 流程定义详情（含 BPMN XML） */
export function queryDefinitionDetail(definitionId: number): Promise<DefinitionDetail> {
  return api<DefinitionDetail>(`/business/definitions/${definitionId}`);
}

/** 流程实例分页（显式分区） */
export function queryInstances(query: InstanceQuery): Promise<InstancePage> {
  return api<InstancePage>(
    `/business/instances?partitionId=${query.partitionId}&completed=${query.completed}&after=${query.afterInstanceId}&limit=${query.limit}&${filterString({ state: query.state, definitionKey: query.definitionKey, tenantId: query.tenantId })}`,
  );
}

/** 流程实例详情（先归档后活跃双来源） */
export function queryInstanceDetail(partitionId: number, instanceId: number): Promise<InstanceDetail> {
  return api<InstanceDetail>(`/business/instances/${partitionId}/${instanceId}`);
}

/** 用户任务分页（显式分区，只查活跃任务） */
export function queryUserTasks(query: Omit<UserTaskQuery, 'partitionId'> & { partitionId: number }): Promise<UserTaskPage> {
  return api<UserTaskPage>(
    `/business/user-tasks?partitionId=${query.partitionId}&after=${query.afterTaskId}&limit=${query.limit}&${filterString({ state: query.state, assignee: query.assignee, definitionKey: query.definitionKey, tenantId: query.tenantId })}`,
  );
}

/** job 分页（显式分区，只查活跃 job） */
export function queryJobs(query: JobQuery): Promise<JobPage> {
  return api<JobPage>(
    `/business/jobs?partitionId=${query.partitionId}&after=${query.afterJobId}&limit=${query.limit}&${filterString({ state: query.state, jobType: query.jobType, lockOwner: query.lockOwner, tenantId: query.tenantId })}`,
  );
}

/** 业务分区 id 清单（集群拓扑投影去重升序；分区选择器数据源） */
export function businessPartitionIds(brokers: Broker[]): number[] {
  const ids = new Set<number>();
  for (const broker of brokers) {
    for (const partition of broker.partitions) {
      if (partition.group === 'raft-partition') {
        ids.add(partition.id);
      }
    }
  }
  return Array.from(ids).sort((a, b) => a - b);
}

/** 实例/活动/任务/job 状态 → 徽章色（运行/完成/终止/取消/超时语义映射） */
export function stateColor(state: string): string {
  if (state === 'COMPLETED') {
    return 'green';
  }
  if (state === 'TERMINATED' || state === 'CANCELED' || state === 'CANCEL') {
    return 'red';
  }
  if (state === 'SUSPENDED') {
    return 'default';
  }
  if (state === 'TIMEOUT') {
    return 'orange';
  }
  if (state === 'PENDING') {
    return 'gold';
  }
  return 'blue';
}

/** 活动实例状态 → 流程图着色标记类（四态：完成绿/进行蓝/失败红/其余中性） */
export function activityMarker(state: string): 'biz-done' | 'biz-active' | 'biz-failed' | null {
  if (state === 'COMPLETED') {
    return 'biz-done';
  }
  if (state === 'TERMINATED' || state === 'CANCELED' || state === 'CANCEL') {
    return 'biz-failed';
  }
  if (state === 'ACTIVATED' || state === 'ACTIVE' || state === 'READY') {
    return 'biz-active';
  }
  return null;
}
