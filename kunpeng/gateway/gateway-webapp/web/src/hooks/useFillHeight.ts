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

/** 整页撑满视口（workers/monitoring 页同款量法）：量出页头以下可用高度挂到页面根节点，页面自身不滚，滚动只发生在内部区域 */
export function useFillHeight() {
  const pageRef = useRef<HTMLDivElement>(null);
  const [fillHeight, setFillHeight] = useState<number>();
  useEffect(() => {
    const measure = () => {
      const page = pageRef.current;
      if (!page) return;
      const content = document.querySelector('.app-content');
      const footer = document.querySelector('.app-footer') as HTMLElement | null;
      const frame = page.parentElement;
      const contentPadding = content ? parseFloat(getComputedStyle(content).paddingBottom) : 0;
      /* footer 占位只计实高 + 底 margin：marginTop 是 auto（flex 列吃剩余空隙），页面撑满后解析为 0，算进去会把矮内容页量小一截 */
      const footerStyle = footer ? getComputedStyle(footer) : null;
      const footerSpace = footer && footerStyle ? footer.offsetHeight + parseFloat(footerStyle.marginBottom) : 0;
      const frameMargin = frame ? parseFloat(getComputedStyle(frame).marginBottom) : 0;
      setFillHeight(Math.max(420, window.innerHeight - page.getBoundingClientRect().top - contentPadding - footerSpace - frameMargin));
    };
    measure();
    window.addEventListener('resize', measure);
    return () => window.removeEventListener('resize', measure);
  }, []);
  return { pageRef, fillHeight };
}
