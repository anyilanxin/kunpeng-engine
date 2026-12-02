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
import InstanceDiagram from './bpm/InstanceDiagram';

interface BpmnDiagramProps {
  xml: string;
  mode: 'light' | 'dark';
  height?: number;
}

/** 流程定义只读预览图（复用 InstanceDiagram 静态模式，自带缩放/居中控件与明暗主题适配） */
export default function BpmnDiagram({ xml, mode, height = 300 }: BpmnDiagramProps) {
  return <InstanceDiagram xml={xml} mode={mode} height={height} />;
}
