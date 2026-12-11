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
import { useEffect, useLayoutEffect, useRef, useState, useSyncExternalStore } from 'react';
import type { ReactNode } from 'react';
import { CloseOutlined, CopyOutlined, LeftOutlined, RightOutlined } from '@ant-design/icons';
import { useTranslation } from 'react-i18next';
import { time } from '../../api';
import type { ActivityRow } from '../queryApi';
import type { DefinitionNode } from './definitionModel';
import { formatDuration, mapActivityState, type NodeState } from './instanceStatus';
import {
  activityTypeLabel,
  copyText,
  formatVariableValue,
  nodeStateLabel,
  variableValueType,
} from './format';

/** 当前展开的节点弹框外部 store：同一时刻只允许一个节点弹框打开 */
export interface OpenStore {
  get: () => string | null;
  set: (elementId: string | null) => void;
  subscribe: (listener: () => void) => () => void;
}

export function createOpenStore(): OpenStore {
  let openId: string | null = null;
  const listeners = new Set<() => void>();
  return {
    get: () => openId,
    set: (elementId) => {
      if (openId === elementId) {
        return;
      }
      openId = elementId;
      listeners.forEach((listener) => listener());
    },
    subscribe: (listener) => {
      listeners.add(listener);
      return () => {
        listeners.delete(listener);
      };
    },
  };
}

interface NodePopoverProps {
  elementId: string;
  store: OpenStore;
  /** 弹框渲染完成后触发：通知画布计算左右展开侧与边界避让 */
  onOpen: () => void;
  children: ReactNode;
}

/**
 * 节点点击弹框外框：挂在 diagram-js overlay（scale: true），随节点移动与缩放；
 * 内部滚轮阻断冒泡避免误缩放画布。
 */
export default function NodePopover({ elementId, store, onOpen, children }: NodePopoverProps) {
  const { t } = useTranslation();
  const openId = useSyncExternalStore(store.subscribe, store.get);
  const open = openId === elementId;
  const boxRef = useRef<HTMLDivElement>(null);

  useLayoutEffect(() => {
    if (open) {
      onOpen();
    }
  }, [open, onOpen]);

  useEffect(() => {
    const box = boxRef.current;
    if (!open || !box) {
      return undefined;
    }
    const stop = (event: WheelEvent) => event.stopPropagation();
    box.addEventListener('wheel', stop, { passive: true });
    return () => box.removeEventListener('wheel', stop);
  }, [open]);

  return (
    <div className={`bpm-panel-anchor${open ? ' is-open' : ''}`}>
      {open && (
        <div className="bpm-panel">
          <div className="bpm-panel__box" ref={boxRef}>
            <button
              type="button"
              className="bpm-panel__close"
              aria-label={t('biz.bpm.closePopover')}
              onClick={() => store.set(null)}
            >
              <CloseOutlined />
            </button>
            {children}
          </div>
        </div>
      )}
    </div>
  );
}

interface NodeDetailContentProps {
  node: DefinitionNode;
  state: NodeState;
  visits: ActivityRow[];
  variablesByScope: Map<number, Record<string, unknown>>;
  onCopied?: () => void;
}

/**
 * 节点弹框正文：上部固定标题（节点名 + 多轮次翻页器 + 状态徽章），
 * 下部滚动呈现 ① 节点基本信息 与 ② 该节点局部变量信息。
 */
export function NodeDetailContent({
  node,
  state,
  visits,
  variablesByScope,
  onCopied,
}: NodeDetailContentProps) {
  const { t } = useTranslation();
  const total = visits.length;
  const [visitIndex, setVisitIndex] = useState(Math.max(0, total - 1));

  useEffect(() => {
    setVisitIndex(Math.max(0, total - 1));
  }, [total]);

  const current: ActivityRow | undefined = visits[Math.min(visitIndex, Math.max(0, total - 1))];
  const displayState: NodeState = current ? mapActivityState(current.state) : state;
  const title = node.name || current?.activityDefinitionName || node.id;
  const scopeVars = current ? variablesByScope.get(current.id) : undefined;
  const varEntries = scopeVars ? Object.entries(scopeVars) : [];

  return (
    <div className="bpm-history">
      <div className="bpm-history__head">
        <div className="bpm-history__title">
          <strong title={title}>{title}</strong>
          {total > 1 && (
            <span className="bpm-stepper" aria-label={t('biz.bpm.visitStepper')}>
              <button
                type="button"
                className="bpm-stepper__btn"
                disabled={visitIndex <= 0}
                aria-label={t('biz.common.prevPage')}
                onClick={() => setVisitIndex((i) => Math.max(0, i - 1))}
              >
                <LeftOutlined />
              </button>
              <span className="bpm-stepper__pos">{visitIndex + 1} / {total}</span>
              <button
                type="button"
                className="bpm-stepper__btn"
                disabled={visitIndex >= total - 1}
                aria-label={t('biz.common.nextPage')}
                onClick={() => setVisitIndex((i) => Math.min(total - 1, i + 1))}
              >
                <RightOutlined />
              </button>
            </span>
          )}
          <span className={`bpm-chip bpm-chip--state is-${displayState}`}>
            {nodeStateLabel(t, displayState)}
          </span>
        </div>
      </div>

      <div className="bpm-pager">
        {total > 1 && (
          <div className="bpm-pager__round">
            {t('biz.bpm.visitRound', { current: visitIndex + 1, total })}
          </div>
        )}

        <section className="bpm-popover-sec">
          <div className="bpm-popover-sec__title">{t('biz.bpm.nodeBasicInfo')}</div>
          {current ? (
            <dl className="bpm-popover-kv">
              <div className="is-full">
                <dt>{t('biz.instance.activityId')}</dt>
                <dd className="is-mono">
                  <span title={String(current.id)}>{current.id}</span>
                  <button
                    type="button"
                    className="bpm-copy-btn"
                    title={t('biz.bpm.copy')}
                    onClick={() => copyText(String(current.id), onCopied)}
                  >
                    <CopyOutlined />
                  </button>
                </dd>
              </div>
              <div>
                <dt>{t('biz.bpm.nodeKey')}</dt>
                <dd className="is-mono">
                  <span title={current.activityDefinitionKey}>{current.activityDefinitionKey}</span>
                  <button
                    type="button"
                    className="bpm-copy-btn"
                    title={t('biz.bpm.copy')}
                    onClick={() => copyText(current.activityDefinitionKey, onCopied)}
                  >
                    <CopyOutlined />
                  </button>
                </dd>
              </div>
              <div>
                <dt>{t('biz.instance.activityType')}</dt>
                <dd>{activityTypeLabel(t, current.activityType)}</dd>
              </div>
              <div>
                <dt>{t('biz.bpm.enterTime')}</dt>
                <dd className="is-num">{time(current.startTime)}</dd>
              </div>
              <div>
                <dt>{t('biz.bpm.leaveTime')}</dt>
                <dd className="is-num">
                  {current.endTime > 0 ? time(current.endTime) : t('biz.bpm.runningNow')}
                </dd>
              </div>
              <div>
                <dt>{t('biz.bpm.duration')}</dt>
                <dd className="is-num">{formatDuration(current.startTime, current.endTime)}</dd>
              </div>
              {current.parentActivityInstanceId > 0 && (
                <div>
                  <dt>{t('biz.bpm.parentActivityId')}</dt>
                  <dd className="is-mono" title={String(current.parentActivityInstanceId)}>
                    <span>{current.parentActivityInstanceId}</span>
                  </dd>
                </div>
              )}
            </dl>
          ) : (
            <dl className="bpm-popover-kv">
              <div className="is-full">
                <dt>{t('biz.bpm.nodeKey')}</dt>
                <dd className="is-mono">{node.id}</dd>
              </div>
              <div>
                <dt>{t('biz.instance.activityType')}</dt>
                <dd>{activityTypeLabel(t, node.type)}</dd>
              </div>
              <div>
                <dt>{t('biz.common.state')}</dt>
                <dd>{nodeStateLabel(t, 'idle')}</dd>
              </div>
            </dl>
          )}
        </section>

        <section className="bpm-popover-sec">
          <div className="bpm-popover-sec__title">
            <span>{t('biz.bpm.nodeVariables')}</span>
            <b>{varEntries.length}</b>
          </div>
          {varEntries.length > 0 ? (
            <ul className="bpm-popover-vars">
              {varEntries.map(([key, value]) => {
                const typeTag = variableValueType(value);
                const formatted = formatVariableValue(value, true);
                const isComplex = typeof value === 'object' && value !== null;
                return (
                  <li key={key} className="bpm-popover-var">
                    <div className="bpm-popover-var__head">
                      <code className="bpm-popover-var__name" title={key}>{key}</code>
                      <span className="bpm-chip bpm-chip--muted">{typeTag}</span>
                      <button
                        type="button"
                        className="bpm-copy-btn"
                        title={t('biz.bpm.copy')}
                        onClick={() => copyText(formatted, onCopied)}
                      >
                        <CopyOutlined />
                      </button>
                    </div>
                    {isComplex ? (
                      <pre className="bpm-popover-var__pre">{formatted}</pre>
                    ) : (
                      <div className="bpm-popover-var__val">{formatted}</div>
                    )}
                  </li>
                );
              })}
            </ul>
          ) : (
            <div className="bpm-popover-empty">
              {current ? t('biz.bpm.noNodeVariables') : t('biz.bpm.notReachedYet')}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
