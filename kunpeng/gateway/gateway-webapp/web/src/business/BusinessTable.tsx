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
}

/** 业务查询列表通用表格：表格体内滚动 + cursor 分页页脚（上一页/下一页，页码呈现） */
export default function BusinessTable<R extends object>({
  rowKey,
  columns,
  dataSource,
  loading,
  pager,
  emptyText,
  onRowClick,
}: BusinessTableProps<R>) {
  const { t } = useTranslation();
  return (
    <div className="biz-table-region">
      <Table<R>
        className="biz-table"
        rowKey={rowKey}
        columns={columns}
        dataSource={dataSource}
        loading={loading}
        pagination={false}
        scroll={{ y: 420 }}
        locale={{ emptyText }}
        onRow={
          onRowClick
            ? (record) => ({ onClick: () => onRowClick(record), className: 'biz-table__row--clickable' })
            : undefined
        }
        footer={() => (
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
        )}
      />
    </div>
  );
}
