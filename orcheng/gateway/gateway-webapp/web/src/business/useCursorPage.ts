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
import { useCallback, useEffect, useRef, useState } from 'react';

/** 分页响应（引擎查询信封 data 形状） */
export interface CursorPage<R> {
  rows: R[];
  nextCursor: number | null;
}

interface CursorPageOptions<R, Q> {
  /** 以分页游标构造领域查询（0=首页） */
  build: (after: number) => Q;
  /** 执行查询 */
  fetcher: (query: Q) => Promise<CursorPage<R>>;
  /** 过滤条件签名：变化即回到首页重查（含分区选择） */
  filterKey: string;
  /** 是否允许发请求（分区尚未就绪时传 false，避免发空分区请求） */
  enabled?: boolean;
}

export interface CursorPageState<R> {
  rows: R[];
  loading: boolean;
  error: string | undefined;
  page: number;
  hasPrev: boolean;
  hasNext: boolean;
  next: () => void;
  prev: () => void;
  refresh: () => void;
}

/**
 * cursor 分页状态（纯前向游标 + 页首游标栈实现前进/后退）：rows 为当前页；过滤变化/重置回首页。
 * nextCursor 为空即尾页。
 */
export function useCursorPage<R, Q>(options: CursorPageOptions<R, Q>): CursorPageState<R> {
  const enabled = options.enabled ?? true;
  const [rows, setRows] = useState<R[]>([]);
  const [nextCursor, setNextCursor] = useState<number | null>(null);
  const [error, setError] = useState<string>();
  const [loading, setLoading] = useState(enabled);
  const [page, setPage] = useState(1);
  /** 每页的起始游标栈（栈底恒 0=首页） */
  const cursors = useRef<number[]>([0]);
  const alive = useRef(true);
  const buildRef = useRef(options.build);
  const fetchRef = useRef(options.fetcher);
  buildRef.current = options.build;
  fetchRef.current = options.fetcher;

  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  const load = useCallback(
    async (cursor: number, nextPage: number) => {
      setLoading(true);
      try {
        const result = await fetchRef.current(buildRef.current(cursor));
        if (!alive.current) {
          return;
        }
        setRows(result.rows);
        setNextCursor(result.nextCursor);
        setError(undefined);
        setPage(nextPage);
      } catch (e) {
        if (!alive.current) {
          return;
        }
        setRows([]);
        setNextCursor(null);
        setError(e instanceof Error ? e.message : String(e));
      } finally {
        if (alive.current) {
          setLoading(false);
        }
      }
    },
    [],
  );

  // 过滤签名变化 → 回首页重查
  useEffect(() => {
    cursors.current = [0];
    if (!enabled) {
      setRows([]);
      setNextCursor(null);
      setError(undefined);
      setLoading(false);
      setPage(1);
      return;
    }
    void load(0, 1);
  }, [options.filterKey, enabled, load]);

  const next = useCallback(() => {
    if (!enabled || nextCursor == null) {
      return;
    }
    cursors.current.push(nextCursor);
    void load(nextCursor, page + 1);
  }, [enabled, nextCursor, page, load]);

  const prev = useCallback(() => {
    if (!enabled || cursors.current.length <= 1) {
      return;
    }
    cursors.current.pop();
    void load(cursors.current[cursors.current.length - 1], page - 1);
  }, [enabled, page, load]);

  const refresh = useCallback(() => {
    if (!enabled) {
      return;
    }
    void load(cursors.current[cursors.current.length - 1], page);
  }, [enabled, page, load]);

  return {
    rows,
    loading,
    error,
    page,
    hasPrev: cursors.current.length > 1,
    hasNext: nextCursor != null,
    next,
    prev,
    refresh,
  };
}
