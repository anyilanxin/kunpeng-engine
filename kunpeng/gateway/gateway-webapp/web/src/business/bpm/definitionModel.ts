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

/** 流程定义图节点（从 BPMN XML 解析） */
export interface DefinitionNode {
  id: string;
  /** BPMN 带命名空间类型，如 bpmn:UserTask */
  type: string;
  name?: string;
  /** 边界事件宿主节点 id */
  attachedTo?: string;
  /** 是否多实例（会签） */
  multiInstance?: boolean;
}

/** 流程定义顺序流（从 BPMN XML 解析） */
export interface DefinitionFlow {
  id: string;
  source: string;
  target: string;
  name?: string;
  condition?: string;
}

/** 流程定义图模型：节点 + 顺序流邻接表 + DI 视觉序 */
export interface DefinitionModel {
  processId: string;
  processName?: string;
  nodes: Record<string, DefinitionNode>;
  flows: Record<string, DefinitionFlow>;
  outgoing: Record<string, string[]>;
  incoming: Record<string, string[]>;
  /** 图上节点 id，按 DI 从左到右、从上到下排序 */
  order: string[];
}

/**
 * 统一归一化 BPMN 元素类型名为小驼峰（如 bpmn:UserTask / USER_TASK / userTask → userTask）。
 * 兼容 XML 元素名与引擎 BpmnElementType 枚举名两种格式。
 */
export function elementTypeName(type: string): string {
  if (!type) {
    return '';
  }
  const stripped = type.replace(/^bpmn:/i, '');
  if (stripped.includes('_') || stripped === stripped.toUpperCase()) {
    return stripped
      .toLowerCase()
      .replace(/_([a-z])/g, (_, ch: string) => ch.toUpperCase());
  }
  return stripped.charAt(0).toLowerCase() + stripped.slice(1);
}

const GATEWAY_TYPES = new Set([
  'exclusiveGateway',
  'parallelGateway',
  'inclusiveGateway',
  'eventBasedGateway',
  'complexGateway',
]);

const FLOW_NODE_TYPES = new Set([
  'userTask',
  'serviceTask',
  'scriptTask',
  'sendTask',
  'receiveTask',
  'manualTask',
  'businessRuleTask',
  'task',
  'callActivity',
  'subProcess',
  'adHocSubProcess',
  'eventSubProcess',
  'transaction',
  'startEvent',
  'endEvent',
  'intermediateCatchEvent',
  'intermediateThrowEvent',
  'boundaryEvent',
  'exclusiveGateway',
  'parallelGateway',
  'inclusiveGateway',
  'eventBasedGateway',
  'complexGateway',
]);

/** 会被流程经过的节点（任务、事件、网关、子流程），实例图给这类节点着色并支持点击查看 */
export function isFlowNodeType(type: string): boolean {
  return FLOW_NODE_TYPES.has(elementTypeName(type));
}

/** 任务类业务元素（任务、子流程、调用活动）：适合在下方挂载状态副标与右下角多轮次角标 */
export function isTaskLikeType(type: string): boolean {
  const name = elementTypeName(type);
  return name.endsWith('Task') || name === 'task' || name === 'subProcess' || name === 'adHocSubProcess' || name === 'callActivity';
}

/** 网关或中间直通节点（用于在引擎未落网关行时补齐相邻已访问节点间的连线路径） */
export function isTransitType(type: string): boolean {
  const name = elementTypeName(type);
  return GATEWAY_TYPES.has(name) || name === 'intermediateCatchEvent' || name === 'intermediateThrowEvent';
}

const modelCache = new Map<string, DefinitionModel>();

const EMPTY_MODEL: DefinitionModel = {
  processId: '',
  nodes: {},
  flows: {},
  outgoing: {},
  incoming: {},
  order: [],
};

/** 将 BPMN 2.0 XML 解析为轻量的图模型（带 32 条 LRU 形态缓存） */
export function parseDefinition(xml: string): DefinitionModel {
  if (!xml) {
    return EMPTY_MODEL;
  }
  const cached = modelCache.get(xml);
  if (cached) {
    return cached;
  }

  const doc = new DOMParser().parseFromString(xml, 'application/xml');
  const nodes: Record<string, DefinitionNode> = {};
  const flows: Record<string, DefinitionFlow> = {};
  const outgoing: Record<string, string[]> = {};
  const incoming: Record<string, string[]> = {};
  const positioned = new Map<string, { x: number; y: number }>();

  const all = Array.from(doc.getElementsByTagName('*'));
  let processId = '';
  let processName: string | undefined;

  for (const element of all) {
    const localName = element.localName;
    const id = element.getAttribute('id');
    if (localName === 'process' && id && !processId) {
      processId = id;
      processName = element.getAttribute('name') ?? undefined;
      continue;
    }
    if (localName === 'BPMNShape') {
      const bpmnElement = element.getAttribute('bpmnElement');
      const bounds = Array.from(element.children).find((child) => child.localName === 'Bounds');
      if (bpmnElement && bounds) {
        positioned.set(bpmnElement, {
          x: Number(bounds.getAttribute('x') ?? 0),
          y: Number(bounds.getAttribute('y') ?? 0),
        });
      }
      continue;
    }
    if (localName === 'sequenceFlow' && id) {
      const condition = Array.from(element.children).find((child) => child.localName === 'conditionExpression');
      flows[id] = {
        id,
        source: element.getAttribute('sourceRef') ?? '',
        target: element.getAttribute('targetRef') ?? '',
        name: element.getAttribute('name') ?? undefined,
        condition: condition?.textContent?.trim() || undefined,
      };
      continue;
    }
    if (!id) {
      continue;
    }
    const normalized = elementTypeName(localName);
    if (!FLOW_NODE_TYPES.has(normalized)) {
      continue;
    }
    const node: DefinitionNode = {
      id,
      type: `bpmn:${normalized.charAt(0).toUpperCase()}${normalized.slice(1)}`,
    };
    const name = element.getAttribute('name');
    if (name) {
      node.name = name;
    }
    const attachedTo = element.getAttribute('attachedToRef');
    if (attachedTo) {
      node.attachedTo = attachedTo;
    }
    for (const child of Array.from(element.children)) {
      if (child.localName === 'multiInstanceLoopCharacteristics') {
        node.multiInstance = true;
      }
    }
    nodes[id] = node;
  }

  for (const flow of Object.values(flows)) {
    if (flow.source) {
      (outgoing[flow.source] ??= []).push(flow.id);
    }
    if (flow.target) {
      (incoming[flow.target] ??= []).push(flow.id);
    }
  }

  const order = Object.keys(nodes).sort((left, right) => {
    const a = positioned.get(left);
    const b = positioned.get(right);
    if (!a || !b) {
      return a ? -1 : b ? 1 : left.localeCompare(right);
    }
    return a.x - b.x || a.y - b.y;
  });

  const model: DefinitionModel = {
    processId: processId || order[0] || '',
    processName,
    nodes,
    flows,
    outgoing,
    incoming,
    order,
  };
  if (modelCache.size >= 32) {
    modelCache.clear();
  }
  modelCache.set(xml, model);
  return model;
}

/**
 * 查找从 from 到 to 的最短直通路径（中间仅经过未落库的网关或中间事件），
 * 返回途经的 `{ flows, transitNodes }`；不可达时返回 null。
 */
export function findTransitPath(
  model: DefinitionModel,
  from: string,
  to: string,
  visitedNodes: Set<string>,
): { flows: string[]; transitNodes: string[] } | null {
  if (from === to) {
    return null;
  }
  const queue: Array<{ node: string; flows: string[]; transitNodes: string[] }> = [
    { node: from, flows: [], transitNodes: [] },
  ];
  const seen = new Set<string>([from]);

  while (queue.length > 0) {
    const current = queue.shift()!;
    for (const flowId of model.outgoing[current.node] ?? []) {
      const flow = model.flows[flowId];
      if (!flow) {
        continue;
      }
      const nextFlows = [...current.flows, flowId];
      if (flow.target === to) {
        return { flows: nextFlows, transitNodes: current.transitNodes };
      }
      if (seen.has(flow.target) || visitedNodes.has(flow.target)) {
        continue;
      }
      const targetNode = model.nodes[flow.target];
      if (targetNode && isTransitType(targetNode.type)) {
        seen.add(flow.target);
        queue.push({
          node: flow.target,
          flows: nextFlows,
          transitNodes: [...current.transitNodes, flow.target],
        });
      }
    }
  }
  return null;
}
