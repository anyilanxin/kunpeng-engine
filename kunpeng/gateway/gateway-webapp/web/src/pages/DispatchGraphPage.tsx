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
import { api, dispatchBalance, dispatchChangePartitions, dispatchChangeReplication, time } from '../api';
import { usePolling } from '../usePolling';
import { useFillHeight } from '../hooks/useFillHeight';
import { ErrorAlert } from '../components/ErrorAlert';
import { StateTag } from '../components/StatusBadge';
import SectionHeader from '../components/SectionHeader';
import type { AdminClusterMetaVo, AdminDispatchPlanVo, DispatchExecutionVo, DispatchOpVo, DispatchPlanVo, DispatchVo, PartitionInfoMetaVo } from '../types';
import { Alert, App, Button, Drawer, Empty, InputNumber, Modal, Popover, Segmented, Table, Tag, Tooltip } from 'antd';
import { CaretRightOutlined, EyeOutlined, NodeIndexOutlined, PlusOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { useCallback, useEffect, useLayoutEffect, useMemo, useRef, useState } from 'react';
import { shortNodeName } from '../utils/cluster';

/** 执行终态（明细级）：已完结的执行不再点亮 */
const TERMINAL_EXEC_STATES = new Set(['SUCCEED', 'FAILED']);
/** SSE 事件合并窗口：同窗到达的调度通知合并为一次查询刷新（防 STEP 连发惊群） */
const EVENT_MERGE_WINDOW_MS = 200;
/** 计划终态 */
const TERMINAL_PLAN_STATES = new Set(['SUCCEED', 'FAILED']);
/** 执行操作类型 → 徽章色族：扩容/解冻蓝、缩减/冻结橙、资源迁移紫、配置青 */
const EXEC_TYPE_FAMILY: Record<string, string> = {
  BOOTSTRAP: 'grow',
  JOIN: 'grow',
  RESUME: 'grow',
  LEAVE: 'shrink',
  STOP: 'shrink',
  FREEZE: 'shrink',
  BOOTSTRAP_SOURCE_DATA_TRANSFER: 'move',
  BOOTSTRAP_SOURCE_TRANSFER: 'move',
  LEAVE_SOURCE_DATA_TRANSFER: 'move',
  LEAVE_SOURCE_TRANSFER: 'move',
  SOURCE_DATA_TRANSFER: 'move',
  SOURCE_TRANSFER: 'move',
  CONFIG_CHANGE: 'config',
};

/** 分区动态符号：新增 + / 数据转移 ⇄ / 删除 × / 配置 · */
const PD_SYMBOL: Record<string, string> = { grow: ' +', move: ' ⇄', shrink: ' ×', config: ' ·' };

/** 步骤行类型徽章：分区操作类型优先（旧网关未返回时回退执行消息种类） */
function ExecTypeBadge({ execution }: { execution: DispatchExecutionVo }) {
  const { t } = useTranslation();
  if (execution.executionType) {
    const family = EXEC_TYPE_FAMILY[execution.executionType] ?? 'config';
    return (
      <span className={`dispatch-exec-type dispatch-exec-type--${family}`}>
        {t(`app.dispatch.execTypes.${execution.executionType}`, execution.executionType)}
      </span>
    );
  }
  if (execution.planType) {
    return (
      <span className="dispatch-exec-type dispatch-exec-type--kind">
        {t(`app.dispatch.kinds.${execution.planType}`, execution.planType)}
      </span>
    );
  }
  return null;
}

/** 节点行聚合：承载副本 chips（落位事实/主副本/迁入）+ 参与执行进度 */
interface NodeRow {
  member: string;
  /** 副本位 chips：kind = 分区操作类型（新增/迁移重排/保持，色族与执行明细 ExecTypeBadge 同源） */
  chips: { pid: number; primary: boolean; settled: boolean; kind: 'grow' | 'move' | 'config' }[];
  settledCount: number;
  live: boolean;
  /** 执行维度：该成员名下已完成/在途执行数（非配对计划下的点亮通道，与执行明细同口径） */
  execDone: number;
  execTotal: number;
}

type DispatchPlane = 'business' | 'admin';

/** 管理面结构归一化：admin 的 meta/lastMeta 是单分区对象，转数组复用同一模型 */
function adminPlanOf(plan: AdminDispatchPlanVo | null | undefined): DispatchPlanVo | null {
  if (!plan) {
    return null;
  }
  return {
    ...plan,
    oldPartitionsCount: 1,
    expectPartitionsCount: 1,
    transferSourceId: [],
    meta: plan.meta ? [plan.meta] : [],
    oldMeta: plan.oldMeta ? [plan.oldMeta] : [],
  };
}

function adminClusterMetaOf(cm: AdminClusterMetaVo | null | undefined) {
  if (!cm) {
    return undefined;
  }
  return {
    ...cm,
    currentPartitionCount: 1,
    meta: cm.meta ? [cm.meta] : [],
    lastMeta: cm.lastMeta ? [cm.lastMeta] : [],
  };
}

/** 数据模型（实时拓扑）：展示拓扑 = 在途/最近计划的目标拓扑（无计划时回落当前元数据）；
 *  节点 = 拓扑成员 ∪ 执行成员（含已离席目标）；执行↔分区按「分区序 × 优先级降序」序列配对 */
function buildGraphModel(data: DispatchVo | undefined, plane: DispatchPlane) {
  const plan = plane === 'admin' ? adminPlanOf(data?.admin?.dispatchPlan) : data?.business?.dispatchPlan;
  const clusterMeta = plane === 'admin' ? adminClusterMetaOf(data?.admin?.clusterMeta) : data?.business?.clusterMeta;
  const current = clusterMeta?.meta ?? [];
  const view = plan?.meta?.length ? plan.meta : current;
  const partitions = [...view].sort((a, b) => a.partitionId - b.partitionId);
  const executions = [...(plan?.executionPlan ?? [])].sort((a, b) => a.executionOrder - b.executionOrder);
  const nodeSet = new Set<string>();
  partitions.forEach((p) => p.partitionMembers.forEach((m) => nodeSet.add(m.memberId)));
  executions.forEach((e) => e.memberId && nodeSet.add(e.memberId));
  const nodes = [...nodeSet].sort();
  /** 落位序列：分区升序 × 成员优先级降序（与初始化/扩容计划的执行序同构） */
  const landing = partitions.flatMap((p) =>
    [...p.partitionMembers].sort((a, b) => b.priority - a.priority).map((m) => ({ pid: p.partitionId, member: m.memberId })),
  );
  const paired = landing.length > 0 && landing.length === executions.length
    && landing.every((slot, i) => slot.member === executions[i].memberId);
  const pidByIndex = paired ? landing.map((slot) => slot.pid) : executions.map(() => -1);
  /** 既成事实的副本：当前元数据存在，或配对执行已完结（扩容半程时当前元数据尚未含新副本） */
  const settled = new Set<string>();
  current.forEach((p) => p.partitionMembers.forEach((m) => settled.add(`${p.partitionId}|${m.memberId}`)));
  executions.forEach((e, i) => {
    const pid = pidByIndex[i];
    if (e.state === 'SUCCEED' && pid >= 0) {
      settled.add(`${pid}|${e.memberId}`);
    }
  });
  /* 执行中 = 已应用且未到终态的计划；预览计划（applyPlan=false，永不执行）与完结/失败计划下的明细态一律视为非在途（防残留 EXECUTED 误报"调度执行中"） */
  const isLive = !!plan && plan.applyPlan && !TERMINAL_PLAN_STATES.has(plan.dispatchState);
  return { plan, partitions, executions, nodes, paired, pidByIndex, settled, isLive, clusterMeta };
}

function PartitionMetaTable({ rows }: { rows: PartitionInfoMetaVo[] }) {
  const { t } = useTranslation();
  return (
    <Table
      rowKey={(r) => `${r.partitionGroup}:${r.partitionId}`}
      size="small"
      dataSource={rows ?? []}
      /* 大分区数（单节点上千）分页渲染，避免整表千行 DOM */
      pagination={rows.length > 50 ? { pageSize: 50, size: 'small', showSizeChanger: false } : false}
      columns={[
        { title: t('app.dispatch.tableGroup'), dataIndex: 'partitionGroup' },
        { title: t('app.dispatch.tablePartition'), dataIndex: 'partitionId', render: (v: number) => `#${v}` },
        { title: t('app.dispatch.tablePrimary'), dataIndex: 'primaryMemberId' },
        {
          title: t('app.dispatch.tableMembers'),
          dataIndex: 'partitionMembers',
          render: (ms: PartitionInfoMetaVo['partitionMembers']) =>
            joinCapped(ms.map((m) => `${m.memberId}(${m.priority})`)),
        },
      ]}
    />
  );
}

/** 检视器 kv 行 */
function InspectRow({ label, value, hl }: { label: string; value: string; hl?: boolean }) {
  return (
    <div className="dg-kv">
      <b>{label}</b>
      <span className={hl ? 'dg-kv__hl' : undefined}>{value}</span>
    </div>
  );
}

/** 节点行高（34 卡 + 6 间距），虚拟渲染窗口步长 */
const ITEM_H = 40;
/** 节点卡单行 chips 容量：超出折叠为 +N（hover 列出全部分区号，全量看检视器） */
const MAX_CHIPS = 5;
/** 检视器文本 join 容量：超出折叠为「+N」（单节点可持有上千分区，全量 join 会渲染出 7KB 级单值） */
const MAX_JOIN = 30;
/** 计划卡分区动态 chips 容量：超出折叠为 +N（hover 列出，避免千级 chips 撑爆卡片） */
const MAX_DELTAS = 30;

/** 超长列表 join 截断：前 cap 项 join，超出追加「+N」 */
function joinCapped(items: string[], cap = MAX_JOIN): string {
  if (items.length <= cap) {
    return items.join(' · ') || '—';
  }
  return `${items.slice(0, cap).join(' · ')} +${items.length - cap}`;
}
/** 卡内行中心偏移（34/2） */
const ROW_CENTER = 17;
/** 列表内边距（上） */
const LIST_PAD_TOP = 5;

/** 舞台几何：核心圆心/半径（分支起点 = 右缘水平交点）与节点列原点（相对网络层） */
interface NetGeo {
  w: number;
  h: number;
  cx: number;
  cy: number;
  r: number;
  listX: number;
  listY: number;
  legend?: { x: number; y: number; w: number; h: number };
}

export default function DispatchGraphPage() {
  const { t } = useTranslation();
  /* 主数据通道事件驱动：SSE 通知触发刷新；此处轮询仅作丢事件兜底（30s）+ 挂载首拉 */
  const { data, error, refresh } = usePolling<DispatchVo>(() => api<DispatchVo>('/dispatch'), 30_000);
  const { pageRef, fillHeight } = useFillHeight();
  const [plane, setPlane] = useState<DispatchPlane>('business');
  const [metaOpen, setMetaOpen] = useState(false);
  const [inspect, setInspect] = useState<{ type: 'node'; member: string } | { type: 'partition'; pid: number } | undefined>();
  /** 最近一次数据到达时刻（stage 头时间 chip，体现实时性） */
  const [freshAt, setFreshAt] = useState<number | undefined>(undefined);
  /** 创建调度计划弹框 */
  const [planOpen, setPlanOpen] = useState(false);
  const [planKind, setPlanKind] = useState<'balance' | 'replication' | 'partitions'>('balance');
  const [replication, setReplication] = useState<number | null>(null);
  const [partitions, setPartitions] = useState<number | null>(null);
  const [opResult, setOpResult] = useState<DispatchOpVo | null>(null);
  const [opLoading, setOpLoading] = useState<string | null>(null);
  /** 跟随调度（列表自动滚到当前执行节点） */
  const [follow, setFollow] = useState(true);
  /** 执行明细焦点：null = 全量列表；成员 = 只看该节点名下执行 */
  const [execFocus, setExecFocus] = useState<string | null>(null);
  const { modal, message } = App.useApp();

  useEffect(() => {
    if (data) {
      setFreshAt(Date.now());
    }
  }, [data]);

  /* 切换调度面：旧面的聚焦/跟随态作废 */
  useEffect(() => {
    setExecFocus(null);
    setFollow(true);
  }, [plane]);

  /* 调度事件 SSE（主刷新通道）：通知只作「有变动」信号，不携带渲染数据——到达即触发 /dispatch 查询刷新。
   * 同窗事件合并 200ms（STEP 连发只查一次）；连接/重连（onopen）同样触发刷新对齐最新（服务端 replay(1)
   * 也会立即补发最近一条信号）；丢事件由 30s 兜底轮询自愈 */
  useEffect(() => {
    const source = new EventSource('/api/v1/webapp/dispatch/events');
    let pending: number | undefined;
    const scheduleRefresh = () => {
      window.clearTimeout(pending);
      pending = window.setTimeout(() => void refresh(), EVENT_MERGE_WINDOW_MS);
    };
    source.onopen = scheduleRefresh;
    source.addEventListener('dispatch', scheduleRefresh);
    return () => {
      source.close();
      window.clearTimeout(pending);
    };
  }, [refresh]);

  const model = useMemo(() => buildGraphModel(data, plane), [data, plane]);
  const total = model.executions.length;
  const doneCount = model.executions.filter((e) => e.state === 'SUCCEED').length;
  /** 执行指针：在途计划的第一条未完结执行（排队 WAIT 与派发 EXECUTED 均亮——计划派发即动画起，
   *  后续未轮到的 WAIT 步骤保持灰虚线）；完结/预览计划无指针。明细态实测只有 WAIT→SUCCEED 两跳，
   *  按「未完结」判指针而不是按状态枚举，避免派发窗口整个哑火 */
  const liveIndex = model.isLive ? model.executions.findIndex((e) => !TERMINAL_EXEC_STATES.has(e.state)) : -1;
  const liveCount = liveIndex >= 0 ? 1 : 0;

  /** 每条执行的展示态：纯实时——只有指针行脉冲 */
  const execViews = useMemo(() => model.executions.map((exec, index) => ({
    exec,
    index,
    pid: model.pidByIndex[index] ?? -1,
    live: index === liveIndex,
  })), [model, liveIndex]);

  /** 当前执行（第一条在途）：分支粒子与跟随目标 */
  const currentExec = execViews.find((v) => v.live)?.exec;
  const currentPid = currentExec ? (model.pidByIndex[execViews.findIndex((v) => v.live)] ?? -1) : -1;

  /** 节点行聚合：三态 = 调度中(有在途执行) / 已调度(副本落位 或 名下执行已完结——非配对计划的点亮通道) / 未调度 */
  const nodeRows = useMemo(() => model.nodes.map((member) => {
    const myExecs = execViews.filter((v) => v.exec.memberId === member);
    const oldByPid = new Map((model.plan?.oldMeta ?? []).map((p) => [p.partitionId, p]));
    const chips = model.partitions
      .filter((p) => p.partitionMembers.some((m) => m.memberId === member))
      .map((p) => {
        const hit = p.partitionMembers.find((m) => m.memberId === member)!;
        const oldHit = oldByPid.get(p.partitionId)?.partitionMembers.find((m) => m.memberId === member);
        const kind: 'grow' | 'move' | 'config' = !oldHit ? 'grow' : oldHit.priority !== hit.priority ? 'move' : 'config';
        return {
          pid: p.partitionId,
          primary: p.primaryMemberId === member,
          settled: model.settled.has(`${p.partitionId}|${member}`),
          kind,
        };
      });
    return {
      member,
      chips,
      settledCount: chips.filter((c) => c.settled).length,
      live: myExecs.some((v) => v.live),
      execDone: myExecs.filter((v) => v.exec.state === 'SUCCEED').length,
      execTotal: myExecs.length,
    } satisfies NodeRow;
  }), [model, execViews]);

  const nodeCount = nodeRows.length;
  /** 汇总：已调度 / 调度中 / 待（节点维度） */
  const liveNodes = nodeRows.filter((r) => r.live).length;
  const doneNodes = nodeRows.filter((r) => !r.live && (r.settledCount > 0 || r.execDone > 0)).length;
  /** 分区就绪：全部成员既成事实 */
  const partsReady = useMemo(
    () => model.partitions.filter((p) => p.partitionMembers.every((m) => model.settled.has(`${p.partitionId}|${m.memberId}`))).length,
    [model],
  );

  /** 分区动态：目标拓扑 vs 计划旧拓扑逐分区 diff（新增/成员变化/删除/仅配置），
   *  色族与执行明细 ExecTypeBadge 同源（grow 蓝 / move 紫 / shrink 橙 / config 灰），在途分区闪点 */
  const partitionDeltas = useMemo(() => {
    const plan = model.plan;
    if (!plan) {
      return [];
    }
    const oldMeta = plan.oldMeta ?? [];
    const oldMap = new Map(oldMeta.map((p) => [p.partitionId, p]));
    const targetIds = new Set(model.partitions.map((p) => p.partitionId));
    const items: { pid: number; kind: 'grow' | 'shrink' | 'move' | 'config'; live: boolean }[] = [];
    model.partitions.forEach((p) => {
      const old = oldMap.get(p.partitionId);
      let kind: 'grow' | 'move' | 'config' = 'config';
      if (!old) {
        kind = 'grow';
      } else {
        const oldSet = new Set(old.partitionMembers.map((m) => m.memberId));
        const newSet = p.partitionMembers.map((m) => m.memberId);
        const changed = oldSet.size !== newSet.length || newSet.some((m) => !oldSet.has(m));
        if (changed) {
          kind = 'move';
        }
      }
      items.push({ pid: p.partitionId, kind, live: execViews.some((v) => v.live && v.pid === p.partitionId) });
    });
    /* 已移除分区（×）只在计划未完结时展示：执行中/预览时是"正在删"的过程态；
     *  完结后元数据即最终形态，删除的分区不再出现在列表里 */
    const planFinished = TERMINAL_PLAN_STATES.has(plan.dispatchState);
    if (!planFinished) {
      oldMeta.forEach((o) => {
        if (!targetIds.has(o.partitionId)) {
          items.push({ pid: o.partitionId, kind: 'shrink', live: false });
        }
      });
    }
    return items.sort((a, b) => a.pid - b.pid);
  }, [model, execViews]);

  /* ── 虚拟滚动 + 舞台几何 ── */
  const netRef = useRef<HTMLDivElement>(null);
  const coreSvgRef = useRef<SVGSVGElement>(null);
  const listRef = useRef<HTMLDivElement>(null);
  const mmRef = useRef<HTMLCanvasElement>(null);
  const legendRef = useRef<HTMLDivElement>(null);
  const [geo, setGeo] = useState<NetGeo | null>(null);
  const [viewH, setViewH] = useState(0);
  const [scrollTop, setScrollTop] = useState(0);
  const rafRef = useRef(0);

  const measure = useCallback(() => {
    const net = netRef.current;
    const list = listRef.current;
    const core = coreSvgRef.current;
    if (!net || !list || !core) {
      return;
    }
    const nb = net.getBoundingClientRect();
    const lb = list.getBoundingClientRect();
    const cb = core.getBoundingClientRect();
    const legendEl = legendRef.current;
    const lrb = legendEl ? legendEl.getBoundingClientRect() : null;
    setGeo({
      w: nb.width,
      h: nb.height,
      cx: cb.left - nb.left + cb.width / 2,
      cy: cb.top - nb.top + cb.height / 2,
      r: (cb.width / 2) * (74 / 105),
      listX: lb.left - nb.left,
      listY: lb.top - nb.top,
      legend: lrb ? { x: lrb.left - nb.left - 6, y: lrb.top - nb.top - 6, w: lrb.width + 12, h: lrb.height + 12 } : undefined,
    });
    setViewH(list.clientHeight);
  }, []);
  /* 舞台几何测量：除窗口 resize 外必须挂 ResizeObserver——fillHeight 是异步 setState，
   *  首次测量可能落在 fill 生效前的自然文档流（列表在 SVG 下方、geo.listY 虚高几百 px），
   *  之后 fill 重排若无重测，连线将永久锚在旧世界线（与节点卡脱节的根因）；RO 顺带覆盖
   *  IAB 面板尺寸变化、侧栏滚动条出现等一切重排。rAF 合并防过渡帧与高频抖动 */
  useLayoutEffect(() => {
    const net = netRef.current;
    measure();
    window.addEventListener('resize', measure);
    let roRaf = 0;
    const ro = new ResizeObserver(() => {
      if (roRaf) {
        return;
      }
      roRaf = requestAnimationFrame(() => {
        roRaf = 0;
        measure();
      });
    });
    if (net) {
      ro.observe(net);
      if (coreSvgRef.current) {
        ro.observe(coreSvgRef.current);
      }
      if (listRef.current) {
        ro.observe(listRef.current);
      }
    }
    return () => {
      window.removeEventListener('resize', measure);
      if (roRaf) {
        cancelAnimationFrame(roRaf);
      }
      ro.disconnect();
    };
  }, [measure, nodeCount > 0]);

  const onListScroll = useCallback((e: React.UIEvent<HTMLDivElement>) => {
    const st = e.currentTarget.scrollTop;
    if (rafRef.current) {
      return;
    }
    rafRef.current = requestAnimationFrame(() => {
      rafRef.current = 0;
      setScrollTop(st);
    });
  }, []);

  const start = Math.max(0, Math.floor(scrollTop / ITEM_H) - 3);
  const end = Math.min(nodeCount, Math.ceil((scrollTop + (viewH || 420)) / ITEM_H) + 3);
  /** 中线布局：节点列内容围绕核心圆心（geo.cy，调度核心的水平线）上下展开——两者中心差
   *  曾实测 83px（核心面板 flex 流内含标题/统计，不等于列表几何中心），错位即连线别扭根源；
   *  geo 未量得时退回列表视口居中。内容超出后偏移归零进入可滚状态，锚点不随节点数漂移 */
  const listOffset = Math.max(
    0,
    Math.round((geo ? geo.cy - geo.listY : (viewH || 0) / 2) - LIST_PAD_TOP - (nodeCount * ITEM_H) / 2),
  );

  /** 可视行分支：起点 = 核心圆右缘水平交点，终点 = 行卡左缘（思维导图形态） */
  const links = useMemo(() => {
    if (!geo) {
      return [];
    }
    const x1 = geo.cx + geo.r;
    const y1 = geo.cy;
    const x2 = geo.listX + 5;
    const items: { d: string; member: string; kind: 'live' | 'done' | 'gray' }[] = [];
    for (let ni = start; ni < end; ni++) {
      const row = nodeRows[ni];
      if (!row) {
        continue;
      }
      const yc = geo.listY + LIST_PAD_TOP + listOffset + ni * ITEM_H + ROW_CENTER - scrollTop;
      const mx = (x1 + x2) / 2;
      items.push({
        d: `M ${x1} ${y1} C ${mx} ${y1}, ${mx} ${yc}, ${x2} ${yc}`,
        member: row.member,
        kind: row.live ? 'live' : row.settledCount > 0 || row.execDone > 0 ? 'done' : 'gray',
      });
    }
    return items;
  }, [geo, nodeRows, start, end, scrollTop, listOffset]);

  /** 跟随：轮询刷新后若开启跟随则滚到当前执行行 */
  useEffect(() => {
    if (!follow || !currentExec) {
      return;
    }
    const ni = model.nodes.indexOf(currentExec.memberId);
    const list = listRef.current;
    if (ni < 0 || !list) {
      return;
    }
    list.scrollTo({ top: Math.max(0, listOffset + ni * ITEM_H - list.clientHeight / 2 + ROW_CENTER) });
  }, [follow, currentExec, model.nodes, listOffset]);

  /** minimap：调度进度全景 + 视口指示（中线布局下全景含居中偏移，节点条带按内容占比绘制） */
  useEffect(() => {
    const canvas = mmRef.current;
    if (!canvas) {
      return;
    }
    const w = (canvas.width = canvas.parentElement ? canvas.parentElement.clientWidth * 2 : 12);
    const h = (canvas.height = canvas.parentElement ? canvas.parentElement.clientHeight * 2 : 12);
    const ctx = canvas.getContext('2d');
    if (!ctx) {
      return;
    }
    ctx.clearRect(0, 0, w, h);
    const contentH = Math.max(listOffset + nodeCount * ITEM_H, 1);
    nodeRows.forEach((row, ni) => {
      const y = Math.floor(((listOffset + ni * ITEM_H) / contentH) * h);
      ctx.fillStyle = row.live ? '#9ecbff' : row.settledCount > 0 || row.execDone > 0 ? getComputedStyle(canvas).getPropertyValue('--primary') || '#3b8bff' : 'rgba(125,135,150,.35)';
      ctx.fillRect(0, y, w, Math.max(2, Math.floor((ITEM_H / contentH) * h) - 1));
    });
    const viewRatio = (viewH || 1) / contentH;
    const topRatio = scrollTop / contentH;
    ctx.strokeStyle = 'rgba(230,234,240,.75)';
    ctx.lineWidth = 2;
    ctx.strokeRect(0.5, topRatio * h, w - 1, Math.max(5, viewRatio * h));
  }, [nodeRows, nodeCount, scrollTop, viewH, listOffset]);

  /** minimap 点击跳转（按内容比例定位并居中） */
  const onMinimapClick = useCallback((e: React.MouseEvent<HTMLDivElement>) => {
    const list = listRef.current;
    if (!list || !nodeCount) {
      return;
    }
    const rect = e.currentTarget.getBoundingClientRect();
    const ratio = (e.clientY - rect.top) / rect.height;
    list.scrollTo({ top: Math.max(0, ratio * (listOffset + nodeCount * ITEM_H) - list.clientHeight / 2) });
  }, [nodeCount, listOffset]);

  /** 点击节点行：检视器 + 执行明细聚焦 + 暂停跟随 */
  const clickNodeRow = (member: string) => {
    setInspect({ type: 'node', member });
    setExecFocus(member);
    setFollow(false);
  };
  /** 「最近」：切回当前执行位置，恢复跟随与全量明细 */
  const goRecent = () => {
    setExecFocus(null);
    setFollow(true);
  };

  const business = data?.business;
  const admin = data?.admin;
  const clusterMeta = model.clusterMeta;
  const coreHost = admin?.clusterMeta?.meta?.primaryMemberId;

  /* 检视器内容 */
  const inspectBody = useMemo(() => {
    if (!inspect) {
      return <p className="dg-inspect__empty">{t('app.dispatchGraph.inspectHint')}</p>;
    }
    if (inspect.type === 'node') {
      const member = inspect.member;
      const hosted = model.partitions.filter((p) => p.partitionMembers.some((m) => m.memberId === member));
      const execs = execViews.filter((v) => v.exec.memberId === member);
      return (
        <>
          <InspectRow label={t('app.dispatchGraph.inspectNodeLabel')} value={shortNodeName(member)} hl />
          <InspectRow label={t('app.dispatchGraph.inspectMemberLabel')} value={member} />
          <InspectRow
            label={t('app.dispatchGraph.inspectPartitionsLabel')}
            value={joinCapped(hosted.map((p) => `P${p.partitionId}${p.primaryMemberId === member ? t('app.dispatchGraph.inspectPrimaryTag') : ''}`))}
          />
          <InspectRow
            label={t('app.dispatchGraph.inspectPriorityLabel')}
            value={joinCapped(hosted.map((p) => `P${p.partitionId}:${p.partitionMembers.find((m) => m.memberId === member)?.priority ?? '-'}`))}
          />
          <InspectRow
            label={t('app.dispatchGraph.inspectExecsLabel')}
            value={`${execs.filter((v) => v.exec.state === 'SUCCEED').length}/${execs.length} · ` + joinCapped(execs.map((v) => `#${v.exec.executionOrder}${v.pid >= 0 ? ` P${v.pid}` : ''}`))}
          />
        </>
      );
    }
    const pid = inspect.pid;
    const p = model.partitions.find((x) => x.partitionId === pid);
    if (!p) {
      return <p className="dg-inspect__empty">{t('app.dispatchGraph.inspectNone')}</p>;
    }
    const execs = execViews.filter((v) => v.pid === pid);
    return (
      <>
        <InspectRow label={t('app.dispatchGraph.inspectPartitionLabel')} value={`${p.partitionGroup} / ${p.partitionId}`} hl />
        <InspectRow label={t('app.dispatch.tablePrimary')} value={shortNodeName(p.primaryMemberId)} />
        {p.partitionMembers.map((m) => (
          <InspectRow
            key={m.memberId}
            label={`P${p.partitionId}`}
            value={`${shortNodeName(m.memberId)} · ${t('app.dispatchGraph.inspectPriorityLabel')} ${m.priority}${m.memberId === p.primaryMemberId ? t('app.dispatchGraph.inspectPrimaryTag') : ''}`}
          />
        ))}
        <InspectRow
          label={t('app.dispatchGraph.inspectExecsLabel')}
          value={joinCapped(execs.map((v) => `#${v.exec.executionOrder} → ${shortNodeName(v.exec.memberId)}`))}
        />
      </>
    );
  }, [inspect, model, execViews, t]);

  if (error && !data) {
    return <ErrorAlert message={error} />;
  }

  /* 首帧骨架：数据未到时同构占位（topbar/舞台/右轨卡片位置固定，内容到达即替换）。
   *  骨架分支必须同样挂 pageRef：useFillHeight 的 effect 只在 mount 跑一次，若此刻 ref 为空
   *  （数据版页面尚未渲染）初始测量早退，fillHeight 永远缺失——页面退回内容自然高度，
   *  检视器渲染变高会一路把 grid 行、舞台撑大（点击节点图形下移的根因） */
  if (!data) {
    return (
      <div className="page dg-page" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
        <div className="dg-skel dg-skel--bar" />
        <div className="dg-main">
          <div className="dg-skel dg-skel--stage" />
          <div className="dg-rail">
            <div className="dg-skel dg-skel--card" />
            <div className="dg-skel dg-skel--card dg-skel--tall" />
            <div className="dg-skel dg-skel--card" />
            <div className="dg-skel dg-skel--card" />
          </div>
        </div>
      </div>
    );
  }

  const runOp = async (key: string, action: () => Promise<DispatchOpVo>, applying: boolean) => {
    setOpLoading(key);
    try {
      const result = await action();
      setOpResult(result);
      if (result.success) {
        message.success(applying ? t('app.dispatch.appliedToast', { id: result.dispatchPlan?.dispatchPlanId ?? '-' }) : t('app.dispatch.previewToast'));
        await refresh();
      } else {
        message.error(t('app.dispatch.opFailed', { message: result.message }));
      }
      return result.success;
    } catch (e) {
      message.error(e instanceof Error ? e.message : t('app.dispatch.opFailedGeneric'));
      return false;
    } finally {
      setOpLoading(null);
    }
  };

  /** 弹框动作：按调度类型选 API；预览=false / 执行=true */
  const planAction = (apply: boolean) => {
    if (planKind === 'balance') {
      return dispatchBalance(apply);
    }
    if (planKind === 'replication') {
      return dispatchChangeReplication(replication ?? 0, apply);
    }
    return dispatchChangePartitions(partitions ?? 0, apply);
  };
  const paramReady = planKind === 'balance' || (planKind === 'replication' ? !!replication : !!partitions);

  const withConfirm = (key: string, title: string, action: () => Promise<DispatchOpVo>) => {
    modal.confirm({
      title,
      content: t('app.dispatch.confirmContent'),
      okText: t('app.dispatch.confirmOk'),
      okButtonProps: { danger: true },
      cancelText: t('app.common.cancel'),
      onOk: async () => {
        const ok = await runOp(key, action, true);
        if (ok) {
          setPlanOpen(false);
        }
      },
    });
  };

  /** 明细列表：聚焦节点时过滤，否则全量 */
  const shownExecViews = execFocus ? execViews.filter((v) => v.exec.memberId === execFocus) : execViews;
  const ringC = 578;
  const ringPct = total > 0 ? doneCount / total : 0;

  return (
    <div className="page dg-page page--fill" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
      <header className="dg-topbar">
        <div className="dg-topbar__brand">
          <span className="dg-topbar__eyebrow">REALTIME DISPATCH NETWORK</span>
          <div className="dg-topbar__title">
            <h1>{t('app.dispatchGraph.heroTitle')}</h1>
            <small>{t('app.dispatchGraph.topbarSummary', { nodes: nodeCount, partitions: model.partitions.length, rf: clusterMeta?.currentReplicationFactor ?? '-', steps: total })}</small>
          </div>
        </div>
        <Segmented
          value={plane}
          onChange={(v) => setPlane(v as DispatchPlane)}
          options={[
            { value: 'business', label: t('app.dispatchGraph.planeBusiness') },
            { value: 'admin', label: t('app.dispatchGraph.planeAdmin') },
          ]}
        />
        {model.plan && (
          <span className="dg-pill">
            <span className="dg-pill--type">{t(`app.dispatch.planTypes.${model.plan.dispatchPlanType}`, model.plan.dispatchPlanType)}</span>
            <b>#{model.plan.dispatchPlanId}</b>
          </span>
        )}
        <div className="dg-topbar__meta">
          {clusterMeta && <span className="dg-meta-chip"><i />v{clusterMeta.version}</span>}
          {clusterMeta && <span className="dg-meta-chip"><i />{t('app.dispatch.currentTag', { partitions: clusterMeta.currentPartitionCount, replication: clusterMeta.currentReplicationFactor })}</span>}
          <span className={`dg-meta-chip ${(clusterMeta?.lastMeta.length ?? 0) === 0 ? 'dg-meta-chip--empty' : ''}`}>
            <i />{t('app.dispatch.lastMetaTag', { count: clusterMeta?.lastMeta.length ?? 0 })}
          </span>
          {freshAt !== undefined && <span className="dg-meta-chip"><i />{t('app.dispatchGraph.freshAt', { time: time(freshAt) })}</span>}
        </div>
        <span className="dg-topbar__actions">
          <Tooltip title={plane === 'admin' ? t('app.dispatchGraph.adminNotReady') : undefined}>
            <Button
              type="primary"
              icon={<PlusOutlined />}
              disabled={plane === 'admin'}
              loading={plane === 'business' && model.isLive}
              onClick={() => { setOpResult(null); setPlanOpen(true); }}
            >
              {t('app.dispatchGraph.createPlanBtn')}
            </Button>
          </Tooltip>
        </span>
      </header>

      {error && <Alert type="warning" showIcon title={t('app.common.partialError', { error })} style={{ marginBottom: 14 }} />}

      {nodeCount === 0 ? (
        <section className="panel dispatch-panel">
          <SectionHeader title={t('app.dispatchGraph.stageTitle')} description={t('app.dispatchGraph.stageSubNow')} icon={<NodeIndexOutlined />} />
          <Empty description={t('app.dispatch.emptyMeta')} style={{ padding: '48px 0' }} />
        </section>
      ) : (
        <div className="dg-main">
          <section className="dg-stage">
            <div className="dg-stage__head">
              <span className="dg-stage__title">{t('app.dispatchGraph.stageTitle')}</span>
              <span className="dg-stage__sub">
                {model.isLive
                  ? t('app.dispatchGraph.stageSubActive', { done: doneCount, total })
                  : t('app.dispatchGraph.stageSubNow')}
              </span>
            </div>

            <div className="dg-net" ref={netRef}>
              <div className="dg-legend dg-legend--stage" ref={legendRef}>
                <span className="dg-legend__item"><i className="dg-legend__pulse" />{t('app.dispatchGraph.legendLive')}</span>
                <span className="dg-legend__item"><i className="dg-legend__done" />{t('app.dispatchGraph.legendDone')}</span>
                <span className="dg-legend__item"><i className="dg-legend__gray" />{t('app.dispatchGraph.legendGray')}</span>
                <span className="dg-legend__item"><i className="dg-legend__grow" />{t('app.dispatchGraph.chipKind.grow')}</span>
                <span className="dg-legend__item"><i className="dg-legend__move" />{t('app.dispatchGraph.chipKind.move')}</span>
                <span className="dg-legend__item"><i className="dg-legend__config" />{t('app.dispatchGraph.chipKind.config')}</span>
                <span className="dg-legend__item"><i className="dg-legend__pending" />{t('app.dispatchGraph.legendPending')}</span>
              </div>
              <div className="dg-live-row">
                <span className={`dg-live-badge${liveCount === 0 ? ' dg-live-badge--idle' : ''}`}>
                  {liveCount > 0 ? t('app.dispatchGraph.liveBadgeActive') : t('app.dispatchGraph.liveBadge')}
                </span>
                <button type="button" className={`dg-follow-toggle${follow ? '' : ' dg-follow-toggle--off'}`} onClick={() => setFollow((f) => !f)}>
                  {follow ? t('app.dispatchGraph.followOn') : t('app.dispatchGraph.followOff')}
                </button>
                <button type="button" className="dg-recent-btn" onClick={goRecent}>{t('app.dispatchGraph.recentBtn')}</button>
              </div>

              <svg className="dg-links" viewBox={geo ? `0 0 ${geo.w} ${geo.h}` : undefined} preserveAspectRatio="none">
                {geo?.legend && (
                  <defs>
                    <clipPath id="dg-link-clip" clipRule="evenodd">
                      <path d={`M 0 0 H ${geo.w} V ${geo.h} H 0 Z M ${geo.legend.x} ${geo.legend.y} H ${geo.legend.x + geo.legend.w} V ${geo.legend.y + geo.legend.h} H ${geo.legend.x} Z`} />
                    </clipPath>
                  </defs>
                )}
                <g clipPath={geo?.legend ? 'url(#dg-link-clip)' : undefined}>
                {links.map((l) => (
                  <path key={l.member} className={`dg-branch dg-branch--${l.kind}`} d={l.d} />
                ))}
                {currentExec && links.find((l) => l.member === currentExec.memberId) && (
                  <g>
                    <circle className="dg-particle__glow" r={6.5} />
                    <circle className="dg-particle__core" r={4} />
                    {currentPid >= 0 && <text className="dg-particle__text" textAnchor="middle" y={-8}>{`P${currentPid}`}</text>}
                    <animateMotion dur="2.6s" repeatCount="indefinite" calcMode="linear" path={links.find((l) => l.member === currentExec.memberId)!.d} />
                  </g>
                )}
                </g>
              </svg>

              <div className="dg-core-panel">
                <svg className="dg-core-svg" viewBox="0 0 210 210" ref={coreSvgRef}>
                  <g className="dg-core-progress" transform="rotate(-90 105 105)">
                    <circle className="dg-core-ring-track" cx="105" cy="105" r="92" />
                    <circle className="dg-core-ring-bar" cx="105" cy="105" r="92" strokeDasharray={ringC} strokeDashoffset={ringC * (1 - ringPct)} />
                  </g>
                  <circle className="dg-core-glow" cx="105" cy="105" r="64" />
                  <circle className="dg-core-ring" cx="105" cy="105" r="74" />
                  <circle className="dg-core-body" cx="105" cy="105" r={46} />
                  <text className="dg-core-title" x="105" y="98" textAnchor="middle">{t('app.dispatchGraph.coreTitle')}</text>
                  <text className="dg-core-sub" x="105" y="111" textAnchor="middle">ADMIN PARTITION</text>
                  <text className="dg-core-state" x="105" y="127" textAnchor="middle">{model.plan?.dispatchState ?? '—'}</text>
                </svg>
                <div className="dg-core-stats">
                  <span className="dg-core-stat">{t('app.dispatchGraph.statSteps')} <b>{doneCount}/{total}</b></span>
                  <span className="dg-core-stat">{t('app.dispatchGraph.statParts')} <b>{partsReady}/{model.partitions.length}</b></span>
                  <span className="dg-core-stat">{t('app.dispatchGraph.sumLine', { done: doneNodes, live: liveNodes, wait: nodeCount - doneNodes - liveNodes })}</span>
                </div>
                <div className="dg-core-host">
                  <span className="dg-core-host__label">{t('app.dispatchGraph.coreHostLabel')}</span>
                  <span className="dg-core-host__value">{coreHost ? shortNodeName(coreHost) : '—'}</span>
                </div>
              </div>

              <div className="dg-node-col">
                <div className="dg-node-list" ref={listRef} onScroll={onListScroll}>
                  <div className="dg-spacer" style={{ height: listOffset + nodeCount * ITEM_H }}>
                    {nodeRows.slice(start, end).map((row) => {
                      const ni = model.nodes.indexOf(row.member);
                      const isLive = row.live;
                      const kind = isLive ? 'live' : row.settledCount > 0 || row.execDone > 0 ? 'done' : 'gray';
                      const badge = isLive
                        ? `● ${row.execDone}/${row.execTotal}`
                        : row.execDone > 0
                          ? `✓ ${row.execDone}/${row.execTotal}`
                          : row.chips.length > 0 ? t('app.dispatchGraph.badgeWait', { count: row.chips.length }) : t('app.dispatchGraph.badgeNone');
                      const shownChips = row.chips.slice(0, MAX_CHIPS);
                      const moreChips = row.chips.length - shownChips.length;
                      return (
                        <div
                          key={row.member}
                          className={`dg-nrow dg-nrow--${kind}${inspect?.type === 'node' && inspect.member === row.member ? ' dg-nrow--sel' : ''}`}
                          style={{ top: listOffset + ni * ITEM_H }}
                          title={row.member}
                          onClick={() => clickNodeRow(row.member)}
                        >
                          <span className="dg-nrow__rail" />
                          <span className="dg-nrow__name">{shortNodeName(row.member)}</span>
                          <span className="dg-nrow__chips">
                            {shownChips.map((c) => (
                              <span
                                key={c.pid}
                                className={`dg-chip dg-chip--${c.kind}${c.primary ? ' dg-chip--primary' : ''}${c.settled ? '' : ' dg-chip--wait'}`}
                                title={`P${c.pid} · ${t(`app.dispatchGraph.chipKind.${c.kind}`)}${c.primary ? t('app.dispatchGraph.inspectPrimaryTag') : ''}${c.settled ? '' : ' · ' + t('app.dispatchGraph.pendingTag')}`}
                              >{`P${c.pid}`}</span>
                            ))}
                            {moreChips > 0 && (
                              <Popover
                                trigger="click"
                                placement="left"
                                overlayStyle={{ maxWidth: 440 }}
                                title={`${shortNodeName(row.member)} · ${row.chips.length}`}
                                content={
                                  <div className="dg-chip-pop">
                                    {row.chips.map((c) => (
                                      <span
                                        key={c.pid}
                                        className={`dg-chip dg-chip--${c.kind}${c.primary ? ' dg-chip--primary' : ''}${c.settled ? '' : ' dg-chip--wait'}`}
                                        title={`P${c.pid} · ${t(`app.dispatchGraph.chipKind.${c.kind}`)}${c.primary ? t('app.dispatchGraph.inspectPrimaryTag') : ''}${c.settled ? '' : ' · ' + t('app.dispatchGraph.pendingTag')}`}
                                      >{`P${c.pid}`}</span>
                                    ))}
                                  </div>
                                }
                              >
                                <span
                                  className="dg-chip dg-chip--more"
                                  onClick={(e) => e.stopPropagation()}
                                >{`+${moreChips}`}</span>
                              </Popover>
                            )}
                          </span>
                          <span className="dg-nrow__badge">{badge}</span>
                        </div>
                      );
                    })}
                  </div>
                </div>
                <div className="dg-minimap-wrap" onClick={onMinimapClick}><canvas ref={mmRef} /></div>
              </div>
            </div>
          </section>

          <aside className="dg-rail">
            {/* 计划卡 */}
            <div className="dg-card">
              <div className="dg-card__head">
                <strong>{t('app.dispatch.businessPlanTitle')}</strong>
                {model.plan ? <StateTag state={model.plan.dispatchState} /> : undefined}
              </div>
              <div className="dg-card__body">
                {model.plan ? (
                  <>
                    <div className="dg-pills">
                      <span className="dg-pill dg-pill--type">{t(`app.dispatch.planTypes.${model.plan.dispatchPlanType}`, model.plan.dispatchPlanType)}</span>
                      <span className="dg-pill"><b>#{model.plan.dispatchPlanId}</b></span>
                      {model.plan.initialize && <span className="dg-pill">{t('app.dispatch.initTag')}</span>}
                      <span className="dg-pill">
                        {t('app.dispatch.pcChange', { value: model.plan.oldPartitionsCount === model.plan.expectPartitionsCount ? `${model.plan.expectPartitionsCount}` : `${model.plan.oldPartitionsCount} → ${model.plan.expectPartitionsCount}` })}
                      </span>
                      <span className="dg-pill">
                        {t('app.dispatch.rfChange', { value: model.plan.oldReplicationFactor === model.plan.expectReplicationFactor ? `${model.plan.expectReplicationFactor}` : `${model.plan.oldReplicationFactor} → ${model.plan.expectReplicationFactor}` })}
                      </span>
                    </div>
                    {model.plan.transferSourceId.length > 0 && (
                      <div className="dg-pills">
                        <span className="dg-pill dg-pill--source">
                          {t('app.dispatch.transferSource')}{model.plan.transferSourceId.join(' / ')}
                        </span>
                      </div>
                    )}
                    {partitionDeltas.length > 0 && (
                      <div className="dg-pdelta" title={t('app.dispatchGraph.pdeltaHint')}>
                        {partitionDeltas.slice(0, MAX_DELTAS).map((d) => (
                          <span key={d.pid} className={`dg-pdelta__chip dg-pdelta__chip--${d.kind}`}>
                            {d.live && <i className="dg-pdelta__dot" />}
                            {`P${d.pid}${PD_SYMBOL[d.kind]}`}
                          </span>
                        ))}
                        {partitionDeltas.length > MAX_DELTAS && (
                          <span
                            className="dg-pdelta__chip dg-pdelta__chip--more"
                            title={partitionDeltas.slice(MAX_DELTAS).map((d) => `P${d.pid}${PD_SYMBOL[d.kind]}`).join(' · ')}
                          >{`+${partitionDeltas.length - MAX_DELTAS}`}</span>
                        )}
                      </div>
                    )}
                    {!model.paired && total > 0 && (
                      <p className="dg-note-inline">{t('app.dispatchGraph.unpairedNote')}</p>
                    )}
                  </>
                ) : (
                  <p className="dg-last__empty">{t('app.dispatch.emptyPlan')}</p>
                )}
              </div>
            </div>

            {/* 执行明细：全量 / 聚焦节点（点击左侧节点行联动） */}
            <div className="dg-card">
              <div className="dg-card__head">
                <strong>{t('app.dispatch.executions')}</strong>
                {execFocus ? (
                  <span className="dg-focus-chip" title={execFocus}>
                    {t('app.dispatchGraph.focusTag', { name: shortNodeName(execFocus), count: shownExecViews.length })}
                    <a onClick={() => setExecFocus(null)}>{t('app.dispatchGraph.clearFocus')}</a>
                  </span>
                ) : (
                  <span>{t('app.dispatch.steps', { count: total })}</span>
                )}
              </div>
              <div className="dg-card__body">
                {shownExecViews.length > 0 ? (
                  <div className="dg-steps">
                    {shownExecViews.map((v) => (
                      <div key={v.exec.dispatchPlanExecutionId} className={`dg-step${v.exec.state === 'SUCCEED' ? ' dg-step--done' : ''}${v.live ? ' dg-step--now' : ''}`}>
                        <span className="dg-step__dot" />
                        <span className="dg-step__order">#{v.exec.executionOrder}</span>
                        <ExecTypeBadge execution={v.exec} />
                        <span className="dg-step__member">{shortNodeName(v.exec.memberId)}</span>
                        {v.pid >= 0 && <span className="dg-step__part">P{v.pid}</span>}
                        <span className="dg-step__state"><StateTag state={v.exec.state} /></span>
                      </div>
                    ))}
                  </div>
                ) : (
                  <p className="dg-last__empty">{t('app.dispatchGraph.focusEmpty')}</p>
                )}
              </div>
            </div>

            {/* 检视器 */}
            <div className="dg-card">
              <div className="dg-card__head">
                <strong>{t('app.dispatchGraph.inspectTitle')}</strong>
                {inspect?.type === 'node' && <span className="dg-card__tag">{shortNodeName(inspect.member)}</span>}
                {inspect?.type === 'partition' && <span className="dg-card__tag">P{inspect.pid}</span>}
              </div>
              <div className="dg-card__body dg-inspect">
                {inspectBody}
              </div>
            </div>

            {/* 上一次调度 */}
            <div className="dg-card">
              <div className="dg-card__head">
                <strong>{t('app.dispatch.lastPlanTitle')}</strong>
                <span>{t('app.dispatch.partitionCountUnit', { count: clusterMeta?.lastMeta.length ?? 0 })}</span>
              </div>
              <div className="dg-card__body">
                {(clusterMeta?.lastMeta.length ?? 0) > 0 ? (
                  <>
                    <div className="dg-last__chips">
                      {clusterMeta!.lastMeta.slice(0, MAX_DELTAS).map((row) => (
                        <span
                          key={`${row.partitionGroup}:${row.partitionId}`}
                          className="dg-last__chip"
                          title={row.partitionMembers.map((m) => `${m.memberId}(${m.priority})`).join(' / ')}
                        >
                          <b>#{row.partitionId}</b>
                          <span>{row.partitionMembers.map((m) => shortNodeName(m.memberId)).join('·')}</span>
                        </span>
                      ))}
                      {clusterMeta!.lastMeta.length > MAX_DELTAS && (
                        <span
                          className="dg-last__chip dg-last__chip--more"
                          title={clusterMeta!.lastMeta.slice(MAX_DELTAS).map((r) => `#${r.partitionId}`).join(' · ')}
                        >{`+${clusterMeta!.lastMeta.length - MAX_DELTAS}`}</span>
                      )}
                    </div>
                    <Button size="small" onClick={() => setMetaOpen(true)}>{t('app.dispatch.compareTopology')}</Button>
                  </>
                ) : (
                  <p className="dg-last__empty">{t('app.dispatch.emptyLastMeta')}</p>
                )}
              </div>
            </div>
          </aside>
        </div>
      )}

      {/* 创建调度计划：类型选择 + 参数 + 预览/执行 */}
      <Modal
        title={t('app.dispatchGraph.modalTitle')}
        open={planOpen}
        onCancel={() => setPlanOpen(false)}
        footer={null}
        width={520}
        destroyOnHidden
      >
        <div className="dg-plan-form">
          <p className="dg-plan-form__desc">{t('app.dispatchGraph.modalDesc')}</p>
          <div className="dg-plan-form__field">
            <span>{t('app.dispatchGraph.kindLabel')}</span>
            <Segmented
              block
              value={planKind}
              onChange={(v) => setPlanKind(v as typeof planKind)}
              options={[
                { value: 'balance', label: t('app.dispatchGraph.kindBalance') },
                { value: 'replication', label: t('app.dispatchGraph.kindReplication') },
                { value: 'partitions', label: t('app.dispatchGraph.kindPartitions') },
              ]}
            />
          </div>
          {planKind === 'replication' && (
            <div className="dg-plan-form__field">
              <span>{t('app.dispatchGraph.paramReplication')}</span>
              <InputNumber min={1} max={7} value={replication} onChange={setReplication} placeholder={t('app.dispatch.placeholderReplication')} style={{ width: 160 }} />
            </div>
          )}
          {planKind === 'partitions' && (
            <div className="dg-plan-form__field">
              <span>{t('app.dispatchGraph.paramPartitions')}</span>
              <InputNumber min={1} max={64} value={partitions} onChange={setPartitions} placeholder={t('app.dispatch.placeholderPartitions')} style={{ width: 160 }} />
            </div>
          )}
          {opResult && (
            <div className={`dispatch-op-result ${opResult.success ? '' : 'dispatch-op-result--error'}`}>
              <div className="dispatch-op-result__head">
                <strong>{opResult.operation}</strong>
                <StateTag state={opResult.success ? 'SUCCEED' : 'FAILED'} />
                {opResult.dispatchPlan && <Tag color="blue">{t('app.dispatch.planTag', { id: opResult.dispatchPlan.dispatchPlanId })}</Tag>}
                {opResult.dispatchPlan && <Tag>{opResult.dispatchPlan.dispatchPlanType}</Tag>}
                {opResult.dispatchPlan && <Tag>{opResult.dispatchPlan.dispatchState}</Tag>}
                <span>{opResult.message}</span>
              </div>
              {opResult.dispatchPlan && (
                <span className="dispatch-op-result__meta">
                  {t('app.dispatch.resultMeta', {
                    oldPc: opResult.dispatchPlan.oldPartitionsCount,
                    expectPc: opResult.dispatchPlan.expectPartitionsCount,
                    oldRf: opResult.dispatchPlan.oldReplicationFactor,
                    expectRf: opResult.dispatchPlan.expectReplicationFactor,
                    mode: opResult.dispatchPlan.applyPlan ? t('app.dispatch.applied') : t('app.dispatch.previewOnly'),
                  })}
                </span>
              )}
            </div>
          )}
          <div className="dg-plan-form__foot">
            <Button icon={<EyeOutlined />} disabled={!paramReady} loading={opLoading === 'plan-preview'} onClick={() => runOp('plan-preview', () => planAction(false), false)}>
              {t('app.dispatch.previewPlan')}
            </Button>
            <Button danger type="primary" icon={<CaretRightOutlined />} disabled={!paramReady} loading={opLoading === 'plan-apply'} onClick={() => {
              if (planKind === 'balance') {
                withConfirm('plan-apply', t('app.dispatch.confirmBalance'), () => planAction(true));
              } else if (planKind === 'replication') {
                withConfirm('plan-apply', t('app.dispatch.confirmReplication', { value: replication ?? 0 }), () => planAction(true));
              } else {
                withConfirm('plan-apply', t('app.dispatch.confirmPartitions', { value: partitions ?? 0 }), () => planAction(true));
              }
            }}>
              {t('app.dispatchGraph.createBtn')}
            </Button>
          </div>
        </div>
      </Modal>

      <Drawer
        className="detail-drawer"
        title={t('app.dispatch.metaDrawerTitle')}
        size={620}
        open={metaOpen}
        onClose={() => setMetaOpen(false)}
      >
        {business?.clusterMeta ? (
          <div className="dispatch-meta-drawer">
            <div className="drawer-section-title"><strong>{t('app.dispatch.targetTopology')}</strong><span>{t('app.dispatch.partitionCountUnit', { count: business.clusterMeta.meta.length })}</span></div>
            <PartitionMetaTable rows={business.clusterMeta.meta} />
            <div className="drawer-section-title"><strong>{t('app.dispatch.lastTopology')}</strong><span>{t('app.dispatch.partitionCountUnit', { count: business.clusterMeta.lastMeta.length })}</span></div>
            {business.clusterMeta.lastMeta.length > 0 ? (
              <PartitionMetaTable rows={business.clusterMeta.lastMeta} />
            ) : (
              <Empty description={t('app.dispatch.emptyLastMeta')} />
            )}
          </div>
        ) : (
          <Empty description={t('app.dispatch.emptyMeta')} />
        )}
      </Drawer>

    </div>
  );
}
