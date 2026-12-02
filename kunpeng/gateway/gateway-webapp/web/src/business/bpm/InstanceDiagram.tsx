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
import { forwardRef, useCallback, useEffect, useImperativeHandle, useMemo, useRef, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { Button, Empty, Spin } from 'antd';
import { CompressOutlined, ReloadOutlined, ZoomInOutlined, ZoomOutOutlined } from '@ant-design/icons';
import { I18nextProvider, useTranslation } from 'react-i18next';
import { NavigatedViewer } from '@kunpeng-io/bpmn-js';
import '@kunpeng-io/bpmn-js/styles';
import { i18n } from '../../i18n';
import { isFlowNodeType } from './definitionModel';
import type { InstanceStatus, NodeState } from './instanceStatus';
import {
  applyInstanceStatus,
  applySelection,
  fitDiagram,
  focusElement,
  type CanvasService,
  type DiagramElement,
  type ElementRegistryService,
  type NodeAnchorRenderer,
} from './diagramStatus';
import { nodeStateLabel } from './format';
import NodePopover, { NodeDetailContent, createOpenStore } from './NodePopover';

export interface InstanceDiagramHandle {
  focus: (elementId: string | null) => void;
}

interface InstanceDiagramProps {
  xml: string;
  mode: 'light' | 'dark';
  /** 实例状态；不传表示静态只读预览（如流程定义页） */
  status?: InstanceStatus | null;
  /** 外部受控选中节点（与底部流转明细/节点变量表双向联动） */
  focusId?: string | null;
  /** 外部受控悬停节点（仅高亮边框，不移动视口） */
  hoverId?: string | null;
  onSelect?: (elementId: string | null) => void;
  onHover?: (elementId: string | null) => void;
  onCopied?: () => void;
  height?: number | string;
  className?: string;
}

/** 未着色元素（定义预览、泳池、注释等）的明暗双档渲染基色 */
const RENDER_THEMES = {
  light: { defaultStrokeColor: '#52607a', defaultFillColor: '#ffffff', labelColor: '#1f2b3d' },
  dark: { defaultStrokeColor: '#8d99ae', defaultFillColor: '#1f242c', labelColor: '#d9e0ea' },
} as const;

const ZOOM_STEP = 1.2;
const MIN_ZOOM = 0.2;
const MAX_ZOOM = 4;
const PANEL_SCREEN_SCALE = 1.06;
const PANEL_BASE_HEIGHT = 388;
const PANEL_BASE_WIDTH = 360;
const PANEL_MAX_WIDTH_SHARE = 0.52;
const PANEL_GAP = 12;
const PANEL_MARGIN = 12;
const CLICK_TRAP_DISTANCE = 15;
const DRAG_THRESHOLD = 4;

const isNode = (el: DiagramElement) => !el.labelTarget && !el.waypoints && Boolean(el.parent);

interface EventBusLike {
  fire: (event: string, payload: Record<string, unknown>) => void;
}

interface MoveCanvasLike {
  isActive: () => boolean;
}

/**
 * 流程实例/定义只读流程图：
 * - 实例模式下采用元素级着色、进行中节点呼吸光晕、流入连线流动虚线、贴边选中外圈、节点副标与角标；
 * - 点击任意流程节点弹出锚定浮层卡片（NodePopover），呈现节点基本信息与该节点变量；
 * - 支持滚轮缩放、拖拽平移、右下角缩放/居中按钮、明暗主题切换与底部表格双向聚焦联动。
 */
const InstanceDiagram = forwardRef<InstanceDiagramHandle, InstanceDiagramProps>(function InstanceDiagram(
  {
    xml,
    mode,
    status = null,
    focusId,
    hoverId = null,
    onSelect,
    onHover,
    onCopied,
    height = 520,
    className = '',
  },
  ref,
) {
  const { t } = useTranslation();
  const canvasHostRef = useRef<HTMLDivElement>(null);
  const viewerRef = useRef<NavigatedViewer | null>(null);
  const readyRef = useRef(false);
  const cleanupRef = useRef<(() => void) | null>(null);
  const touchedRef = useRef(false);
  const hoverMarkerRef = useRef<string | null>(null);
  const focusRef = useRef<string | null>(null);
  const openStore = useMemo(createOpenStore, []);
  const openableRef = useRef<Set<string>>(new Set());
  const pressedRef = useRef<string | null>(null);
  const selfPickRef = useRef<string | null>(null);
  const [pickedId, setPickedId] = useState<string | null>(null);
  const selectedId = focusId !== undefined ? focusId : pickedId;

  const propsRef = useRef({ status, onSelect, onHover, onCopied });
  propsRef.current = { status, onSelect, onHover, onCopied };

  const [phase, setPhase] = useState<'loading' | 'ready' | 'error' | 'empty'>(xml ? 'loading' : 'empty');
  const [attempt, setAttempt] = useState(0);
  const [importSeq, setImportSeq] = useState(0);
  const [applied, setApplied] = useState(0);

  const currentAnchor = () => propsRef.current.status?.currentNodeIds[0] ?? null;

  const zoomBy = (factor: number) => {
    const viewer = viewerRef.current;
    if (!viewer || !readyRef.current) {
      return;
    }
    const canvas = viewer.get('canvas') as unknown as CanvasService;
    const current = canvas.zoom();
    const next = Math.min(MAX_ZOOM, Math.max(MIN_ZOOM, current * factor));
    if (next === current) {
      return;
    }
    touchedRef.current = true;
    canvas.zoom(next);
  };

  /** 整图适应并换算弹框缩放系数 --panel-zoom，使弹框随画布缩放且首屏比例舒适 */
  const fitView = useCallback((viewer: NavigatedViewer, anchorId?: string | null) => {
    fitDiagram(viewer, anchorId);
    const host = canvasHostRef.current;
    if (!host) {
      return;
    }
    const canvas = viewer.get('canvas') as unknown as CanvasService;
    const zoom = canvas.zoom() || 1;
    const screen = Math.max(
      0.25,
      Math.min(
        PANEL_SCREEN_SCALE,
        (host.clientHeight - 2 * PANEL_MARGIN) / PANEL_BASE_HEIGHT,
        (PANEL_MAX_WIDTH_SHARE * (host.clientWidth - 2 * PANEL_MARGIN)) / PANEL_BASE_WIDTH,
      ),
    );
    host.style.setProperty('--panel-zoom', String(screen / zoom));
  }, []);

  const centerDiagram = () => {
    const viewer = viewerRef.current;
    if (!viewer || !readyRef.current) {
      return;
    }
    touchedRef.current = false;
    fitView(viewer);
  };

  /** 动态计算展开中节点弹框的左右侧与垂直钳制位置，避免被画布四边裁切 */
  const placeOpenPanel = useCallback(() => {
    const viewer = viewerRef.current;
    const host = canvasHostRef.current;
    if (!viewer || !host) {
      return;
    }
    const anchor = host.querySelector<HTMLElement>('.bpm-panel-anchor.is-open');
    const box = anchor?.querySelector<HTMLElement>('.bpm-panel__box');
    if (!anchor || !box) {
      return;
    }
    const frame = host.getBoundingClientRect();
    const origin = anchor.getBoundingClientRect();
    const rect = box.getBoundingClientRect();
    if (!rect.width || !rect.height) {
      return;
    }
    const canvas = viewer.get('canvas') as unknown as CanvasService;
    const scale = canvas.zoom() || 1;
    const gap = PANEL_GAP * scale;
    const nodeWidth = parseFloat(getComputedStyle(anchor).getPropertyValue('--node-w')) * scale;
    const badge = anchor.closest('.djs-overlays')?.querySelector('.djs-overlay-bpm-badge .bpm-badge');
    const badgeRight = badge ? badge.getBoundingClientRect().right - origin.left : 0;
    const reach = Math.max(Number.isFinite(nodeWidth) ? nodeWidth : 0, badgeRight);

    const roomRight = frame.right - PANEL_MARGIN - (origin.left + reach + gap);
    const roomLeft = origin.left - gap - PANEL_MARGIN - frame.left;
    const wanted =
      rect.width > roomRight && roomLeft > roomRight
        ? origin.left - gap - rect.width
        : origin.left + reach + gap;
    const least = frame.left + PANEL_MARGIN;
    const left = Math.min(Math.max(wanted, least), Math.max(least, frame.right - PANEL_MARGIN - rect.width));
    anchor.style.setProperty('--panel-left', `${(left - origin.left) / scale}px`);

    let top = origin.top;
    if (top + rect.height > frame.bottom - PANEL_MARGIN) {
      top = frame.bottom - PANEL_MARGIN - rect.height;
    }
    if (top < frame.top + PANEL_MARGIN) {
      top = frame.top + PANEL_MARGIN;
    }
    anchor.style.setProperty('--panel-top', `${(top - origin.top) / scale}px`);
  }, []);

  useImperativeHandle(ref, () => ({
    focus: (elementId) => {
      const viewer = viewerRef.current;
      if (viewer && readyRef.current) {
        touchedRef.current = true;
        focusElement(viewer, elementId);
      }
    },
  }));

  const renderAnchor = useCallback<NodeAnchorRenderer>(
    (host, spec) => {
      openableRef.current.add(spec.elementId);
      const root = createRoot(host);
      root.render(
        <I18nextProvider i18n={i18n}>
          <NodePopover elementId={spec.elementId} store={openStore} onOpen={placeOpenPanel}>
            <NodeDetailContent
              node={spec.node}
              state={spec.state}
              visits={spec.visits}
              variablesByScope={spec.variablesByScope}
              onCopied={() => propsRef.current.onCopied?.()}
            />
          </NodePopover>
        </I18nextProvider>,
      );
      return () => {
        setTimeout(() => root.unmount(), 0);
      };
    },
    [openStore, placeOpenPanel],
  );

  // 初始化 NavigatedViewer（明暗切换时重建以同步 bpmnRenderer 默认色）
  useEffect(() => {
    const canvasHost = canvasHostRef.current;
    if (!canvasHost) {
      return undefined;
    }

    const viewer = new NavigatedViewer({
      container: canvasHost,
      bpmnRenderer: { ...RENDER_THEMES[mode] },
    });
    viewerRef.current = viewer;

    const markTouched = () => {
      touchedRef.current = true;
    };

    const pick = (elementId: string | null) => {
      selfPickRef.current = elementId;
      setPickedId(elementId);
      propsRef.current.onSelect?.(elementId);
    };

    const closeOnEscape = (event: KeyboardEvent) => {
      if (event.key !== 'Escape' || openStore.get() === null) {
        return;
      }
      event.stopPropagation();
      openStore.set(null);
    };

    const paper = () => canvasHost.querySelector('.djs-container > svg');
    let pressPoint: { x: number; y: number } | null = null;

    const rememberPress = (event: PointerEvent) => {
      const open = openStore.get();
      pressedRef.current = open;
      const target = event.target;
      if (!(target instanceof Node)) {
        return;
      }
      const block = canvasHost.parentElement;
      if (open && block && !block.contains(target)) {
        pressedRef.current = null;
        openStore.set(null);
      }
      pressPoint = paper()?.contains(target) ? { x: event.clientX, y: event.clientY } : null;
    };

    const markDragged = (event: PointerEvent) => {
      if (!pressPoint || event.buttons === 0) {
        return;
      }
      if (Math.hypot(event.clientX - pressPoint.x, event.clientY - pressPoint.y) < DRAG_THRESHOLD) {
        return;
      }
      touchedRef.current = true;
    };

    // 拖出画布外松手时冲掉 diagram-js 遗留的点击陷阱，避免吞掉下一次点击节点
    const moveCanvas = viewer.get('moveCanvas') as unknown as MoveCanvasLike;
    const eventBus = viewer.get('eventBus') as unknown as EventBusLike;
    const flushClickTrap = (event: MouseEvent) => {
      const svg = pressPoint && paper();
      const target = event.target;
      if (!svg || !pressPoint || (target instanceof Node && svg.contains(target)) || !moveCanvas?.isActive?.()) {
        return;
      }
      if (Math.hypot(event.clientX - pressPoint.x, event.clientY - pressPoint.y) <= CLICK_TRAP_DISTANCE) {
        return;
      }
      const canvas = viewer.get('canvas') as unknown as CanvasService;
      const root = canvas.getRootElement();
      eventBus.fire('element.click', {
        element: root,
        gfx: canvas.getGraphics(root),
        synthetic: true,
      });
    };

    viewer.on('element.click', (event: { element: DiagramElement; synthetic?: boolean }) => {
      if (event.synthetic) {
        return;
      }
      const element = event.element.labelTarget ?? event.element;
      const id = element.id ?? null;
      if (!isFlowNodeType(element.businessObject?.$type ?? '') && !element.waypoints) {
        openStore.set(null);
        pick(null);
        return;
      }
      if (id && isNode(element) && openableRef.current.has(id)) {
        openStore.set(pressedRef.current === id ? null : id);
        pressedRef.current = null;
      } else {
        openStore.set(null);
      }
      pick(id);
    });

    viewer.on('element.hover', (event: { element: DiagramElement }) => {
      const element = event.element.labelTarget ?? event.element;
      propsRef.current.onHover?.(isNode(element) ? (element.id ?? null) : null);
    });
    viewer.on('element.out', () => {
      propsRef.current.onHover?.(null);
    });
    viewer.on('canvas.viewbox.changed', placeOpenPanel);

    window.addEventListener('pointermove', markDragged, true);
    window.addEventListener('pointerdown', rememberPress, true);
    window.addEventListener('mouseup', flushClickTrap, true);
    window.addEventListener('keydown', closeOnEscape, true);
    canvasHost.addEventListener('wheel', markTouched, { passive: true });

    let resizeFrame = 0;
    const resizeObserver = new ResizeObserver(() => {
      cancelAnimationFrame(resizeFrame);
      resizeFrame = requestAnimationFrame(() => {
        if (!readyRef.current) {
          return;
        }
        (viewer.get('canvas') as unknown as CanvasService).resized();
        if (!touchedRef.current) {
          fitView(viewer, currentAnchor());
        } else {
          placeOpenPanel();
        }
      });
    });
    resizeObserver.observe(canvasHost);

    return () => {
      cancelAnimationFrame(resizeFrame);
      resizeObserver.disconnect();
      window.removeEventListener('pointermove', markDragged, true);
      window.removeEventListener('pointerdown', rememberPress, true);
      window.removeEventListener('mouseup', flushClickTrap, true);
      window.removeEventListener('keydown', closeOnEscape, true);
      canvasHost.removeEventListener('wheel', markTouched);
      cleanupRef.current?.();
      cleanupRef.current = null;
      readyRef.current = false;
      viewer.destroy();
      if (viewerRef.current === viewer) {
        viewerRef.current = null;
      }
    };
  }, [mode, openStore, fitView, placeOpenPanel]);

  // 导入 BPMN XML
  useEffect(() => {
    const viewer = viewerRef.current;
    if (!xml) {
      setPhase('empty');
      return undefined;
    }
    if (!viewer) {
      return undefined;
    }
    let cancelled = false;
    cleanupRef.current?.();
    cleanupRef.current = null;
    openStore.set(null);
    readyRef.current = false;
    touchedRef.current = false;
    setPhase('loading');

    viewer
      .importXML(xml)
      .then(() => {
        if (cancelled) {
          return;
        }
        fitView(viewer, currentAnchor());
        readyRef.current = true;
        setPhase('ready');
        setImportSeq((seq) => seq + 1);
      })
      .catch(() => {
        if (!cancelled) {
          setPhase('error');
        }
      });

    return () => {
      cancelled = true;
    };
  }, [xml, mode, attempt, openStore, fitView]);

  // 叠加实例状态着色、动效与弹框锚点（必须以 importSeq + readyRef 守卫，防止明暗切换重建 viewer 时 phase 批处理跳过重跑）
  const captionForState = useCallback((state: NodeState) => nodeStateLabel(t, state), [t]);
  useEffect(() => {
    if (!readyRef.current || phase !== 'ready' || importSeq === 0) {
      return;
    }
    const viewer = viewerRef.current;
    if (!viewer) {
      return;
    }
    cleanupRef.current?.();
    cleanupRef.current = null;
    openStore.set(null);
    openableRef.current = new Set();
    hoverMarkerRef.current = null;

    if (status) {
      cleanupRef.current = applyInstanceStatus(viewer, {
        status,
        captionForState,
        renderAnchor,
      });
    }
    setApplied((v) => v + 1);
  }, [importSeq, phase, status, mode, captionForState, renderAnchor, openStore]);

  // 悬停边框高亮（仅切换 marker，不触发重绘）
  useEffect(() => {
    const viewer = viewerRef.current;
    if (!readyRef.current || phase !== 'ready' || !viewer) {
      return;
    }
    const canvas = viewer.get('canvas') as unknown as CanvasService;
    const registry = viewer.get('elementRegistry') as unknown as ElementRegistryService;
    const prev = hoverMarkerRef.current;
    if (prev && prev !== hoverId && registry.get(prev)) {
      canvas.removeMarker(prev, 'bpm-hover');
    }
    hoverMarkerRef.current = hoverId;
    if (hoverId && registry.get(hoverId)) {
      canvas.addMarker(hoverId, 'bpm-hover');
    }
  }, [importSeq, phase, hoverId, applied]);

  // 选中外圈（贴边克隆 SVG 轮廓）
  useEffect(() => {
    const viewer = viewerRef.current;
    if (!readyRef.current || phase !== 'ready' || !viewer || !selectedId) {
      return undefined;
    }
    return applySelection(viewer, selectedId);
  }, [importSeq, phase, selectedId, applied]);

  // 选中切到其他节点时关闭原节点弹框
  useEffect(() => {
    const openId = openStore.get();
    if (openId && openId !== selectedId) {
      openStore.set(null);
    }
  }, [selectedId, openStore]);

  // 外部（如底部表格点击）改变 focusId 时平滑居中定位；图内自行点击仅标选中不跳视口
  useEffect(() => {
    const viewer = viewerRef.current;
    if (!readyRef.current || phase !== 'ready' || !viewer) {
      return;
    }
    const prev = focusRef.current;
    focusRef.current = selectedId;
    const selfPicked = selfPickRef.current === selectedId;
    selfPickRef.current = null;
    if (selectedId && !selfPicked) {
      touchedRef.current = true;
      focusElement(viewer, selectedId);
    } else if (!selectedId && prev) {
      touchedRef.current = false;
      fitView(viewer, currentAnchor());
    }
  }, [importSeq, phase, selectedId, fitView]);

  return (
    <div
      className={`bpm-diagram ${status ? 'bpm-diagram--instance' : ''} ${className}`}
      style={{ height }}
    >
      <div className="bpm-diagram__canvas" ref={canvasHostRef} />
      {phase === 'loading' && (
        <div className="bpm-diagram__state">
          <Spin description={t('biz.bpm.loadingDiagram')}>
            <div style={{ width: 160, height: 24 }} />
          </Spin>
        </div>
      )}
      {phase === 'error' && (
        <div className="bpm-diagram__state">
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('biz.diagram.renderFailed')}>
            <Button icon={<ReloadOutlined />} onClick={() => setAttempt((v) => v + 1)}>
              {t('biz.bpm.reloadDiagram')}
            </Button>
          </Empty>
        </div>
      )}
      {phase === 'empty' && (
        <div className="bpm-diagram__state">
          <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('biz.instance.definitionMissing')} />
        </div>
      )}
      {phase === 'ready' && (
        <div className="bpm-diagram__zoom">
          <button type="button" title={t('biz.bpm.zoomIn')} aria-label={t('biz.bpm.zoomIn')} onClick={() => zoomBy(ZOOM_STEP)}>
            <ZoomInOutlined />
          </button>
          <button type="button" title={t('biz.bpm.zoomOut')} aria-label={t('biz.bpm.zoomOut')} onClick={() => zoomBy(1 / ZOOM_STEP)}>
            <ZoomOutOutlined />
          </button>
          <button type="button" title={t('biz.bpm.fitView')} aria-label={t('biz.bpm.fitView')} onClick={centerDiagram}>
            <CompressOutlined />
          </button>
        </div>
      )}
    </div>
  );
});

export default InstanceDiagram;
