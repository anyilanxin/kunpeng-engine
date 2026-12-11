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
import { useMemo, useState } from 'react';
import { Button, Descriptions, Drawer, Input, Select, Tag } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { ArrowRightOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { useNavigate } from 'react-router-dom';
import { time } from '../api';
import { useBrokers } from '../data/ClusterDataContext';
import { UserTaskVisual } from '../business/BusinessHeroVisuals';
import {
  businessPartitionIds,
  queryUserTasks,
  stateColor,
  type UserTaskRow,
} from '../business/queryApi';
import { useCursorPage } from '../business/useCursorPage';
import BusinessTable from '../business/BusinessTable';
import { useFillHeight } from '../hooks/useFillHeight';
import { ErrorAlert } from '../components/ErrorAlert';
import PageHeader from '../components/PageHeader';

/** 用户任务监控：分区选择 + 值级过滤（状态/办理人/定义键）+ cursor 分页 + 任务详情抽屉（含直达实例详情页入口） */
export default function UserTasksPage() {
  const { t } = useTranslation();
  const navigate = useNavigate();
  const brokers = useBrokers();
  const partitionIds = useMemo(() => businessPartitionIds(brokers), [brokers]);
  const [partitionId, setPartitionId] = useState<number>();
  const effectivePartition = partitionId ?? partitionIds[0];
  const [state, setState] = useState('');
  const [assignee, setAssignee] = useState('');
  const [definitionKey, setDefinitionKey] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [applied, setApplied] = useState({ state: '', assignee: '', definitionKey: '', tenantId: '' });
  const [detail, setDetail] = useState<UserTaskRow | null>(null);

  const filterKey = `${effectivePartition ?? ''}|${applied.state}|${applied.assignee}|${applied.definitionKey}|${applied.tenantId}`;
  const pager = useCursorPage({
    build: (after) => ({
      partitionId: effectivePartition ?? 0,
      afterTaskId: after,
      limit: 50,
      state: applied.state || undefined,
      assignee: applied.assignee || undefined,
      definitionKey: applied.definitionKey || undefined,
      tenantId: applied.tenantId || undefined,
    }),
    fetcher: queryUserTasks,
    filterKey,
    enabled: effectivePartition != null,
  });

  const columns = useMemo<ColumnsType<UserTaskRow>>(
    () => [
      { title: t('biz.task.id'), dataIndex: 'id', key: 'id', width: 110 },
      { title: t('biz.task.name'), key: 'name', ellipsis: true, render: (_, row) => row.taskDefinitionName ?? row.taskDefinitionKey ?? '-' },
      {
        title: t('biz.common.state'),
        dataIndex: 'state',
        key: 'state',
        width: 110,
        render: (value: string) => <Tag color={stateColor(value)}>{value}</Tag>,
      },
      {
        title: t('biz.task.assignee'),
        dataIndex: 'assignee',
        key: 'assignee',
        width: 110,
        render: (value: string | null) => value ?? '-',
      },
      { title: t('biz.instance.id'), dataIndex: 'processInstanceId', key: 'processInstanceId', width: 110 },
      { title: t('biz.common.startTime'), key: 'startTime', width: 170, render: (_, row) => time(row.startTime) },
      { title: t('biz.task.dueDate'), key: 'dueDate', width: 170, render: (_, row) => time(row.dueDate) },
      {
        title: t('biz.common.tenant'),
        dataIndex: 'tenantId',
        key: 'tenantId',
        width: 110,
        render: (value: string | null) => value ?? '-',
      },
    ],
    [t],
  );

  const applyFilters = () => setApplied({ state, assignee, definitionKey, tenantId });

  const { pageRef, fillHeight } = useFillHeight();

  return (
    <div className="page page--fill" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
      <PageHeader
        eyebrow={t('biz.header.eyebrow')}
        title={t('biz.task.title')}
        description={t('biz.task.description')}
        visual={<UserTaskVisual />}
        compact
      />
      {pager.error && <ErrorAlert message={pager.error} />}
      <BusinessTable
        rowKey="id"
        columns={columns}
        dataSource={pager.rows}
        loading={pager.loading}
        pager={pager}
        emptyText={t('biz.common.empty')}
        summary={t('biz.task.summary')}
        summaryNote={effectivePartition != null ? t('biz.common.partition', { id: effectivePartition }) : undefined}
        onRowClick={setDetail}
        top={
          <div className="biz-filters">
            <Select
              className="biz-toolbar__partition"
              value={effectivePartition}
              onChange={setPartitionId}
              options={partitionIds.map((id) => ({ value: id, label: t('biz.common.partition', { id }) }))}
              placeholder={t('biz.common.partitionPlaceholder')}
            />
            <Select
              allowClear
              placeholder={t('biz.common.filterState')}
              value={state || undefined}
              onChange={(value) => setState(value ?? '')}
              options={['PENDING', 'ACTIVE', 'SUSPENDED', 'TIMEOUT'].map((value) => ({ value, label: value }))}
              className="biz-toolbar__select"
            />
            <Input
              allowClear
              prefix={<SearchOutlined />}
              placeholder={t('biz.task.filterAssignee')}
              value={assignee}
              onChange={(e) => setAssignee(e.target.value)}
              onPressEnter={applyFilters}
              className="biz-toolbar__input"
            />
            <Input
              allowClear
              placeholder={t('biz.common.filterDefinitionKey')}
              value={definitionKey}
              onChange={(e) => setDefinitionKey(e.target.value)}
              onPressEnter={applyFilters}
              className="biz-toolbar__input"
            />
            <Input
              allowClear
              placeholder={t('biz.common.filterTenant')}
              value={tenantId}
              onChange={(e) => setTenantId(e.target.value)}
              onPressEnter={applyFilters}
              className="biz-toolbar__input"
            />
            <Button type="primary" icon={<SearchOutlined />} onClick={applyFilters}>
              {t('biz.common.search')}
            </Button>
            <Button icon={<ReloadOutlined />} onClick={pager.refresh}>
              {t('biz.common.refresh')}
            </Button>
          </div>
        }
      />
      <Drawer
        open={detail != null}
        onClose={() => setDetail(null)}
        size={560}
        title={t('biz.task.detailTitle', { id: detail?.id ?? 0 })}
        destroyOnHidden
      >
        {detail && (
          <>
            <Descriptions
              size="small"
              column={2}
              items={[
                { key: 'name', label: t('biz.task.name'), children: detail.taskDefinitionName ?? detail.taskDefinitionKey ?? '-' },
                { key: 'state', label: t('biz.common.state'), children: <Tag color={stateColor(detail.state)}>{detail.state}</Tag> },
                { key: 'assignee', label: t('biz.task.assignee'), children: detail.assignee ?? '-' },
                { key: 'owner', label: t('biz.task.owner'), children: detail.owner ?? '-' },
                { key: 'instance', label: t('biz.instance.id'), children: detail.processInstanceId },
                { key: 'definition', label: t('biz.definition.key'), children: detail.definitionKey ?? '-' },
                { key: 'start', label: t('biz.common.startTime'), children: time(detail.startTime) },
                { key: 'due', label: t('biz.task.dueDate'), children: time(detail.dueDate) },
              ]}
            />
            {effectivePartition != null && (
              <div className="bpm-task-instance-jump">
                <div className="bpm-task-instance-jump__info">
                  <strong>{t('biz.task.instanceSection')}</strong>
                  <span>#{detail.processInstanceId} · {t('biz.common.partition', { id: effectivePartition })}</span>
                </div>
                <Button
                  type="primary"
                  icon={<ArrowRightOutlined />}
                  iconPlacement="end"
                  onClick={() => {
                    const targetInstanceId = detail.processInstanceId;
                    setDetail(null);
                    navigate(`/instances/${effectivePartition}/${targetInstanceId}?from=user-tasks`);
                  }}
                >
                  {t('biz.bpm.openInstanceDetail')}
                </Button>
              </div>
            )}
          </>
        )}
      </Drawer>
    </div>
  );
}
