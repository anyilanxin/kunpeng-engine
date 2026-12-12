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
import { useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';
import { AutoComplete, Avatar, Badge, Button, Drawer, Dropdown, Input, Layout, Menu } from 'antd';
import type { InputRef, MenuProps } from 'antd';
import { useTranslation } from 'react-i18next';
import {
  ApartmentOutlined,
  ApiOutlined,
  AuditOutlined,
  BellOutlined,
  CheckCircleFilled,
  ClusterOutlined,
  ControlOutlined,
  DashboardOutlined,
  DeploymentUnitOutlined,
  DownOutlined,
  GatewayOutlined,
  LineChartOutlined,
  LogoutOutlined,
  MenuFoldOutlined,
  MenuOutlined,
  MenuUnfoldOutlined,
  NodeIndexOutlined,
  PartitionOutlined,
  SearchOutlined,
  ThunderboltOutlined,
  WarningFilled,
} from '@ant-design/icons';
import { Outlet, useLocation, useNavigate } from 'react-router-dom';
import ClusterBrand from '../components/ClusterBrand';
import { LanguageToggle, ThemeToggle } from '../components/PreferenceSwitchers';
import { useBrokers } from '../data/ClusterDataContext';
import { logout } from '../api';
import type { MeInfo } from '../api';
import { getPartitionCells } from '../utils/cluster';

const { Header, Sider, Content } = Layout;

/** 菜单路由表：label 走 i18n（语言切换即时生效），subtitle 维持英文副标（现状设计） */
const ROUTES: { path: string; labelKey: string; subtitle: string }[] = [
  { path: '/', labelKey: 'app.menu.monitoring', subtitle: 'Live cluster metrics' },
  { path: '/overview', labelKey: 'app.menu.dashboard', subtitle: 'Cluster overview' },
  { path: '/nodes', labelKey: 'app.menu.nodes', subtitle: 'Broker nodes' },
  { path: '/partitions', labelKey: 'app.menu.partitions', subtitle: 'Business raft partitions' },
  { path: '/admin-partitions', labelKey: 'app.menu.adminPartitions', subtitle: 'Admin partitions' },
  { path: '/workers', labelKey: 'app.menu.workers', subtitle: 'Job orchestration' },
  { path: '/dispatch-graph', labelKey: 'app.menu.dispatch', subtitle: 'Dispatch graph & replica landing' },
  { path: '/gateways', labelKey: 'app.menu.gateways', subtitle: 'Gateway discovery & load' },
  { path: '/definitions', labelKey: 'app.menu.definitions', subtitle: 'Process definitions & BPMN preview' },
  { path: '/instances', labelKey: 'app.menu.instances', subtitle: 'Process instances & history archive' },
  { path: '/user-tasks', labelKey: 'app.menu.userTasks', subtitle: 'Active user tasks per partition' },
  { path: '/jobs', labelKey: 'app.menu.jobs', subtitle: 'Active jobs per partition' },
];

const MENU_ICONS: Record<string, ReactNode> = {
  '/': <LineChartOutlined />,
  '/overview': <DashboardOutlined />,
  '/nodes': <ClusterOutlined />,
  '/partitions': <PartitionOutlined />,
  '/admin-partitions': <ControlOutlined />,
  '/workers': <ApiOutlined />,
  '/dispatch-graph': <NodeIndexOutlined />,
  '/gateways': <GatewayOutlined />,
  '/definitions': <ApartmentOutlined />,
  '/instances': <DeploymentUnitOutlined />,
  '/user-tasks': <AuditOutlined />,
  '/jobs': <ThunderboltOutlined />,
};

export default function AdminLayout({ user, onLoggedOut }: { user: MeInfo; onLoggedOut: () => void }) {
  const { t } = useTranslation();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const [search, setSearch] = useState('');
  const inputRef = useRef<InputRef>(null);
  const location = useLocation();
  const navigate = useNavigate();
  const brokers = useBrokers();
  const partitions = useMemo(() => getPartitionCells(brokers), [brokers]);
  const logicalPartitions = new Set(partitions.map((item) => `${item.group}-${item.id}`)).size;
  const unhealthy = partitions.filter((item) => item.health !== 'HEALTHY');

  const activeMenuPath = location.pathname.startsWith('/instances/') ? '/instances' : location.pathname;

  const currentRoute = useMemo(() => {
    if (location.pathname.startsWith('/instances/')) {
      return {
        title: t('biz.bpm.detailPageTitle'),
        subtitle: 'Process instance diagram, activities & variables',
      };
    }
    const route = ROUTES.find((item) => item.path === location.pathname) ?? ROUTES[0];
    return { title: t(route.labelKey), subtitle: route.subtitle };
  }, [location.pathname, t]);

  const menuItems = useMemo<NonNullable<MenuProps['items']>>(() => ROUTES.map((route) => ({
    key: route.path,
    icon: MENU_ICONS[route.path],
    label: t(route.labelKey),
  })), [t]);

  /** 页面搜索选项：label 用当前语言，导航查表随语言重建 */
  const searchRoutes = useMemo(() => Object.fromEntries(ROUTES.map((route) => [t(route.labelKey), route.path])), [t]);
  const pageSuffix = t('app.common.pageSuffix');

  useEffect(() => {
    const onKeyDown = (event: KeyboardEvent) => {
      if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
        event.preventDefault();
        inputRef.current?.focus();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, []);

  useEffect(() => setMobileOpen(false), [location.pathname]);

  const searchOptions = useMemo(() => [
    ...ROUTES.map((route) => {
      const label = t(route.labelKey);
      return { value: label, label: `${label} · ${pageSuffix}` };
    }),
    ...brokers.map((broker) => ({ value: broker.memberId, label: `${broker.memberId} · ${broker.address}` })),
  ], [brokers, t, pageSuffix]);

  const navigateFromMenu: MenuProps['onClick'] = ({ key }) => navigate(key);
  const navigation = (
    <Menu
      mode="inline"
      items={menuItems}
      selectedKeys={[activeMenuPath]}
      onClick={navigateFromMenu}
      className="navigation-menu"
    />
  );

  const clusterCard = (
    <div className="sider-cluster-card">
      <div className="mini-topology" aria-hidden="true">
        <span className="mini-topology__line" />
        <i /><i /><i />
      </div>
      <strong>Orcheng Cluster</strong>
      <span><i className="live-dot" /> {unhealthy.length ? t('app.sider.replicasAttention', { count: unhealthy.length }) : t('app.sider.allHealthy')}</span>
      <small>{t('app.sider.stats', { nodes: brokers.length, partitions: logicalPartitions })}</small>
    </div>
  );

  const doLogout = async () => {
    try {
      await logout();
    } finally {
      onLoggedOut();
      /* 2026-12-03 用户要求：重登后回到退出前页面——当前路径（含查询串）放进 state，由 LoginPage 的 from 机制接住 */
      navigate('/login', { replace: true, state: { from: location.pathname + location.search } });
    }
  };

  return (
    <Layout className="app-shell">
      <Sider
        className="desktop-sider"
        theme="light"
        width={236}
        collapsedWidth={82}
        collapsed={collapsed}
        trigger={null}
      >
        <div className="sider-inner">
          <ClusterBrand compact={collapsed} />
          {!collapsed && <div className="sider-section-label">{t('app.menu.console')}</div>}
          {navigation}
          <div className="sider-bottom">
            {!collapsed && clusterCard}
            <button className="collapse-button" onClick={() => setCollapsed((value) => !value)} aria-label={collapsed ? t('app.menu.expandNav') : t('app.menu.collapseNav')}>
              {collapsed ? <MenuUnfoldOutlined /> : <MenuFoldOutlined />}
              {!collapsed && <span>{t('app.menu.collapseNav')}</span>}
            </button>
          </div>
        </div>
      </Sider>

      <Drawer
        className="mobile-navigation"
        placement="left"
        size={278}
        open={mobileOpen}
        onClose={() => setMobileOpen(false)}
        closable={false}
        styles={{ body: { padding: 0 } }}
      >
        <div className="mobile-navigation__inner">
          <ClusterBrand />
          <div className="sider-section-label">{t('app.menu.console')}</div>
          {navigation}
          {clusterCard}
        </div>
      </Drawer>

      <Layout className="main-layout">
        <Header className="app-header">
          <div className="app-header__title">
            <Button className="mobile-menu-button" type="text" icon={<MenuOutlined />} onClick={() => setMobileOpen(true)} aria-label={t('app.menu.openNav')} />
            <div>
              <strong>{currentRoute.title}</strong>
              <span>{currentRoute.subtitle}</span>
            </div>
          </div>
          <div className="app-header__actions">
            <AutoComplete
              className="global-search"
              value={search}
              options={searchOptions}
              onChange={setSearch}
              filterOption={(input, option) => String(option?.label ?? '').toLowerCase().includes(input.toLowerCase())}
              onSelect={(value) => {
                navigate(searchRoutes[value] ?? `/nodes?keyword=${encodeURIComponent(value)}`);
                setSearch('');
              }}
            >
              <Input ref={inputRef} prefix={<SearchOutlined />} suffix={<kbd>⌘ K</kbd>} placeholder={t('app.header.searchPlaceholder')} variant="filled" aria-label={t('app.header.searchAria')} />
            </AutoComplete>
            <div className="header-cluster-status"><i className="live-dot" /><span>{t('app.header.cluster')}</span><b>{unhealthy.length ? t('app.header.attention') : t('app.header.running')}</b></div>
            <Dropdown
              trigger={['click']}
              placement="bottomRight"
              dropdownRender={() => (
                <div className="notification-popover">
                  <div className="notification-popover__header"><strong>{t('app.header.notificationCenter')}</strong><span>{unhealthy.length ? t('app.header.unreadCount', { count: unhealthy.length }) : t('app.header.noUnread')}</span></div>
                  {unhealthy.length === 0 && (
                    <div className="notification-item"><span className="notification-item__icon success"><CheckCircleFilled /></span><div><strong>{t('app.header.clusterHealthy')}</strong><p>{t('app.header.allPartitionsHealthy')}</p><small>{t('app.header.justNow')}</small></div></div>
                  )}
                  {unhealthy.slice(0, 4).map((item) => (
                    <div className="notification-item" key={`${item.group}-${item.id}-${item.broker.memberId}`}>
                      <span className="notification-item__icon warning"><WarningFilled /></span>
                      <div><strong>{t('app.header.partitionHealthTitle')}</strong><p>{t('app.header.partitionHealthBody', { member: item.broker.memberId, partition: `${item.group}-${item.id}` })}</p><small>{t('app.header.seeMatrix')}</small></div>
                    </div>
                  ))}
                  <button onClick={() => navigate('/partitions')}>{t('app.header.viewClusterStatus')} <span>→</span></button>
                </div>
              )}
            >
              <Badge count={unhealthy.length} size="small" offset={[-3, 4]}><Button className="header-icon-button" type="text" icon={<BellOutlined />} aria-label={t('app.header.notifications')} /></Badge>
            </Dropdown>
            <ThemeToggle />
            <LanguageToggle />
            <span className="header-divider" />
            <Dropdown menu={{ items: [
              { key: 'logout', icon: <LogoutOutlined />, label: t('app.header.logout') },
            ], onClick: ({ key }) => {
              if (key === 'logout') {
                void doLogout();
              }
            } }} placement="bottomRight">
              <button className="admin-profile"><Avatar size={36} className="admin-avatar">{user.username.charAt(0).toUpperCase()}</Avatar><span><strong>{user.username}</strong><small>{user.roles[0] ?? t('app.header.fallbackRole')}</small></span><DownOutlined /></button>
            </Dropdown>
          </div>
        </Header>
        <Content className="app-content">
          <div className="route-frame" key={location.pathname}><Outlet /></div>
        </Content>
        {/* 2026-12-03 footer 移出 app-content（flex:1 拉伸容器）：margin-top:auto 在拉伸容器里与视口缩放形成
            连续解空间（壳高钉旧值不回收、出现整页多余滚动条）；在 main-layout（高度仅由 min-height 决定）里贴底确定 */}
        <footer className="app-footer">
          <span>ORCHENG CLUSTER CONSOLE</span>
          {user.filingInfo && <span>{user.filingInfo}</span>}
          <span>{t('app.footer.tagline')}</span>
        </footer>
      </Layout>
    </Layout>
  );
}
