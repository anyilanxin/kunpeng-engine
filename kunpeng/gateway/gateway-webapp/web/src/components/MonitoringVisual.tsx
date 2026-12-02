/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 *   This program is free software: you can redistribute it and/or modify
 *   it under the terms of the GNU Affero General Public License as published by
 *   the Free Software Foundation, either version 3 of the License, or
 *   (at your option) any later version.
 *
 *   This program is distributed in the hope that it will be useful,
 *   but WITHOUT ANY WARRANTY; without even implied warranty of
 *   MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *   GNU Affero General Public License for more details.
 *
 *   You should have received a copy of the GNU Affero General Public License
 *   along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
import { useTranslation } from 'react-i18next';
import { DashboardOutlined } from '@ant-design/icons';

/**
 * 监控大屏 hero 视觉：时序波形 × 雷达扫描观测台。
 * 装饰视觉两分法——纯示意死数据，不接真实监控态。
 */
export default function MonitoringVisual() {
  const { t } = useTranslation();

  return (
    <div className="monitoring-visual" aria-hidden="true">
      <svg viewBox="0 0 170 118" width="170" height="118">
        {/* 时序波形（三条相位错开的监控曲线，dash 流动 = 采样时间线推进） */}
        <path
          className="monitoring-visual__wave monitoring-visual__wave--one"
          d="M4 30 L20 30 30 16 40 44 50 24 60 30 76 30 86 12 96 46 106 30"
        />
        <path
          className="monitoring-visual__wave monitoring-visual__wave--two"
          d="M4 58 L14 58 26 46 38 68 48 58 64 58 76 44 88 70 98 58 106 58"
        />
        <path
          className="monitoring-visual__wave monitoring-visual__wave--three"
          d="M4 86 L22 86 32 74 44 96 54 86 72 86 82 70 92 100 102 86 106 86"
        />
        {/* 采样点（曲线末端脉冲） */}
        <circle className="monitoring-visual__sample" cx="106" cy="30" r="3" />
        <circle className="monitoring-visual__sample monitoring-visual__sample--mid" cx="106" cy="58" r="3" />
        <circle className="monitoring-visual__sample monitoring-visual__sample--slow" cx="106" cy="86" r="3" />
        {/* 雷达扫描（同心环 + 旋转扫描扇 + 中心核） */}
        <circle className="monitoring-visual__ring" cx="140" cy="52" r="26" />
        <circle className="monitoring-visual__ring monitoring-visual__ring--inner" cx="140" cy="52" r="16" />
        <path
          className="monitoring-visual__sweep"
          d="M140 52 L140 26 A26 26 0 0 1 162.5 39 Z"
        />
      </svg>
      <div className="monitoring-visual__core-icon">
        <DashboardOutlined />
      </div>
      <span className="monitoring-visual__badge">
        <i className="live-dot" />
        {t('app.visuals.monitorLive')}
      </span>
    </div>
  );
}
