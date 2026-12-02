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
import {
  ApartmentOutlined,
  AppstoreAddOutlined,
  BranchesOutlined,
  CloudServerOutlined,
  ClusterOutlined,
} from '@ant-design/icons';
import { useTranslation } from 'react-i18next';

interface DispatchCenterVisualProps {
  badge?: string;
}

/**
 * 调度中心 hero 概念动画（装饰视觉两分法——纯示意死数据，不接真实集群态）：
 * 正中调度中枢向全系统多受控域辐射双向控制总线（正向指令下发 + 反向 ACK 回流），
 * 右下虚线扩展槽表达后续可持续接入更多系统调度能力，底部独立浮动徽章零遮挡。
 */
export default function DispatchCenterVisual({ badge }: DispatchCenterVisualProps) {
  const { t } = useTranslation();

  return (
    <div className="dispatch-center-visual" aria-hidden="true">
      <svg viewBox="0 0 360 108">
        <defs>
          <path id="dispatch-cv-p1" d="M160 40 C138 40 128 22 108 22" />
          <path id="dispatch-cv-p2" d="M160 50 C138 50 128 70 108 70" />
          <path id="dispatch-cv-p3" d="M200 40 C222 40 232 22 252 22" />
          <path id="dispatch-cv-p4" d="M200 50 C222 50 232 70 252 70" />
          <path id="dispatch-cv-r1" d="M108 22 C128 22 138 40 160 40" />
          <path id="dispatch-cv-r3" d="M252 22 C232 22 222 40 200 40" />
        </defs>
        <g className="dispatch-cv-links">
          <use href="#dispatch-cv-p1" />
          <use href="#dispatch-cv-p2" />
          <use href="#dispatch-cv-p3" />
          <use href="#dispatch-cv-p4" />
        </g>
        <g className="dispatch-cv-flows">
          <use href="#dispatch-cv-p1" />
          <use href="#dispatch-cv-p2" />
          <use href="#dispatch-cv-p3" />
          <use href="#dispatch-cv-p4" />
        </g>
        {/* 中枢双层轨道与呼吸脉冲环 */}
        <circle className="dispatch-cv-pulse" cx="180" cy="45" r="20" />
        <circle className="dispatch-cv-orbit" cx="180" cy="45" r="30" />
        <circle className="dispatch-cv-orbit--arc" cx="180" cy="45" r="26" />
        {/* 指令下发粒子（中枢 → 受控域） */}
        <circle className="dispatch-cv-particle" r="2.7">
          <animateMotion dur="2.1s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-p1" />
          </animateMotion>
        </circle>
        <circle className="dispatch-cv-particle dispatch-cv-particle--cyan" r="2.7">
          <animateMotion dur="2.3s" begin=".5s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-p2" />
          </animateMotion>
        </circle>
        <circle className="dispatch-cv-particle dispatch-cv-particle--violet" r="2.7">
          <animateMotion dur="2.0s" begin=".25s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-p3" />
          </animateMotion>
        </circle>
        <circle className="dispatch-cv-particle dispatch-cv-particle--green" r="2.7">
          <animateMotion dur="2.4s" begin=".8s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-p4" />
          </animateMotion>
        </circle>
        {/* 回执 ACK 粒子（受控域 → 中枢） */}
        <circle className="dispatch-cv-particle dispatch-cv-particle--green" r="2.1" opacity="0.85">
          <animateMotion dur="2.7s" begin="1.0s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-r1" />
          </animateMotion>
        </circle>
        <circle className="dispatch-cv-particle dispatch-cv-particle--green" r="2.1" opacity="0.85">
          <animateMotion dur="2.9s" begin="1.4s" repeatCount="indefinite">
            <mpath href="#dispatch-cv-r3" />
          </animateMotion>
        </circle>
      </svg>

      <div className="dispatch-cv-core">
        <ClusterOutlined />
      </div>

      <div className="dispatch-cv-chip dispatch-cv-chip--tl">
        <i className="dispatch-cv-dot dispatch-cv-dot--blue" />
        <span className="dispatch-cv-chip__icon"><ApartmentOutlined /></span>
        <span>Topology</span>
      </div>
      <div className="dispatch-cv-chip dispatch-cv-chip--bl">
        <i className="dispatch-cv-dot dispatch-cv-dot--cyan" />
        <span className="dispatch-cv-chip__icon"><CloudServerOutlined /></span>
        <span>Nodes</span>
      </div>
      <div className="dispatch-cv-chip dispatch-cv-chip--tr">
        <i className="dispatch-cv-dot dispatch-cv-dot--violet" />
        <span className="dispatch-cv-chip__icon"><BranchesOutlined /></span>
        <span>Routing</span>
      </div>
      <div className="dispatch-cv-chip dispatch-cv-chip--br dispatch-cv-chip--ext">
        <i className="dispatch-cv-dot dispatch-cv-dot--green" />
        <span className="dispatch-cv-chip__icon"><AppstoreAddOutlined /></span>
        <span>More +</span>
      </div>

      <span className="dispatch-cv-badge">
        <i className="live-dot" />
        {badge ?? t('app.dispatch.visualBadge')}
      </span>
    </div>
  );
}
