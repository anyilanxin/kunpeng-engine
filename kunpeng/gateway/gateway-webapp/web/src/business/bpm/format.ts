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
import type { TFunction } from 'i18next';
import { elementTypeName } from './definitionModel';
import type { NodeState } from './instanceStatus';

/** BPMN 元素类型三语文案（支持 bpmn:UserTask / USER_TASK / userTask） */
export function activityTypeLabel(t: TFunction, rawType?: string | null): string {
  const key = elementTypeName(rawType ?? '');
  if (!key) {
    return '-';
  }
  const i18nKey = `biz.bpm.elementType.${key}`;
  const translated = t(i18nKey);
  return translated === i18nKey ? (rawType ?? key) : translated;
}

/** 节点六态三语文案 */
export function nodeStateLabel(t: TFunction, state: NodeState): string {
  return t(`biz.bpm.nodeState.${state}`);
}

/** 变量值的类型标签（用于表格与节点弹框快速辨识） */
export function variableValueType(value: unknown): string {
  if (value === null) {
    return 'null';
  }
  if (value === undefined) {
    return 'undefined';
  }
  if (Array.isArray(value)) {
    return 'array';
  }
  return typeof value;
}

/** 变量值格式化为可读字符串（对象/数组按 2 空格缩进美化，基本类型直出） */
export function formatVariableValue(value: unknown, pretty = false): string {
  if (value === null) {
    return 'null';
  }
  if (value === undefined) {
    return '-';
  }
  if (typeof value === 'string') {
    return value;
  }
  if (typeof value === 'number' || typeof value === 'boolean') {
    return String(value);
  }
  try {
    return JSON.stringify(value, null, pretty ? 2 : undefined);
  } catch {
    return String(value);
  }
}

/** 复制文本到剪贴板并触发外部反馈 */
export function copyText(text: string, onCopied?: () => void): void {
  if (navigator.clipboard?.writeText) {
    navigator.clipboard.writeText(text).then(() => onCopied?.()).catch(() => {});
    return;
  }
  const input = document.createElement('textarea');
  input.value = text;
  input.style.position = 'fixed';
  input.style.opacity = '0';
  document.body.appendChild(input);
  input.select();
  try {
    document.execCommand('copy');
    onCopied?.();
  } finally {
    input.remove();
  }
}
