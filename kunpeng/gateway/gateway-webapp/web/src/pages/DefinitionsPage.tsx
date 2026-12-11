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
import { App, Button, Descriptions, Drawer, Input, Tag, Typography } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { EyeOutlined, ReloadOutlined, SearchOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { useThemeMode } from '../theme/ThemeModeContext';
import BpmnDiagram from '../business/BpmnDiagram';
import { DefinitionFlowVisual } from '../business/BusinessHeroVisuals';
import {
  queryDefinitionDetail,
  queryDefinitions,
  type DefinitionDetail,
  type DefinitionRow,
} from '../business/queryApi';
import { useCursorPage } from '../business/useCursorPage';
import { useFillHeight } from '../hooks/useFillHeight';
import { ErrorAlert } from '../components/ErrorAlert';
import PageHeader from '../components/PageHeader';
import BusinessTable from '../business/BusinessTable';

/** 流程定义监管：定义列表（部署分区，id 升序 cursor 分页）+ 详情抽屉（基础信息 + BPMN 图预览） */
export default function DefinitionsPage() {
  const { t } = useTranslation();
  const { mode } = useThemeMode();
  const { message } = App.useApp();
  /** 复制成功改走 message 轻提示（tooltips:false 关掉 antd 内建图标旁小气泡，DispatchPage 同款 toast 用法） */
  const copyFeedback = { tooltips: false, onCopy: () => message.success(t('biz.common.copied')) };
  const [definitionKey, setDefinitionKey] = useState('');
  const [tenantId, setTenantId] = useState('');
  const [applied, setApplied] = useState({ definitionKey: '', tenantId: '' });
  const [detail, setDetail] = useState<DefinitionDetail | null>(null);
  const [detailOpen, setDetailOpen] = useState(false);
  const [detailError, setDetailError] = useState<string>();

  const filterKey = `${applied.definitionKey}|${applied.tenantId}`;
  const pager = useCursorPage({
    build: (after) => ({
      afterDefinitionId: after,
      limit: 50,
      definitionKey: applied.definitionKey || undefined,
      tenantId: applied.tenantId || undefined,
    }),
    fetcher: queryDefinitions,
    filterKey,
  });

  const columns = useMemo<ColumnsType<DefinitionRow>>(
    () => [
      {
        title: t('biz.definition.id'),
        dataIndex: 'id',
        key: 'id',
        width: 190,
        fixed: 'left',
        /* ID 为 16 位长整型，单元格内放不下原生省略；copyable 图标随文本尾部 */
        render: (value: number) => <Typography.Text copyable={{ text: String(value), ...copyFeedback }}>{value}</Typography.Text>,
      },
      {
        title: t('biz.definition.key'),
        dataIndex: 'key',
        key: 'key',
        width: 280,
        render: (value: string) => (
          <Typography.Text style={{ maxWidth: 250 }} ellipsis={{ tooltip: value }} copyable={{ text: value, ...copyFeedback }}>
            {value}
          </Typography.Text>
        ),
      },
      {
        title: t('biz.definition.name'),
        dataIndex: 'name',
        key: 'name',
        width: 240,
        render: (value: string) => (
          <Typography.Text style={{ maxWidth: 220 }} ellipsis={{ tooltip: value }}>
            {value}
          </Typography.Text>
        ),
      },
      { title: t('biz.definition.version'), dataIndex: 'version', key: 'version', width: 80 },
      {
        title: t('biz.definition.versionTag'),
        dataIndex: 'versionTag',
        key: 'versionTag',
        width: 110,
        render: (value: string | null) => value ?? '-',
      },
      {
        title: t('biz.definition.ttl'),
        dataIndex: 'historyTimeToTtl',
        key: 'historyTimeToTtl',
        width: 90,
        render: (value: number) => (value < 0 ? t('biz.definition.ttlForever') : value),
      },
      {
        title: t('biz.common.tenant'),
        dataIndex: 'tenantId',
        key: 'tenantId',
        width: 120,
        render: (value: string | null) => value ?? '-',
      },
      {
        title: t('biz.common.actions'),
        key: 'actions',
        width: 90,
        fixed: 'right',
        render: (_, row) => (
          <Button
            type="link"
            size="small"
            icon={<EyeOutlined />}
            onClick={() => {
              setDetailOpen(true);
              setDetailError(undefined);
              setDetail(null);
              queryDefinitionDetail(row.id)
                .then(setDetail)
                .catch((e) => setDetailError(e instanceof Error ? e.message : String(e)));
            }}
          >
            {t('biz.common.view')}
          </Button>
        ),
      },
    ],
    [t],
  );

  const { pageRef, fillHeight } = useFillHeight();

  return (
    <div className="page page--fill" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
      <PageHeader
        eyebrow={t('biz.header.eyebrow')}
        title={t('biz.definition.title')}
        description={t('biz.definition.description')}
        visual={<DefinitionFlowVisual />}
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
        summary={t('biz.definition.summary')}
        top={
          <div className="biz-filters">
            <Input
              allowClear
              prefix={<SearchOutlined />}
              placeholder={t('biz.definition.filterKey')}
              value={definitionKey}
              onChange={(e) => setDefinitionKey(e.target.value)}
              onPressEnter={() => setApplied({ definitionKey, tenantId })}
              className="biz-toolbar__input"
            />
            <Input
              allowClear
              placeholder={t('biz.common.filterTenant')}
              value={tenantId}
              onChange={(e) => setTenantId(e.target.value)}
              onPressEnter={() => setApplied({ definitionKey, tenantId })}
              className="biz-toolbar__input"
            />
            <Button
              type="primary"
              icon={<SearchOutlined />}
              onClick={() => setApplied({ definitionKey, tenantId })}
            >
              {t('biz.common.search')}
            </Button>
            <Button icon={<ReloadOutlined />} onClick={pager.refresh}>
              {t('biz.common.refresh')}
            </Button>
          </div>
        }
      />
      <Drawer
        open={detailOpen}
        onClose={() => setDetailOpen(false)}
        width={720}
        title={t('biz.definition.detailTitle')}
        destroyOnClose
      >
        {detailError && <ErrorAlert message={detailError} />}
        {detail ? (
          <>
            <Descriptions
              size="small"
              column={2}
              items={[
                { key: 'id', label: t('biz.definition.id'), children: detail.id },
                { key: 'key', label: t('biz.definition.key'), children: detail.key },
                { key: 'name', label: t('biz.definition.name'), children: detail.name },
                { key: 'version', label: t('biz.definition.version'), children: <Tag color="blue">v{detail.version}</Tag> },
                { key: 'tenant', label: t('biz.common.tenant'), children: detail.tenantId ?? '-' },
                {
                  key: 'ttl',
                  label: t('biz.definition.ttl'),
                  children: detail.historyTimeToTtl < 0 ? t('biz.definition.ttlForever') : detail.historyTimeToTtl,
                },
              ]}
            />
            <div className="biz-detail__section">{t('biz.definition.diagramSection')}</div>
            <BpmnDiagram xml={detail.resourceXml} mode={mode} height={420} />
          </>
        ) : (
          !detailError && <div className="biz-detail__loading" />
        )}
      </Drawer>
    </div>
  );
}
