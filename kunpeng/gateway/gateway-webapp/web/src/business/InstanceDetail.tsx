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
import { useEffect, useMemo, useState } from 'react';
import { Descriptions, Drawer, Empty, Spin, Table, Tabs, Tag } from 'antd';
import { useTranslation } from 'react-i18next';
import { time } from '../api';
import { useThemeMode } from '../theme/ThemeModeContext';
import BpmnDiagram from './BpmnDiagram';
import {
  activityMarker,
  queryDefinitionDetail,
  queryInstanceDetail,
  stateColor,
} from './queryApi';
import type { DefinitionDetail, InstanceDetail, VariableScope } from './queryApi';

interface VariableRow {
  key: string;
  scopeId: number;
  name: string;
  value: unknown;
}

interface InstanceDetailPanelProps {
  partitionId: number;
  instanceId: number;
}

/** 实例详情面板：基础信息 + 流程图（四态着色）+ 变量（按作用域）+ 流转明细（实例/任务页详情共用） */
export function InstanceDetailPanel({ partitionId, instanceId }: InstanceDetailPanelProps) {
  const { t } = useTranslation();
  const { mode } = useThemeMode();
  const [detail, setDetail] = useState<InstanceDetail>();
  const [definition, setDefinition] = useState<DefinitionDetail>();
  const [error, setError] = useState<string>();

  useEffect(() => {
    let active = true;
    setDetail(undefined);
    setDefinition(undefined);
    setError(undefined);
    queryInstanceDetail(partitionId, instanceId)
      .then((loaded) => {
        if (active) {
          setDetail(loaded);
          // 图渲染按 definitionId 现查定义列族取 XML；定义缺失降级为纯时间线视图
          queryDefinitionDetail(loaded.definitionId)
            .then((loadedDefinition) => {
              if (active) {
                setDefinition(loadedDefinition);
              }
            })
            .catch(() => {
              if (active) {
                setDefinition(undefined);
              }
            });
        }
      })
      .catch((e) => {
        if (active) {
          setError(e instanceof Error ? e.message : String(e));
        }
      });
    return () => {
      active = false;
    };
  }, [partitionId, instanceId]);

  const markers = useMemo(
    () =>
      (detail?.activities ?? [])
        .map((activity) => ({
          elementId: activity.activityDefinitionKey,
          marker: activityMarker(activity.state),
        }))
        .filter((item): item is { elementId: string; marker: 'biz-done' | 'biz-active' | 'biz-failed' } =>
          item.marker !== null,
        ),
    [detail],
  );

  const scopeRows = useMemo(() => {
    const scopes: VariableScope[] = detail?.variables ?? [];
    const rows: VariableRow[] = [];
    for (const scope of scopes) {
      for (const [name, value] of Object.entries(scope.variables ?? {})) {
        rows.push({ key: `${scope.scopeId}:${name}`, scopeId: scope.scopeId, name, value });
      }
    }
    return rows;
  }, [detail]);

  if (error) {
    return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={error} />;
  }
  if (!detail) {
    return (
      <div style={{ padding: 48, textAlign: 'center' }}>
        <Spin />
      </div>
    );
  }

  return (
    <div className="biz-detail">
      <Descriptions
        size="small"
        column={2}
        items={[
          { key: 'id', label: t('biz.instance.id'), children: detail.id },
          { key: 'definition', label: t('biz.instance.definition'), children: `${detail.definitionKey ?? '-'} / ${detail.definitionName ?? '-'}` },
          { key: 'state', label: t('biz.common.state'), children: <Tag color={stateColor(detail.state)}>{detail.state}</Tag> },
          { key: 'tenant', label: t('biz.common.tenant'), children: detail.tenantId ?? '-' },
          { key: 'businessKey', label: t('biz.instance.businessKey'), children: detail.businessKey ?? '-' },
          { key: 'startUser', label: t('biz.instance.startUser'), children: detail.startUser ?? '-' },
          { key: 'startTime', label: t('biz.common.startTime'), children: time(detail.startTime) },
          { key: 'endTime', label: t('biz.common.endTime'), children: time(detail.endTime) },
        ]}
      />
      <Tabs
        className="biz-detail__tabs"
        items={[
          {
            key: 'diagram',
            label: t('biz.instance.tabDiagram'),
            children: definition ? (
              <BpmnDiagram xml={definition.resourceXml} mode={mode} markers={markers} height={320} />
            ) : (
              <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('biz.instance.definitionMissing')} />
            ),
          },
          {
            key: 'variables',
            label: t('biz.instance.tabVariables'),
            children: (
              <Table<VariableRow>
                size="small"
                rowKey="key"
                dataSource={scopeRows}
                pagination={false}
                columns={[
                  { title: t('biz.instance.variableScope'), dataIndex: 'scopeId', key: 'scope' },
                  { title: t('biz.instance.variableName'), dataIndex: 'name', key: 'name' },
                  {
                    title: t('biz.instance.variableValue'),
                    key: 'value',
                    render: (_, row) => <code className="biz-variable-value">{stringify(row.value)}</code>,
                  },
                ]}
              />
            ),
          },
          {
            key: 'activities',
            label: t('biz.instance.tabActivities'),
            children: (
              <Table
                size="small"
                rowKey="id"
                dataSource={detail.activities}
                pagination={false}
                columns={[
                  { title: t('biz.instance.activityId'), dataIndex: 'id', key: 'id', width: 110 },
                  { title: t('biz.instance.activityName'), key: 'name', render: (_, row: InstanceDetail['activities'][number]) => row.activityDefinitionName ?? row.activityDefinitionKey },
                  { title: t('biz.instance.activityType'), dataIndex: 'activityType', key: 'activityType', width: 130 },
                  { title: t('biz.common.state'), key: 'state', width: 110, render: (_, row: InstanceDetail['activities'][number]) => <Tag color={stateColor(row.state)}>{row.state}</Tag> },
                  { title: t('biz.common.startTime'), key: 'startTime', width: 170, render: (_, row: InstanceDetail['activities'][number]) => time(row.startTime) },
                  { title: t('biz.common.endTime'), key: 'endTime', width: 170, render: (_, row: InstanceDetail['activities'][number]) => time(row.endTime) },
                ]}
              />
            ),
          },
        ]}
      />
    </div>
  );
}

interface InstanceDetailDrawerProps extends InstanceDetailPanelProps {
  open: boolean;
  onClose: () => void;
}

/** 实例详情抽屉（实例列表行点击打开） */
export function InstanceDetailDrawer({ partitionId, instanceId, open, onClose }: InstanceDetailDrawerProps) {
  const { t } = useTranslation();
  return (
    <Drawer
      open={open}
      onClose={onClose}
      width={720}
      title={t('biz.instance.detailTitle', { id: instanceId })}
      destroyOnClose
    >
      {open && partitionId > 0 && instanceId > 0 && (
        <InstanceDetailPanel partitionId={partitionId} instanceId={instanceId} />
      )}
    </Drawer>
  );
}

/** 变量值序列化（长文本截断显示） */
function stringify(value: unknown): string {
  const text = typeof value === 'string' ? value : JSON.stringify(value);
  return text.length > 120 ? `${text.slice(0, 120)}…` : text;
}
