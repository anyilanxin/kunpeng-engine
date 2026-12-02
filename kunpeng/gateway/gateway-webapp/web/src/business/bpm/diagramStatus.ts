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
import type { NavigatedViewer } from '@kunpeng-io/bpmn-js';
import type { ActivityRow } from '../queryApi';
import { isFlowNodeType, isTaskLikeType, type DefinitionNode } from './definitionModel';
import type { InstanceStatus, NodeState } from './instanceStatus';

/** diagram-js 运行时元素的最小结构声明（避免跨包导入未声明的传递依赖类型） */
export interface DiagramElement {
  id: string;
  type: string;
  x?: number;
  y?: number;
  width?: number;
  height?: number;
  parent?: DiagramElement | null;
  labelTarget?: DiagramElement | null;
  waypoints?: Array<{ x: number; y: number }>;
  host?: DiagramElement;
  markers?: Set<string>;
  colors?: { fill?: string; stroke?: string };
  businessObject?: { $type?: string; name?: string; [key: string]: unknown };
}

export interface Viewbox {
  x: number;
  y: number;
  width: number;
  height: number;
  scale?: number;
  inner: { x: number; y: number; width: number; height: number };
  outer: { width: number; height: number };
}

export interface CanvasService {
  getContainer: () => HTMLElement;
  getRootElement: () => DiagramElement;
  getGraphics: (element: DiagramElement | string) => SVGElement;
  addMarker: (element: DiagramElement | string, marker: string) => void;
  removeMarker: (element: DiagramElement | string, marker: string) => void;
  zoom: (newScale?: number | 'fit-viewport', center?: { x: number; y: number } | 'auto') => number;
  viewbox: (box?: { x: number; y: number; width: number; height: number }) => Viewbox;
  scrollToElement: (element: DiagramElement | DiagramElement[], padding?: number) => void;
  resized: () => void;
}

export interface ElementRegistryService {
  get: (id: string) => DiagramElement | undefined;
  getAll: () => DiagramElement[];
  getGraphics: (element: DiagramElement | string) => SVGElement;
}

export interface GraphicsFactoryService {
  update: (type: 'shape' | 'connection', element: DiagramElement, gfx: SVGElement) => void;
}

export interface OverlaysService {
  add: (
    element: DiagramElement | string,
    type: string,
    attrs: {
      html: HTMLElement;
      position: { top?: number; left?: number; right?: number; bottom?: number };
      scale?: boolean;
      show?: { minZoom?: number; maxZoom?: number };
    },
  ) => string;
  remove: (id: string) => void;
}

/** 节点弹框锚点上下文：传给 React 渲染器以呈现节点基本信息与节点变量 */
export interface NodeAnchorSpec {
  elementId: string;
  state: NodeState;
  node: DefinitionNode;
  visits: ActivityRow[];
  variablesByScope: Map<number, Record<string, unknown>>;
}

export type NodeAnchorRenderer = (host: HTMLElement, spec: NodeAnchorSpec) => () => void;

export interface ApplyStatusOptions {
  status: InstanceStatus;
  /** 将六态转为节点下方简洁状态文案（走 i18n） */
  captionForState: (state: NodeState) => string;
  /** 渲染节点点击弹框锚点 */
  renderAnchor?: NodeAnchorRenderer;
}

const SVG_NS = 'http://www.w3.org/2000/svg';
const SELECT_OFFSET = 5;
const MIN_READABLE_SCALE = 0.5;
const FIT_PADDING = { top: 44, right: 54, bottom: 44, left: 44 };
const FIT_PADDING_FULL_WIDTH = 900;

const isFlowNode = (el: DiagramElement) => isFlowNodeType(el.businessObject?.$type ?? '');
const isTaskLike = (el: DiagramElement) => isTaskLikeType(el.businessObject?.$type ?? '');
const badgeFits = (el: DiagramElement) => (el.width ?? 0) >= 50 && (el.height ?? 0) >= 28;

/** 计算挂在宿主上的边界事件伸出下沿高度，避免节点下方副标与边界事件重叠 */
function hangBelow(element: DiagramElement, all: DiagramElement[]): number {
  const baseBottom = (element.y ?? 0) + (element.height ?? 0);
  let extra = 0;
  for (const item of all) {
    if (item.host === element) {
      const bottom = (item.y ?? 0) + (item.height ?? 0);
      if (bottom - baseBottom > extra) {
        extra = bottom - baseBottom;
      }
    }
  }
  return extra;
}

type ColorToken = 'done' | 'active' | 'warn' | 'danger' | 'idle';

const STATE_TO_TOKEN: Record<NodeState, ColorToken> = {
  done: 'done',
  active: 'active',
  suspended: 'warn',
  terminated: 'danger',
  canceled: 'idle',
  idle: 'idle',
};

/** 从画布容器的计算样式读取明/暗主题对应的 --bpm-* 调色板 */
function readPalette(container: HTMLElement) {
  const styles = getComputedStyle(container);
  const read = (name: string) => styles.getPropertyValue(name).trim();
  const node = {} as Record<NodeState, { fill: string; stroke: string }>;
  const flow = {} as Record<NodeState, { stroke: string }>;

  (Object.keys(STATE_TO_TOKEN) as NodeState[]).forEach((state) => {
    const token = STATE_TO_TOKEN[state];
    const stroke = read(`--bpm-${token}`) || '#52607a';
    const fill = read(`--bpm-${token}-fill`) || '#ffffff';
    const line = read(`--bpm-${token}-line`) || stroke;
    node[state] = { fill, stroke };
    flow[state] = { stroke: line };
  });

  return { node, flow };
}

function stateOf(element: DiagramElement, status: InstanceStatus): NodeState | null {
  if (element.waypoints) {
    return element.businessObject?.$type === 'bpmn:SequenceFlow'
      ? (status.flows[element.id] ?? 'idle')
      : null;
  }
  return isFlowNode(element) ? (status.nodes[element.id]?.state ?? 'idle') : null;
}

function createBadge(text: string, state: NodeState): HTMLElement {
  const badge = document.createElement('div');
  badge.className = `bpm-badge bpm-st-${state}`;
  const num = document.createElement('b');
  num.className = 'bpm-badge__num';
  num.textContent = text;
  badge.appendChild(num);
  return badge;
}

function createCaption(text: string, state: NodeState): HTMLElement {
  const caption = document.createElement('div');
  caption.className = `bpm-caption bpm-st-${state}`;
  const span = document.createElement('span');
  span.textContent = text;
  caption.appendChild(span);
  return caption;
}

function addPanelAnchor(overlays: OverlaysService, element: DiagramElement, host: HTMLElement): string {
  host.style.setProperty('--node-w', `${element.width ?? 100}px`);
  return overlays.add(element, 'bpm-anchor', {
    html: host,
    position: { top: 0, left: 0 },
    scale: true,
  });
}

/**
 * 将流程实例状态落到 NavigatedViewer 上：
 * 1. 通过元素级 `element.colors` + `graphicsFactory.update` 同步本体/图标/连线/箭头/标签色；
 * 2. 挂 `bpm-node`/`bpm-flow` + `bpm-st-*` marker 驱动光晕、虚线流动、悬停与灰显；
 * 3. 挂载节点下方状态副标、多轮次计数角标与点击弹框锚点。
 */
export function applyInstanceStatus(viewer: NavigatedViewer, options: ApplyStatusOptions): () => void {
  const { status, captionForState, renderAnchor } = options;
  const canvas = viewer.get('canvas') as unknown as CanvasService;
  const registry = viewer.get('elementRegistry') as unknown as ElementRegistryService;
  const graphicsFactory = viewer.get('graphicsFactory') as unknown as GraphicsFactoryService;
  const overlays = viewer.get('overlays') as unknown as OverlaysService;
  const palette = readPalette(canvas.getContainer());

  const elements = registry
    .getAll()
    .filter((el) => Boolean(el.parent) && el.type !== 'root');
  const overlayIds: string[] = [];
  const anchorCleanups: Array<() => void> = [];

  const bodies = elements.filter((el) => !el.labelTarget);
  for (const element of bodies) {
    const state = stateOf(element, status);
    const hadColors = element.colors !== undefined;
    element.colors = state
      ? { ...(element.waypoints ? palette.flow[state] : palette.node[state]) }
      : undefined;

    for (const marker of Array.from(element.markers ?? [])) {
      if (marker.startsWith('bpm-')) {
        canvas.removeMarker(element, marker);
      }
    }
    if (state) {
      canvas.addMarker(element, element.waypoints ? 'bpm-flow' : 'bpm-node');
      canvas.addMarker(element, `bpm-st-${state}`);
    }
    if (hadColors || state) {
      const gfx = registry.getGraphics(element);
      if (gfx) {
        graphicsFactory.update(element.waypoints ? 'connection' : 'shape', element, gfx);
      }
    }
  }

  // 外部标签字色依赖宿主的有效描边色，必须在宿主更新之后重绘
  for (const label of elements.filter((el) => el.labelTarget)) {
    const gfx = registry.getGraphics(label);
    if (gfx) {
      graphicsFactory.update('shape', label, gfx);
    }
  }

  // 挂载节点点击弹框锚点、任务下方副标与多轮次角标
  for (const element of bodies.filter((el) => !el.waypoints && isFlowNode(el))) {
    const nodeStatus = status.nodes[element.id];
    const state: NodeState = nodeStatus?.state ?? 'idle';
    const node: DefinitionNode = nodeStatus?.node ?? {
      id: element.id,
      type: element.businessObject?.$type ?? 'bpmn:Task',
      name: element.businessObject?.name,
    };
    const visits = nodeStatus?.visits ?? [];

    if (visits.length > 1 && badgeFits(element)) {
      overlayIds.push(
        overlays.add(element, 'bpm-badge', {
          html: createBadge(`×${visits.length}`, state),
          position: { bottom: 0, right: 0 },
          scale: true,
          show: { minZoom: 0.2 },
        }),
      );
    }

    if (renderAnchor) {
      const host = document.createElement('div');
      anchorCleanups.push(
        renderAnchor(host, {
          elementId: element.id,
          state,
          node,
          visits,
          variablesByScope: status.variablesByScope,
        }),
      );
      overlayIds.push(addPanelAnchor(overlays, element, host));
    }

    if (isTaskLike(element)) {
      const html = createCaption(captionForState(state), state);
      html.style.width = `${element.width ?? 100}px`;
      overlayIds.push(
        overlays.add(element, 'bpm-caption', {
          html,
          position: { top: (element.height ?? 80) + hangBelow(element, elements), left: 0 },
          scale: true,
          show: { minZoom: 0.42 },
        }),
      );
    }
  }

  return () => {
    for (const cleanup of anchorCleanups) {
      cleanup();
    }
    for (const id of overlayIds) {
      try {
        overlays.remove(id);
      } catch {
        // viewer 已销毁时静默忽略
      }
    }
  };
}

/**
 * 选中态外圈：沿图形轮廓几何克隆 2px 主题色外框（圆角矩形/圆/菱形贴边，随画布缩放），连线仅加粗描边。
 */
export function applySelection(viewer: NavigatedViewer, elementId: string): () => void {
  const canvas = viewer.get('canvas') as unknown as CanvasService;
  const registry = viewer.get('elementRegistry') as unknown as ElementRegistryService;
  const element = registry.get(elementId);
  if (!element || element.labelTarget) {
    return () => {};
  }
  canvas.addMarker(element, 'bpm-focus');
  if (element.waypoints) {
    return () => {
      try {
        canvas.removeMarker(element, 'bpm-focus');
      } catch {
        // 忽略销毁期清理
      }
    };
  }

  const gfx = registry.getGraphics(element);
  const visual = gfx?.querySelector('.djs-visual');
  const body = visual?.firstElementChild;
  let outline: Element | null = null;
  if (visual && body instanceof SVGGraphicsElement) {
    try {
      const box = body.getBBox();
      if (box.width > 0 && box.height > 0) {
        const cx = box.x + box.width / 2;
        const cy = box.y + box.height / 2;
        outline = document.createElementNS(SVG_NS, 'g');
        outline.setAttribute('class', 'bpm-select-outline');
        outline.setAttribute(
          'transform',
          `translate(${cx} ${cy}) scale(${(box.width + SELECT_OFFSET * 2) / box.width} ${(box.height + SELECT_OFFSET * 2) / box.height}) translate(${-cx} ${-cy})`,
        );
        const ring = body.cloneNode(false) as SVGElement;
        ring.removeAttribute('style');
        ring.removeAttribute('class');
        outline.appendChild(ring);
        visual.appendChild(outline);
      }
    } catch {
      // 未布局完成时仅保留 marker
    }
  }

  return () => {
    outline?.remove();
    try {
      canvas.removeMarker(element, 'bpm-focus');
    } catch {
      // 忽略销毁期清理
    }
  };
}

/** 整图适应画布并保留四周留白（避开右下角缩放控件）；窄画布保持可读缩放并锚定运行中节点 */
export function fitDiagram(viewer: NavigatedViewer, anchorId?: string | null): void {
  const canvas = viewer.get('canvas') as unknown as CanvasService;
  const registry = viewer.get('elementRegistry') as unknown as ElementRegistryService;
  const { inner, outer } = canvas.viewbox();
  if (!inner.width || !inner.height || !outer.width || !outer.height) {
    return;
  }
  const squeeze = Math.min(1, outer.width / FIT_PADDING_FULL_WIDTH);
  const padding = {
    top: FIT_PADDING.top * squeeze,
    right: FIT_PADDING.right * squeeze,
    bottom: FIT_PADDING.bottom * squeeze,
    left: FIT_PADDING.left * squeeze,
  };
  const fit = Math.min(
    (outer.width - padding.left - padding.right) / inner.width,
    (outer.height - padding.top - padding.bottom) / inner.height,
    1.15,
  );
  if (!(fit > 0)) {
    return;
  }
  const anchor = fit < MIN_READABLE_SCALE && anchorId ? registry.get(anchorId) : undefined;
  const scale = anchor && !anchor.waypoints ? Math.max(fit, MIN_READABLE_SCALE) : fit;
  const center = anchor && !anchor.waypoints
    ? { x: (anchor.x ?? 0) + (anchor.width ?? 0) / 2, y: (anchor.y ?? 0) + (anchor.height ?? 0) / 2 }
    : { x: inner.x + inner.width / 2, y: inner.y + inner.height / 2 };

  canvas.viewbox({
    x: center.x - outer.width / scale / 2,
    y: center.y - (outer.height + padding.top - padding.bottom) / scale / 2,
    width: outer.width / scale,
    height: outer.height / scale,
  });
}

/** 将画布视野平滑聚焦到指定元素（缩放偏小时先放至可读比例再居中） */
export function focusElement(viewer: NavigatedViewer, elementId: string | null): void {
  if (!elementId) {
    return;
  }
  const canvas = viewer.get('canvas') as unknown as CanvasService;
  const registry = viewer.get('elementRegistry') as unknown as ElementRegistryService;
  const target = registry.get(elementId);
  if (!target) {
    return;
  }
  if (canvas.zoom() < 0.75 && !target.waypoints) {
    canvas.zoom(0.88, {
      x: (target.x ?? 0) + (target.width ?? 0) / 2,
      y: (target.y ?? 0) + (target.height ?? 0) / 2,
    });
  }
  canvas.scrollToElement(target, 140);
}
