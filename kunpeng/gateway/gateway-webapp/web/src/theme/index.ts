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
import { theme } from 'antd';
import type { ThemeConfig } from 'antd';
import type { ThemeMode } from './ThemeModeContext';

/** 明暗共用的品牌与形状 token（浅色值即历史现值，暗色仅换表面与文字基色） */
const sharedToken = {
  colorPrimary: '#246bfd',
  colorInfo: '#246bfd',
  // success 一并走蓝（2026-12-03 用户定案：#13a57a 绿不好看，健康/在线/SUCCEED 等状态统一蓝）
  colorSuccess: '#246bfd',
  colorWarning: '#ee9b32',
  colorError: '#ef6461',
  borderRadius: 8,
  borderRadiusLG: 10,
  fontFamily: 'Inter, "SF Pro Display", "PingFang SC", "Microsoft YaHei", sans-serif',
};

const lightTheme: ThemeConfig = {
  token: {
    ...sharedToken,
    colorText: '#17233c',
    colorTextSecondary: '#73819b',
    colorBgLayout: '#f3f7fd',
    colorBorderSecondary: '#e8eef7',
    boxShadowTertiary: '0 10px 36px rgba(38, 82, 147, 0.08)',
  },
  components: {
    Button: {
      controlHeight: 38,
      primaryShadow: '0 7px 16px rgba(36, 107, 253, 0.2)',
      fontWeight: 500,
    },
    Card: {
      borderRadiusLG: 10,
      boxShadowTertiary: '0 10px 36px rgba(38, 82, 147, 0.07)',
    },
    Input: {
      controlHeight: 38,
      activeShadow: '0 0 0 3px rgba(36, 107, 253, 0.08)',
    },
    Select: {
      controlHeight: 38,
    },
    Menu: {
      itemHeight: 46,
      itemBorderRadius: 8,
      itemSelectedBg: '#edf3ff',
      itemSelectedColor: '#246bfd',
      itemColor: '#66758f',
      iconSize: 18,
    },
    Table: {
      headerBg: '#f7faff',
      headerColor: '#73819b',
      headerSplitColor: 'transparent',
      rowHoverBg: '#f7faff',
      cellPaddingBlock: 16,
    },
    Tabs: {
      inkBarColor: '#246bfd',
      itemSelectedColor: '#246bfd',
      itemHoverColor: '#246bfd',
      titleFontSize: 14,
    },
    Drawer: {
      borderRadiusLG: 10,
    },
  },
};

/**
 * 暗色对齐 anyi-platform Vue 版（vben default 主题 design-tokens/dark.css）：
 * 中性石板灰面 + antd 蓝主色（hsl(215 100% 55%) = #1a79ff），不再用深蓝面板。
 */
const vueDark = {
  /** colorPrimary hsl(215 100% 55%) */
  primary: '#1a79ff',
  /** foreground 216 16% 93% */
  text: '#eaedf0',
  /** muted-foreground 217 12% 64% */
  textSecondary: '#98a1ae',
  /** background 220 14% 11% */
  layout: '#181b20',
  /** card 220 13% 13% */
  container: '#1d2025',
  /** popover 220 12% 15% */
  elevated: '#22252b',
  /** muted 218 10% 16.5%（次级面/表头） */
  muted: '#26292e',
  /** accent 218 10% 19%（hover 面） */
  hover: '#2c2f35',
  /** border 218 12% 21% */
  border: '#2f343c',
  /** success hsl(144 57% 58%) */
  success: '#57d1a0',
  /** warning hsl(42 84% 61%) */
  warning: '#efbd48',
  /** destructive hsl(359.21 68.47% 56.47%) */
  error: '#dc4644',
} as const;

const darkTheme: ThemeConfig = {
  algorithm: theme.darkAlgorithm,
  token: {
    ...sharedToken,
    colorPrimary: vueDark.primary,
    colorInfo: vueDark.primary,
    colorSuccess: vueDark.primary,
    colorWarning: vueDark.warning,
    colorError: vueDark.error,
    colorText: vueDark.text,
    colorTextSecondary: vueDark.textSecondary,
    colorBgLayout: vueDark.layout,
    // 容器 / 弹层取 Vue 版 card / popover 两档（中性石板，不再深蓝）
    colorBgContainer: vueDark.container,
    colorBgElevated: vueDark.elevated,
    colorBorderSecondary: vueDark.border,
    boxShadowTertiary: '0 10px 36px rgba(0, 0, 0, 0.45)',
  },
  components: {
    Button: {
      controlHeight: 38,
      primaryShadow: '0 7px 16px rgba(26, 121, 255, 0.35)',
      fontWeight: 500,
    },
    Card: {
      borderRadiusLG: 10,
      boxShadowTertiary: '0 10px 36px rgba(0, 0, 0, 0.4)',
    },
    Input: {
      controlHeight: 38,
      activeShadow: '0 0 0 3px rgba(26, 121, 255, 0.25)',
    },
    Select: {
      controlHeight: 38,
    },
    Menu: {
      itemHeight: 46,
      // 圆角 8 跟上游 2026-11-22 的暗色微调；色值用本次 Vue 版暗色套件
      itemBorderRadius: 8,
      itemSelectedBg: 'rgba(26, 121, 255, 0.14)',
      itemSelectedColor: vueDark.primary,
      itemColor: vueDark.textSecondary,
      iconSize: 18,
    },
    Table: {
      colorBgContainer: 'transparent',
      headerBg: vueDark.muted,
      headerColor: vueDark.textSecondary,
      headerSplitColor: 'transparent',
      rowHoverBg: vueDark.hover,
      cellPaddingBlock: 16,
    },
    Tabs: {
      inkBarColor: vueDark.primary,
      itemSelectedColor: vueDark.primary,
      itemHoverColor: vueDark.primary,
      titleFontSize: 14,
    },
    Drawer: {
      borderRadiusLG: 10,
    },
  },
};

/** 按明暗模式构建 AntD 主题：浅色保持历史现值，暗色走 darkAlgorithm + 定制 token */
export function buildTheme(mode: ThemeMode): ThemeConfig {
  return mode === 'dark' ? darkTheme : lightTheme;
}
