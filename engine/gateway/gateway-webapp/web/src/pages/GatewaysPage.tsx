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
import { useEffect, useMemo, useState } from 'react';
import { ThunderboltOutlined } from '@ant-design/icons';
import { Alert, Empty, Table, Tag } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { useTranslation } from 'react-i18next';
import { api } from '../api';
import { usePolling } from '../usePolling';
import { useFillHeight } from '../hooks/useFillHeight';
import { useThemeMode } from '../theme/ThemeModeContext';
import { ErrorAlert } from '../components/ErrorAlert';
import EChart from '../components/EChart';
import PageHeader from '../components/PageHeader';
import SectionHeader from '../components/SectionHeader';
import WorkerPulseVisual from '../components/WorkerPulseVisual';
import type { GatewayVo } from '../types';

/** 后端 GatewayLoadSnapshotVo 镜像（SSE 推送，查询失败 connectorNum = -1） */
interface LoadVo {
  grpcAddress: string;
  nodeId: string;
  connectorNum: number;
}

export default function GatewaysPage() {
  const { t } = useTranslation();
  const { mode } = useThemeMode();
  const { data, error, loading } = usePolling<GatewayVo[]>(() => api<GatewayVo[]>('/gateways'));
  const [loads, setLoads] = useState<Record<string, LoadVo>>({});

  /** 网关负载走 SSE 后台推送：后端统一节拍采样全网关并推快照，前端不再逐网关轮询/手动查询 */
  useEffect(() => {
    const source = new EventSource('/api/v1/webapp/gateways/load/stream');
    source.addEventListener('gateway-load', (event) => {
      const rows = JSON.parse((event as MessageEvent<string>).data) as LoadVo[];
      setLoads(Object.fromEntries(rows.map((row) => [row.grpcAddress, row])));
    });
    return () => source.close();
  }, []);

  if (error && !data) {
    return <ErrorAlert message={error} />;
  }

  const gateways = data ?? [];

  const hasKnownLoad = gateways.some((g) => loads[g.grpcAddress]?.connectorNum >= 0);

  // ECharts 渲染到 canvas，fillStyle 不解析 var()；取色时把 CSS 变量解析成具体色值（mode 变化触发重算）
  const loadOption = useMemo(() => {
    const rootStyle = getComputedStyle(document.documentElement);
    const cssVar = (name: string) => rootStyle.getPropertyValue(name).trim();
    const entries = gateways.map((g) => ({
      address: g.grpcAddress.replace(/^https?:\/\//, ''),
      value: loads[g.grpcAddress]?.connectorNum ?? 0,
      known: g.grpcAddress in loads,
    }));
    return {
      tooltip: { trigger: 'axis', axisPointer: { type: 'shadow' } },
      grid: { left: 8, right: 16, top: 18, bottom: 0, containLabel: true },
      xAxis: {
        type: 'category',
        data: entries.map((e) => e.address),
        axisLine: { lineStyle: { color: cssVar('--accent-line') } },
        axisTick: { show: false },
        axisLabel: { color: cssVar('--muted') },
      },
      yAxis: {
        type: 'value',
        minInterval: 1,
        splitLine: { lineStyle: { color: cssVar('--line-soft') } },
        axisLabel: { color: cssVar('--muted') },
      },
      series: [
        {
          name: t('app.gateways.chartSeries'),
          type: 'bar',
          barWidth: 26,
          itemStyle: { borderRadius: [6, 6, 0, 0], color: '#246bfd' },
          label: { show: true, position: 'top', color: cssVar('--text-2') },
          data: entries.map((e) => (e.known && e.value >= 0 ? e.value : null)),
        },
      ],
    };
  }, [gateways, loads, t, mode]);

  const columns: ColumnsType<GatewayVo> = [
    { title: t('app.gateways.colNode'), dataIndex: 'nodeId', render: (v: string) => <span className="worker-name"><ThunderboltOutlined />{v}</span> },
    { title: t('app.gateways.colVersion'), dataIndex: 'version', render: (v: string) => <Tag className="id-tag">{v}</Tag> },
    {
      title: t('app.gateways.colGrpc'),
      dataIndex: 'grpcAddress',
      render: (v: string) => <code className="address-code">{v}</code>,
    },
    {
      title: t('app.gateways.colDiscovery'),
      dataIndex: 'allowClientDiscovery',
      render: (v: boolean) => (v ? <Tag color="success">{t('app.gateways.allow')}</Tag> : <Tag color="warning">{t('app.gateways.deny')}</Tag>),
    },
    {
      title: t('app.gateways.colLoad'),
      key: 'load',
      render: (_, g) => {
        const load = loads[g.grpcAddress];
        if (!load) {
          return <span className="load-waiting">{t('app.gateways.loadWaiting')}</span>;
        }
        return load.connectorNum >= 0 ? (
          <Tag color="geekblue">{t('app.gateways.connections', { count: load.connectorNum })}</Tag>
        ) : (
          <Tag color="error">{t('app.gateways.queryFailed')}</Tag>
        );
      },
    },
  ];

  const { pageRef, fillHeight } = useFillHeight();

  return (
    <div className="page page--fill" ref={pageRef} style={fillHeight ? { height: fillHeight } : undefined}>
      <PageHeader
        compact
        eyebrow="GATEWAY DISCOVERY"
        title={t('app.gateways.heroTitle')}
        description={t('app.gateways.heroDesc')}
        visual={<WorkerPulseVisual />}
      />

      {error && <Alert type="warning" showIcon title={t('app.common.partialError', { error })} style={{ marginBottom: 14 }} />}

      {/* 负载区固定在上（图表定高），网关发现列表吃满剩余高度、表体内部滚动；2026-12-03 图表 230→180 压矮，把空间让给可能很多行的发现列表；
          同日标题区间距 18→2（gateway-compact-head），省出的 16px 还给图表 180→196，面板总高不变、图表纵向多显示 */}
      <section className="panel gateway-compact-head">
        <SectionHeader title={t('app.gateways.loadTitle')} description={t('app.gateways.loadDesc')} />
        {hasKnownLoad ? (
          <EChart option={loadOption} height={196} />
        ) : (
          <Empty description={t('app.gateways.loadEmpty')} style={{ padding: '20px 0' }} />
        )}
      </section>

      <section className="panel table-panel gateway-compact-head">
        <SectionHeader
          title={t('app.gateways.listTitle')}
          description={t('app.gateways.listDesc', { count: gateways.length })}
        />
        <Table
          rowKey="grpcAddress"
          size="medium"
          loading={loading && !data}
          dataSource={gateways}
          columns={columns}
          pagination={false}
          /* y=1 仅触发表头/表体分离（表头吸顶），实际体高由 .page--fill flex 链 CSS 决定 */
          scroll={{ y: 1 }}
          locale={{ emptyText: <Empty description={t('app.gateways.empty')} /> }}
        />
      </section>
    </div>
  );
}
