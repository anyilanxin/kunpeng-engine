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
import type { ReactNode } from 'react';
import { Table } from 'antd';
import type { ColumnsType } from 'antd/es/table';
import { useTranslation } from 'react-i18next';
import type { CursorPageState } from './useCursorPage';

interface BusinessTableProps<R> {
  rowKey: string;
  columns: ColumnsType<R>;
  dataSource: R[];
  loading: boolean;
  pager: CursorPageState<R>;
  emptyText: string;
  /** 行点击（详情打开） */
  onRowClick?: (row: R) => void;
  /** 面板顶行（页签/分区选择/筛选条件组，JobWorker 管理页面板顶行同款） */
  top?: ReactNode;
  /** 摘要条粗标签（JobWorker 管理页摘要条同款） */
  summary?: ReactNode;
  /** 摘要条小注（当前分区/页签等上下文） */
  summaryNote?: ReactNode;
}

/** 业务查询列表通用表格：JobWorker 管理页同款面板观感（panel + table-panel 面板家族：顶行筛选、摘要条带
 * 实时快照标、通栏页脚）；表格体吃满页面剩余高度（page--fill flex 链）、体内滚动 + cursor 分页页脚（上一页/下一页） */
export default function BusinessTable<R extends object>({
  rowKey,
  columns,
  dataSource,
  loading,
  pager,
  emptyText,
  onRowClick,
  top,
  summary,
  summaryNote,
}: BusinessTableProps<R>) {
  const { t } = useTranslation();
  return (
    <section className="panel table-panel biz-table-panel">
      {top && <div className="biz-table-panel__top">{top}</div>}
      <div className="biz-table-summary">
        {summary && <span>{summary}</span>}
        {summaryNote && <small>{summaryNote}</small>}
        <span className="snapshot-label">
          <i className="live-dot" />
          {t('biz.common.liveSnapshot')}
        </span>
      </div>
      <Table<R>
        rowKey={rowKey}
        columns={columns}
        dataSource={dataSource}
        loading={loading}
        pagination={false}
        /* y=1 仅触发表头/表体分离（表头吸顶），实际体高由 .page--fill flex 链 CSS 决定（workers 页同款）；x=max-content 让列宽超容器时横向滚动（fixed 列的前提），不超时无感知 */
        scroll={{ x: 'max-content', y: 1 }}
        locale={{ emptyText }}
        onRow={
          onRowClick
            ? (record) => ({ onClick: () => onRowClick(record), className: 'biz-table__row--clickable' })
            : undefined
        }
      />
      <div className="table-panel__footer">
        <span>{t('biz.common.rows', { count: dataSource.length })}</span>
        <div className="biz-table__pager">
          <span className="biz-table__page">
            {t('biz.common.page')} {pager.page}
          </span>
          <a
            className={`biz-table__page-btn ${!pager.hasPrev ? 'biz-table__page-btn--disabled' : ''}`}
            onClick={() => pager.hasPrev && pager.prev()}
          >
            {t('biz.common.prevPage')}
          </a>
          <a
            className={`biz-table__page-btn ${!pager.hasNext ? 'biz-table__page-btn--disabled' : ''}`}
            onClick={() => pager.hasNext && pager.next()}
          >
            {t('biz.common.nextPage')}
          </a>
        </div>
      </div>
    </section>
  );
}
