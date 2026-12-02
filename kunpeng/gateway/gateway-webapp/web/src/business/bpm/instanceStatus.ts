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
 *   GNU Affero General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
import type { ActivityRow, InstanceDetail } from '../queryApi';
import { elementTypeName, findTransitPath, type DefinitionModel, type DefinitionNode } from './definitionModel';

/** 节点与顺序流在流程图中的归一化可视化状态 */
export type NodeState = 'done' | 'active' | 'suspended' | 'terminated' | 'canceled' | 'idle';

/** 单个节点在当前实例中的聚合状态与所有进入记录 */
export interface NodeStatus {
  node: DefinitionNode;
  state: NodeState;
  /** 按进入时间升序排列的该节点全部活动实例 */
  visits: ActivityRow[];
  /** 最近一次进入的活动实例 */
  latest?: ActivityRow;
  /** 正在运行或挂起的活动实例数量 */
  activeCount: number;
}

/** 流程实例映射到 BPMN 流程图上的完整状态快照 */
export interface InstanceStatus {
  instanceId: number;
  instanceState: string;
  completed: boolean;
  nodes: Record<string, NodeStatus>;
  flows: Record<string, NodeState>;
  /** 当前仍处于活跃或挂起态的节点 id（按图上视觉顺序排列） */
  currentNodeIds: string[];
  /** 按作用域 id（流程实例 id 或活动实例 id）索引的变量快照 */
  variablesByScope: Map<number, Record<string, unknown>>;
}

/** 将引擎活动状态枚举映射为流程图六态 */
export function mapActivityState(raw?: string | null): NodeState {
  switch ((raw ?? '').toUpperCase()) {
    case 'COMPLETED':
      return 'done';
    case 'ACTIVE':
    case 'ACTIVATED':
    case 'ACTIVATING':
    case 'CREATING':
    case 'CREATED':
    case 'COMPLETING':
    case 'RUNNING':
      return 'active';
    case 'SUSPENDED':
      return 'suspended';
    case 'TERMINATED':
    case 'TERMINATING':
    case 'FAILED':
      return 'terminated';
    case 'CANCELED':
    case 'CANCEL':
    case 'CANCELLED':
      return 'canceled';
    default:
      return 'idle';
  }
}

/** 实例顶栏状态徽章的视觉语义档 */
export type InstancePillTone = 'running' | 'paused' | 'done' | 'terminated' | 'canceled';

export function instancePillTone(raw?: string | null): InstancePillTone {
  switch ((raw ?? '').toUpperCase()) {
    case 'COMPLETED':
      return 'done';
    case 'SUSPENDED':
      return 'paused';
    case 'TERMINATED':
    case 'TERMINATING':
    case 'FAILED':
      return 'terminated';
    case 'CANCELED':
    case 'CANCEL':
    case 'CANCELLED':
      return 'canceled';
    default:
      return 'running';
  }
}

const FLOW_PRIORITY: Record<NodeState, number> = {
  idle: 0,
  canceled: 1,
  terminated: 2,
  done: 3,
  suspended: 4,
  active: 5,
};

function mergeFlowState(flows: Record<string, NodeState>, flowId: string, next: NodeState): void {
  const prev = flows[flowId] ?? 'idle';
  if (FLOW_PRIORITY[next] > FLOW_PRIORITY[prev]) {
    flows[flowId] = next;
  }
}

/**
 * 将引擎返回的实例详情（真实活动与变量）投影到解析后的 BPMN 定义模型上。
 * - 节点状态完全忠实于后端活动记录；
 * - 顺序流由于引擎存储层不持久化 SEQUENCE_FLOW 活动行，仅在起止节点均存在真实活动记录
 *   （或通过未落库直通网关连接且时序相容）时点亮对应连线，目标正运行中的入边点亮为 active 流动虚线。
 */
export function computeInstanceStatus(model: DefinitionModel, detail: InstanceDetail): InstanceStatus {
  const variablesByScope = new Map<number, Record<string, unknown>>();
  for (const scope of detail.variables ?? []) {
    if (scope.variables && Object.keys(scope.variables).length > 0) {
      variablesByScope.set(scope.scopeId, scope.variables);
    }
  }

  const visitsByNode = new Map<string, ActivityRow[]>();
  const explicitFlows = new Map<string, NodeState>();

  const sortedActivities = [...(detail.activities ?? [])].sort(
    (a, b) => (a.startTime - b.startTime) || (a.id - b.id),
  );

  for (const activity of sortedActivities) {
    const typeName = elementTypeName(activity.activityType);
    if (typeName === 'sequenceFlow') {
      explicitFlows.set(activity.activityDefinitionKey, mapActivityState(activity.state));
      continue;
    }
    const key = activity.activityDefinitionKey;
    if (!key) {
      continue;
    }
    const list = visitsByNode.get(key);
    if (list) {
      list.push(activity);
    } else {
      visitsByNode.set(key, [activity]);
    }
  }

  const nodes: Record<string, NodeStatus> = {};
  const visitedNodes = new Set<string>();

  for (const node of Object.values(model.nodes)) {
    const visits = visitsByNode.get(node.id) ?? [];
    if (visits.length > 0) {
      visitedNodes.add(node.id);
    }
    const activeCount = visits.filter((v) => {
      const s = mapActivityState(v.state);
      return s === 'active' || s === 'suspended';
    }).length;
    const latest = visits[visits.length - 1];
    let state: NodeState = 'idle';
    if (visits.some((v) => mapActivityState(v.state) === 'active')) {
      state = 'active';
    } else if (visits.some((v) => mapActivityState(v.state) === 'suspended')) {
      state = 'suspended';
    } else if (latest) {
      state = mapActivityState(latest.state);
    }
    nodes[node.id] = { node, state, visits, latest, activeCount };
  }

  const flows: Record<string, NodeState> = {};
  for (const flowId of Object.keys(model.flows)) {
    flows[flowId] = 'idle';
  }

  if (explicitFlows.size > 0) {
    for (const [flowId, state] of explicitFlows.entries()) {
      if (flowId in flows) {
        flows[flowId] = state;
      }
    }
  } else {
    // 1. 直接相邻且均存在真实活动记录的顺序流（时序相容才点亮，避免回环误亮反向边）
    const hasDirectIncoming = new Set<string>();
    for (const flow of Object.values(model.flows)) {
      const src = nodes[flow.source];
      const tgt = nodes[flow.target];
      if (!src || !tgt || src.visits.length === 0 || tgt.visits.length === 0) {
        continue;
      }
      const srcFirst = src.visits[0].startTime;
      const tgtLast = tgt.visits[tgt.visits.length - 1].startTime;
      if (srcFirst > 0 && tgtLast > 0 && srcFirst > tgtLast) {
        continue;
      }
      hasDirectIncoming.add(flow.target);
      mergeFlowState(flows, flow.id, tgt.state === 'active' ? 'active' : 'done');
    }

    // 2. 若某已访问节点没有直接已访问前驱，查找从已访问上游经未落库网关直通的最短路径
    for (const targetId of visitedNodes) {
      if (hasDirectIncoming.has(targetId)) {
        continue;
      }
      const tgt = nodes[targetId];
      if (!tgt || tgt.visits.length === 0) {
        continue;
      }
      const tgtFirst = tgt.visits[0].startTime;
      let best: { flows: string[]; transitNodes: string[]; sourceTime: number } | null = null;
      for (const sourceId of visitedNodes) {
        if (sourceId === targetId) {
          continue;
        }
        const src = nodes[sourceId];
        if (!src || src.visits.length === 0) {
          continue;
        }
        const srcTime = src.visits[src.visits.length - 1].startTime;
        if (srcTime > 0 && tgtFirst > 0 && srcTime > tgtFirst) {
          continue;
        }
        const path = findTransitPath(model, sourceId, targetId, visitedNodes);
        if (!path || path.flows.length <= 1) {
          continue;
        }
        if (
          !best
          || path.flows.length < best.flows.length
          || (path.flows.length === best.flows.length && srcTime > best.sourceTime)
        ) {
          best = { ...path, sourceTime: srcTime };
        }
      }
      if (best) {
        best.transitNodes.forEach((gid) => {
          if (nodes[gid] && nodes[gid].state === 'idle') {
            nodes[gid] = { ...nodes[gid], state: 'done' };
          }
        });
        best.flows.forEach((fid, idx) => {
          const isLast = idx === best!.flows.length - 1;
          mergeFlowState(flows, fid, isLast && tgt.state === 'active' ? 'active' : 'done');
        });
      }
    }
  }

  const currentNodeIds = model.order.filter((id) => {
    const state = nodes[id]?.state;
    return state === 'active' || state === 'suspended';
  });

  return {
    instanceId: detail.id,
    instanceState: detail.state,
    completed: detail.completed,
    nodes,
    flows,
    currentNodeIds,
    variablesByScope,
  };
}

/** 格式化耗时（ms → 简洁可读时长；无有效起止返回 '-'） */
export function formatDuration(startTime: number, endTime: number): string {
  if (!startTime || startTime < 0) {
    return '-';
  }
  const end = endTime > 0 ? endTime : Date.now();
  const diff = Math.max(0, end - startTime);
  if (diff < 1000) {
    return `${diff}ms`;
  }
  const seconds = Math.floor(diff / 1000);
  if (seconds < 60) {
    const tenths = Math.floor((diff % 1000) / 100);
    return tenths > 0 ? `${seconds}.${tenths}s` : `${seconds}s`;
  }
  const minutes = Math.floor(seconds / 60);
  const remSeconds = seconds % 60;
  if (minutes < 60) {
    return remSeconds > 0 ? `${minutes}m ${remSeconds}s` : `${minutes}m`;
  }
  const hours = Math.floor(minutes / 60);
  const remMinutes = minutes % 60;
  if (hours < 24) {
    return remMinutes > 0 ? `${hours}h ${remMinutes}m` : `${hours}h`;
  }
  const days = Math.floor(hours / 24);
  const remHours = hours % 24;
  return remHours > 0 ? `${days}d ${remHours}h` : `${days}d`;
}
