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
import { Button, Input, Select, Tag } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { time } from '../api';
import { useBrokers } from '../data/ClusterDataContext';
import {
  businessPartitionIds,
  queryJobs,
  stateColor,
  type JobRow,
} from '../business/queryApi';
import { useCursorPage } from '../business/useCursorPage';
import BusinessTable from '../business/BusinessTable';
import { useFillHeight } from '../hooks/useFillHeight';
import { JobQueueVisual } from '../business/BusinessHeroVisuals';
import { ErrorAlert } from '../components/ErrorAlert';
import PageHeader from '../components/PageHeader';

/** Job 监控：分区选择 + 值级过滤（状态/类型/锁定执行器/租户）+ cursor 分页 */
export default function JobsPage() {
  const { t } = useTranslation();
  const brokers = useBrokers();
  const partitionIds = useMemo(() => businessPartitionIds(brokers), [brokers]);
  const [partitionId, setPartitionId] = useState<number>();
  const effectivePartition = partitionId ?? partitionIds[0];
  const [state, setState] = useState('');
  const [jobType, setJobType] = useState('');
  const [lockOwner, setLockOwner] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [applied, setApplied] = useState({ state: '', jobType: '', lockOwner: '', tenantId: '' });

  const filterKey = `${effectivePartition ?? ''}|${applied.state}|${applied.jobType}|${applied.lockOwner}|${applied.tenantId}`;
  const pager = useCursorPage({
    build: (after) => ({
      partitionId: effectivePartition ?? 0,
      afterJobId: after,
      limit: 50,
      state: applied.state || undefined,
      jobType: applied.jobType || undefined,
      lockOwner: applied.lockOwner || undefined,
      tenantId: applied.tenantId || undefined,
    }),
    fetcher: queryJobs,
    filterKey,
    enabled: effectivePartition != null,
  });

  const columns = useMemo<ColumnsType<JobRow>>(
    () => [
      { title: t('biz.job.id'), dataIndex: 'id', key: 'id', width: 110, fixed: 'left' },
      {
        title: t('biz.job.type'),
        dataIndex: 'jobType',
        key: 'jobType',
        width: 180,
        ellipsis: true,
        fixed: 'left',
        render: (value: string | null) => value ?? '-',
      },
      {
        title: t('biz.common.state'),
        dataIndex: 'state',
        key: 'state',
        width: 110,
        render: (value: string) => <Tag color={stateColor(value)}>{value}</Tag>,
      },
      { title: t('biz.job.retries'), dataIndex: 'retries', key: 'retries', width: 80 },
      {
        title: t('biz.job.lockOwner'),
        dataIndex: 'lockOwner',
        key: 'lockOwner',
        width: 160,
        ellipsis: true,
        render: (value: string | null) => value ?? '-',
      },
      { title: t('biz.instance.id'), dataIndex: 'processInstanceId', key: 'processInstanceId', width: 110 },
      {
        title: t('biz.job.activityKey'),
        dataIndex: 'activityDefinitionKey',
        key: 'activityDefinitionKey',
        width: 150,
        ellipsis: true,
        render: (value: string | null) => value ?? '-',
      },
      { title: t('biz.common.startTime'), key: 'startTime', width: 170, render: (_, row) => time(row.startTime) },
      { title: t('biz.job.lockExpire'), key: 'lockExpireTime', width: 170, render: (_, row) => time(row.lockExpireTime) },
      {
        title: t('biz.job.deniedReason'),
        dataIndex: 'deniedReason',
        key: 'deniedReason',
        ellipsis: true,
        render: (value: string | null) => value ?? '-',
      },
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

  const applyFilters = () => setApplied({ state, jobType, lockOwner, tenantId });

  const { pageRef, fillHeight } = useFillHeight();

  return (
    <div className="page page--fill" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
      <PageHeader
        eyebrow={t('biz.header.eyebrow')}
        title={t('biz.job.title')}
        description={t('biz.job.description')}
        visual={<JobQueueVisual />}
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
        summary={t('biz.job.summary')}
        summaryNote={effectivePartition != null ? t('biz.common.partition', { id: effectivePartition }) : undefined}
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
              placeholder={t('biz.job.filterType')}
              value={jobType}
              onChange={(e) => setJobType(e.target.value)}
              onPressEnter={applyFilters}
              className="biz-toolbar__input"
            />
            <Input
              allowClear
              placeholder={t('biz.job.filterLockOwner')}
              value={lockOwner}
              onChange={(e) => setLockOwner(e.target.value)}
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
    </div>
  );
}
