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
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { App, Button, Empty, Spin, Table, Tabs, Tooltip, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import {
  ApartmentOutlined,
  ArrowLeftOutlined,
  CopyOutlined,
  ReloadOutlined,
} from '@ant-design/icons';
import { useLocation, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { time } from '../api';
import { ErrorAlert } from '../components/ErrorAlert';
import SectionHeader from '../components/SectionHeader';
import { useThemeMode } from '../theme/ThemeModeContext';
import {
  queryDefinitionDetail,
  queryInstanceDetail,
  type ActivityRow,
  type DefinitionDetail,
  type InstanceDetail,
} from '../business/queryApi';
import { parseDefinition } from '../business/bpm/definitionModel';
import {
  computeInstanceStatus,
  formatDuration,
  instancePillTone,
  mapActivityState,
  type NodeState,
} from '../business/bpm/instanceStatus';
import {
  activityTypeLabel,
  copyText,
  formatVariableValue,
  nodeStateLabel,
  variableValueType,
} from '../business/bpm/format';
import InstanceDiagram, { type InstanceDiagramHandle } from '../business/bpm/InstanceDiagram';

interface ProcessVariableRow {
  key: string;
  name: string;
  type: string;
  value: unknown;
}

interface NodeVariableRow {
  key: string;
  scopeId: number;
  activityKey: string;
  activityName: string;
  activityState: NodeState;
  name: string;
  type: string;
  value: unknown;
}

interface ActivityTableRow extends ActivityRow {
  seq: number;
  nodeState: NodeState;
}

/** 流程实例独立详情页：顶栏实例元信息 + 通栏 BPMN 动效流程图（点击节点弹框）+ 底部全宽三页签（流转明细 / 流程变量 / 节点变量） */
export default function ProcessInstanceDetailPage() {
  const { t } = useTranslation();
  const { mode } = useThemeMode();
  const { message } = App.useApp();
  const navigate = useNavigate();
  const location = useLocation();
  const [searchParams] = useSearchParams();
  const params = useParams<{ partitionId: string; instanceId: string }>();

  const partitionId = Number(params.partitionId);
  const instanceId = Number(params.instanceId);
  const validParams = Number.isFinite(partitionId) && partitionId > 0 && Number.isFinite(instanceId) && instanceId > 0;

  const fromParam = searchParams.get('from') ?? (location.state as { from?: string } | null)?.from;
  const backTarget = fromParam === 'user-tasks' ? '/user-tasks' : '/instances';
  const backLabel = fromParam === 'user-tasks' ? t('app.menu.userTasks') : t('app.menu.instances');

  const [detail, setDetail] = useState<InstanceDetail>();
  const [definition, setDefinition] = useState<DefinitionDetail>();
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string>();
  const [focusId, setFocusId] = useState<string | null>(null);
  const [hoverId, setHoverId] = useState<string | null>(null);
  const [activeTab, setActiveTab] = useState<'activities' | 'processVars' | 'nodeVars'>('activities');
  const diagramRef = useRef<InstanceDiagramHandle>(null);

  const notifyCopied = useCallback(() => {
    message.success(t('biz.common.copied'));
  }, [message, t]);

  const copyFeedback = useMemo(
    () => ({ tooltips: false as const, onCopy: notifyCopied }),
    [notifyCopied],
  );

  const load = useCallback(() => {
    if (!validParams) {
      setLoading(false);
      setError(t('biz.bpm.invalidInstanceParams'));
      return () => {};
    }
    let active = true;
    setLoading(true);
    setError(undefined);
    queryInstanceDetail(partitionId, instanceId)
      .then((loaded) => {
        if (!active) {
          return;
        }
        setDetail(loaded);
        setLoading(false);
        queryDefinitionDetail(loaded.definitionId)
          .then((loadedDef) => {
            if (active) {
              setDefinition(loadedDef);
            }
          })
          .catch(() => {
            if (active) {
              setDefinition(undefined);
            }
          });
      })
      .catch((e) => {
        if (active) {
          setError(e instanceof Error ? e.message : String(e));
          setLoading(false);
        }
      });
    return () => {
      active = false;
    };
  }, [partitionId, instanceId, validParams, t]);

  useEffect(() => load(), [load]);

  const model = useMemo(
    () => parseDefinition(definition?.resourceXml ?? ''),
    [definition?.resourceXml],
  );

  const status = useMemo(
    () => (detail ? computeInstanceStatus(model, detail) : null),
    [model, detail],
  );

  /** 流转明细（按开始时间升序编号） */
  const activityRows = useMemo<ActivityTableRow[]>(() => {
    if (!detail) {
      return [];
    }
    const sorted = [...(detail.activities ?? [])].sort(
      (a, b) => (a.startTime - b.startTime) || (a.id - b.id),
    );
    return sorted.map((item, idx) => ({
      ...item,
      seq: idx + 1,
      nodeState: mapActivityState(item.state),
    }));
  }, [detail]);

  /** 流程变量（scopeId === instance.id）与节点变量（scopeId !== instance.id）拆分 */
  const { processVarRows, nodeVarRows } = useMemo(() => {
    if (!detail) {
      return { processVarRows: [] as ProcessVariableRow[], nodeVarRows: [] as NodeVariableRow[] };
    }
    const activityById = new Map<number, ActivityRow>();
    for (const act of detail.activities ?? []) {
      activityById.set(act.id, act);
    }

    const pRows: ProcessVariableRow[] = [];
    const nRows: NodeVariableRow[] = [];

    for (const scope of detail.variables ?? []) {
      const entries = Object.entries(scope.variables ?? {});
      if (scope.scopeId === detail.id) {
        for (const [name, value] of entries) {
          pRows.push({
            key: `p:${name}`,
            name,
            type: variableValueType(value),
            value,
          });
        }
      } else {
        const act = activityById.get(scope.scopeId);
        const nodeKey = act?.activityDefinitionKey ?? '';
        const nodeName = act?.activityDefinitionName || model.nodes[nodeKey]?.name || nodeKey || `#${scope.scopeId}`;
        const nodeState: NodeState = act ? mapActivityState(act.state) : 'idle';
        for (const [name, value] of entries) {
          nRows.push({
            key: `n:${scope.scopeId}:${name}`,
            scopeId: scope.scopeId,
            activityKey: nodeKey,
            activityName: nodeName,
            activityState: nodeState,
            name,
            type: variableValueType(value),
            value,
          });
        }
      }
    }
    return { processVarRows: pRows, nodeVarRows: nRows };
  }, [detail, model.nodes]);

  const currentNodeNames = useMemo(() => {
    if (!status || status.currentNodeIds.length === 0) {
      return '';
    }
    return status.currentNodeIds
      .map((id) => status.nodes[id]?.node.name || status.nodes[id]?.latest?.activityDefinitionName || id)
      .join(' / ');
  }, [status]);

  const renderVariableValue = useCallback(
    (value: unknown) => {
      const formatted = formatVariableValue(value, true);
      const isComplex = typeof value === 'object' && value !== null;
      return (
        <div className="bpm-var-cell">
          {isComplex ? (
            <pre className="bpm-var-cell__pre">{formatted}</pre>
          ) : (
            <span className="bpm-var-cell__text">{formatted}</span>
          )}
          <Tooltip title={t('biz.bpm.copy')}>
            <button
              type="button"
              className="bpm-copy-btn"
              aria-label={t('biz.bpm.copy')}
              onClick={(e) => {
                e.stopPropagation();
                copyText(formatted, notifyCopied);
              }}
            >
              <CopyOutlined />
            </button>
          </Tooltip>
        </div>
      );
    },
    [notifyCopied, t],
  );

  const activityColumns = useMemo<ColumnsType<ActivityTableRow>>(
    () => [
      {
        title: '#',
        dataIndex: 'seq',
        key: 'seq',
        width: 54,
        align: 'center',
      },
      {
        title: t('biz.instance.activityId'),
        dataIndex: 'id',
        key: 'id',
        width: 220,
        render: (value: number) => (
          <span onClick={(e) => e.stopPropagation()}>
            <Typography.Text className="bpm-mono" copyable={{ text: String(value), ...copyFeedback }}>
              {value}
            </Typography.Text>
          </span>
        ),
      },
      {
        title: t('biz.instance.activityName'),
        key: 'name',
        width: 220,
        render: (_, row) => {
          const label = row.activityDefinitionName || model.nodes[row.activityDefinitionKey]?.name || row.activityDefinitionKey;
          return (
            <div className="bpm-node-cell">
              <strong>{label}</strong>
              {label !== row.activityDefinitionKey && <code>{row.activityDefinitionKey}</code>}
            </div>
          );
        },
      },
      {
        title: t('biz.instance.activityType'),
        dataIndex: 'activityType',
        key: 'activityType',
        width: 130,
        render: (value: string) => <span className="bpm-chip bpm-chip--muted">{activityTypeLabel(t, value)}</span>,
      },
      {
        title: t('biz.common.state'),
        key: 'state',
        width: 110,
        render: (_, row) => (
          <span className={`bpm-dot-label is-${row.nodeState}`}>
            {nodeStateLabel(t, row.nodeState)}
          </span>
        ),
      },
      {
        title: t('biz.bpm.enterTime'),
        key: 'startTime',
        width: 175,
        render: (_, row) => <span className="bpm-num">{time(row.startTime)}</span>,
      },
      {
        title: t('biz.bpm.leaveTime'),
        key: 'endTime',
        width: 175,
        render: (_, row) => (
          <span className="bpm-num">
            {row.endTime > 0 ? time(row.endTime) : t('biz.bpm.runningNow')}
          </span>
        ),
      },
      {
        title: t('biz.bpm.duration'),
        key: 'duration',
        width: 100,
        render: (_, row) => <span className="bpm-num">{formatDuration(row.startTime, row.endTime)}</span>,
      },
      {
        title: t('biz.bpm.parentActivityId'),
        dataIndex: 'parentActivityInstanceId',
        key: 'parentActivityInstanceId',
        width: 170,
        render: (value: number) => (value > 0 ? <span className="bpm-mono">{value}</span> : '-'),
      },
    ],
    [t, copyFeedback, model.nodes],
  );

  const processVarColumns = useMemo<ColumnsType<ProcessVariableRow>>(
    () => [
      {
        title: t('biz.instance.variableName'),
        dataIndex: 'name',
        key: 'name',
        width: 240,
        render: (value: string) => <code className="bpm-var-name">{value}</code>,
      },
      {
        title: t('biz.bpm.variableType'),
        dataIndex: 'type',
        key: 'type',
        width: 110,
        render: (value: string) => <span className="bpm-chip bpm-chip--muted">{value}</span>,
      },
      {
        title: t('biz.instance.variableValue'),
        key: 'value',
        render: (_, row) => renderVariableValue(row.value),
      },
    ],
    [t, renderVariableValue],
  );

  const nodeVarColumns = useMemo<ColumnsType<NodeVariableRow>>(
    () => [
      {
        title: t('biz.bpm.belongNode'),
        key: 'node',
        width: 220,
        render: (_, row) => (
          <div className="bpm-node-cell">
            <span className={`bpm-dot-label is-${row.activityState}`}>
              <strong>{row.activityName}</strong>
            </span>
            {row.activityKey && row.activityKey !== row.activityName && <code>{row.activityKey}</code>}
          </div>
        ),
      },
      {
        title: t('biz.instance.variableScope'),
        dataIndex: 'scopeId',
        key: 'scopeId',
        width: 220,
        render: (value: number) => (
          <span onClick={(e) => e.stopPropagation()}>
            <Typography.Text className="bpm-mono" copyable={{ text: String(value), ...copyFeedback }}>
              {value}
            </Typography.Text>
          </span>
        ),
      },
      {
        title: t('biz.instance.variableName'),
        dataIndex: 'name',
        key: 'name',
        width: 200,
        render: (value: string) => <code className="bpm-var-name">{value}</code>,
      },
      {
        title: t('biz.bpm.variableType'),
        dataIndex: 'type',
        key: 'type',
        width: 100,
        render: (value: string) => <span className="bpm-chip bpm-chip--muted">{value}</span>,
      },
      {
        title: t('biz.instance.variableValue'),
        key: 'value',
        render: (_, row) => renderVariableValue(row.value),
      },
    ],
    [t, copyFeedback, renderVariableValue],
  );

  const focusFromTable = useCallback((elementId: string) => {
    if (!elementId) {
      return;
    }
    setFocusId((prev) => (prev === elementId ? null : elementId));
  }, []);

  if (loading && !detail) {
    return (
      <div className="page bpm-detail-page">
        <div className="panel bpm-detail-loading">
          <Spin size="large" description={t('app.common.loading')}>
            <div style={{ width: 160, height: 48 }} />
          </Spin>
        </div>
      </div>
    );
  }

  if (error || !detail) {
    return (
      <div className="page bpm-detail-page">
        <div className="bpm-detail-bar">
          <Button type="text" className="bpm-back" icon={<ArrowLeftOutlined />} onClick={() => navigate(backTarget)}>
            {backLabel}
          </Button>
          <div className="bpm-detail-bar__actions">
            <Button icon={<ReloadOutlined />} onClick={() => load()}>
              {t('biz.common.refresh')}
            </Button>
          </div>
        </div>
        <div className="panel">
          {error ? (
            <ErrorAlert message={error} />
          ) : (
            <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('biz.common.empty')} />
          )}
        </div>
      </div>
    );
  }

  const displayTitle = detail.definitionName || definition?.name || detail.definitionKey || `#${detail.id}`;
  const initialChar = displayTitle.trim().slice(0, 1).toUpperCase() || 'P';
  const pillTone = instancePillTone(detail.state);
  const pillLabel = t(`biz.bpm.instanceState.${pillTone}`, { defaultValue: detail.state });

  return (
    <div className="page bpm-detail-page">
      <div className="bpm-detail-bar">
        <Button type="text" className="bpm-back" icon={<ArrowLeftOutlined />} onClick={() => navigate(backTarget)}>
          {backLabel}
        </Button>

        <div className="bpm-detail-bar__main">
          <span className="bpm-deficon" aria-hidden="true">{initialChar}</span>
          <div className="bpm-detail-bar__text">
            <div className="bpm-detail-bar__title">
              <h1>{displayTitle}</h1>
              <span className={`bpm-pill bpm-pill--${pillTone}`}>
                <i />
                {pillLabel}
              </span>
            </div>
            <div className="bpm-detail-bar__meta">
              {detail.startUser && (
                <span>{t('biz.bpm.metaStartUser', { user: detail.startUser })}</span>
              )}
              <span>
                {detail.definitionKey ?? '-'}
                {definition && <b>v{definition.version}</b>}
              </span>
              <span className="bpm-meta-tag">{t('biz.common.partition', { id: partitionId })}</span>
              <span>{t('biz.bpm.metaStartTime', { time: time(detail.startTime) })}</span>
              {detail.endTime > 0 && (
                <span>{t('biz.bpm.metaEndTime', { time: time(detail.endTime) })}</span>
              )}
              {detail.businessKey && (
                <span>{t('biz.bpm.metaBusinessKey', { key: detail.businessKey })}</span>
              )}
              {detail.tenantId && detail.tenantId !== '<default>' && (
                <span>{t('biz.bpm.metaTenant', { tenant: detail.tenantId })}</span>
              )}
              <span className="bpm-detail-bar__id">
                <code>#{detail.id}</code>
                <button
                  type="button"
                  className="bpm-copy-btn"
                  title={t('biz.bpm.copy')}
                  aria-label={t('biz.bpm.copy')}
                  onClick={() => copyText(String(detail.id), notifyCopied)}
                >
                  <CopyOutlined />
                </button>
              </span>
            </div>
          </div>
        </div>

        <div className="bpm-detail-bar__actions">
          <Button icon={<ReloadOutlined />} loading={loading} onClick={() => load()}>
            {t('biz.common.refresh')}
          </Button>
        </div>
      </div>

      <section className="panel bpm-diagram-panel">
        <SectionHeader
          icon={<ApartmentOutlined />}
          title={t('biz.instance.tabDiagram')}
          description={t('biz.bpm.diagramLegend')}
          extra={
            currentNodeNames ? (
              <span className="bpm-current">
                <i className="live-dot" />
                {t('biz.bpm.currentAt', { nodes: currentNodeNames })}
              </span>
            ) : (
              <span className="bpm-current is-finished">
                {detail.completed ? t('biz.bpm.instanceFinished') : t('biz.bpm.noActiveNode')}
              </span>
            )
          }
        />
        <InstanceDiagram
          ref={diagramRef}
          xml={definition?.resourceXml ?? ''}
          mode={mode}
          status={status}
          focusId={focusId}
          hoverId={hoverId}
          onSelect={setFocusId}
          onHover={setHoverId}
          onCopied={notifyCopied}
          height={520}
        />
      </section>

      <section className="panel bpm-bottom-panel">
        <Tabs
          activeKey={activeTab}
          onChange={(key) => setActiveTab(key as 'activities' | 'processVars' | 'nodeVars')}
          className="bpm-detail-tabs"
          items={[
            {
              key: 'activities',
              label: (
                <span className="bpm-tab-label">
                  {t('biz.bpm.tabFlowRecords')}
                  <b>{activityRows.length}</b>
                </span>
              ),
              children: (
                <Table<ActivityTableRow>
                  size="small"
                  rowKey="id"
                  columns={activityColumns}
                  dataSource={activityRows}
                  pagination={activityRows.length > 50 ? { pageSize: 50, showSizeChanger: false } : false}
                  scroll={{ x: 1120 }}
                  locale={{ emptyText: t('biz.common.empty') }}
                  rowClassName={(row) =>
                    [
                      'bpm-table-row',
                      row.activityDefinitionKey && row.activityDefinitionKey === focusId ? 'is-focused' : '',
                      row.activityDefinitionKey && row.activityDefinitionKey === hoverId ? 'is-hovered' : '',
                    ]
                      .filter(Boolean)
                      .join(' ')
                  }
                  onRow={(row) => ({
                    onClick: () => focusFromTable(row.activityDefinitionKey),
                    onMouseEnter: () => setHoverId(row.activityDefinitionKey || null),
                    onMouseLeave: () => setHoverId(null),
                  })}
                />
              ),
            },
            {
              key: 'processVars',
              label: (
                <span className="bpm-tab-label">
                  {t('biz.bpm.tabProcessVariables')}
                  <b>{processVarRows.length}</b>
                </span>
              ),
              children: (
                <Table<ProcessVariableRow>
                  size="small"
                  rowKey="key"
                  columns={processVarColumns}
                  dataSource={processVarRows}
                  pagination={processVarRows.length > 50 ? { pageSize: 50, showSizeChanger: false } : false}
                  scroll={{ x: 760 }}
                  locale={{ emptyText: t('biz.bpm.noProcessVariables') }}
                />
              ),
            },
            {
              key: 'nodeVars',
              label: (
                <span className="bpm-tab-label">
                  {t('biz.bpm.tabNodeVariables')}
                  <b>{nodeVarRows.length}</b>
                </span>
              ),
              children: (
                <Table<NodeVariableRow>
                  size="small"
                  rowKey="key"
                  columns={nodeVarColumns}
                  dataSource={nodeVarRows}
                  pagination={nodeVarRows.length > 50 ? { pageSize: 50, showSizeChanger: false } : false}
                  scroll={{ x: 960 }}
                  locale={{ emptyText: t('biz.bpm.noNodeVariablesInInstance') }}
                  rowClassName={(row) =>
                    [
                      row.activityKey ? 'bpm-table-row' : '',
                      row.activityKey && row.activityKey === focusId ? 'is-focused' : '',
                      row.activityKey && row.activityKey === hoverId ? 'is-hovered' : '',
                    ]
                      .filter(Boolean)
                      .join(' ')
                  }
                  onRow={(row) => ({
                    onClick: () => row.activityKey && focusFromTable(row.activityKey),
                    onMouseEnter: () => row.activityKey && setHoverId(row.activityKey),
                    onMouseLeave: () => setHoverId(null),
                  })}
                />
              ),
            },
          ]}
        />
      </section>
    </div>
  );
}
