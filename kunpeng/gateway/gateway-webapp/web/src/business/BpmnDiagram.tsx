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
import { useEffect, useRef, useState } from 'react';
import { NavigatedViewer } from '@kunpeng-io/bpmn-js';
import '@kunpeng-io/bpmn-js/styles';
import { Empty, Spin } from 'antd';
import { useTranslation } from 'react-i18next';

/** 元素着色标记（元素 id → 四态标记类，null 清除） */
export interface DiagramMarker {
  elementId: string;
  marker: 'biz-done' | 'biz-active' | 'biz-failed' | null;
}

interface BpmnDiagramProps {
  xml: string;
  mode: 'light' | 'dark';
  markers?: DiagramMarker[];
  height?: number;
}

/** 渲染缺省主题（明暗双档，随模式重开 viewer） */
const RENDERER_THEMES = {
  light: { defaultStrokeColor: '#000000', defaultFillColor: '#ffffff', labelColor: '#000000' },
  dark: { defaultStrokeColor: '#d6d6da', defaultFillColor: '#26262a', labelColor: '#d6d6da' },
} as const;

/** canvas 服务面（仅声明本组件用到的操作） */
interface CanvasService {
  zoom: (type: string, direction?: string) => void;
  addMarker: (id: string, marker: string) => void;
  removeMarker: (id: string, marker: string) => void;
}

/** BPMN 只读图（NavigatedViewer 可缩放平移；四态着色经 canvas 标记叠加，xml 更新重导入） */
export default function BpmnDiagram({ xml, mode, markers = [], height = 300 }: BpmnDiagramProps) {
  const { t } = useTranslation();
  const hostRef = useRef<HTMLDivElement>(null);
  const viewerRef = useRef<NavigatedViewer | null>(null);
  const [importing, setImporting] = useState(true);
  const [failed, setFailed] = useState(false);

  // xml/模式变化 → 重建 viewer 导入（模式经渲染器主题在构建期注入，换档必须重开实例）
  useEffect(() => {
    const host = hostRef.current;
    if (!host) {
      return undefined;
    }
    viewerRef.current?.destroy();
    const viewer = new NavigatedViewer({
      container: host,
      bpmnRenderer: { ...RENDERER_THEMES[mode] },
    });
    viewerRef.current = viewer;
    setImporting(true);
    setFailed(false);
    let active = true;
    viewer
      .importXML(xml)
      .then(() => {
        if (!active) {
          return;
        }
        try {
          (viewer.get('canvas') as unknown as CanvasService).zoom('fit-viewport', 'center');
        } catch {
          // 画布尚未就绪不遮蔽成功导入
        }
      })
      .catch(() => {
        if (active) {
          setFailed(true);
        }
      })
      .finally(() => {
        if (active) {
          setImporting(false);
        }
      });
    return () => {
      active = false;
      viewer.destroy();
      if (viewerRef.current === viewer) {
        viewerRef.current = null;
      }
    };
  }, [xml, mode]);

  // 标记叠加（导入完成后按元素 id 增删标记类）
  useEffect(() => {
    const viewer = viewerRef.current;
    if (!viewer || importing || failed) {
      return;
    }
    const canvas = viewer.get('canvas') as unknown as CanvasService;
    for (const { elementId, marker } of markers) {
      for (const cls of ['biz-done', 'biz-active', 'biz-failed']) {
        if (cls !== marker) {
          try {
            canvas.removeMarker(elementId, cls);
          } catch {
            // 元素不在图中（如已删除的元素）忽略
          }
        }
      }
      if (marker) {
        try {
          canvas.addMarker(elementId, marker);
        } catch {
          // 同上
        }
      }
    }
  }, [markers, importing, failed]);

  if (failed) {
    return <Empty image={Empty.PRESENTED_IMAGE_SIMPLE} description={t('biz.diagram.renderFailed')} />;
  }
  return (
    <div className="biz-diagram" style={{ height, position: 'relative' }}>
      <div ref={hostRef} className="biz-diagram__host" />
      {importing && (
        <div className="biz-diagram__loading">
          <Spin />
        </div>
      )}
    </div>
  );
}
