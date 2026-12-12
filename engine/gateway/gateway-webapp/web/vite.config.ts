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
import { defineConfig } from 'vite';
import type { Plugin } from 'vite';
import react from '@vitejs/plugin-react';

// 产物直接落模块 static/webapp（进程内静态挂载 /webapp/**）；hash 路由无服务端 fallback 需要
/** 构建产物协议头：全部 js chunk 与 css 产物头部注入 AGPL 版权声明（index.html 的头随源文件保留） */
function licenseHeaderPlugin(): Plugin {
  return {
    name: 'license-header',
    generateBundle(_, bundle) {
      for (const file of Object.values(bundle)) {
        if (file.type === 'chunk' && file.fileName.endsWith('.js')) {
          file.code = LICENSE_BANNER + '\n' + file.code;
        } else if (file.type === 'asset' && file.fileName.endsWith('.css')) {
          file.source = LICENSE_BANNER + '\n' + String(file.source);
        }
      }
    },
  };
}
const LICENSE_BANNER = `/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */`;

/** 调度中心大集群模拟（DISPATCH_MOCK=1 启用，仅 dev server，不动页面源码）：40 节点 × 120 分区 × 3 副本的
 *  扩容半程态——验证节点列表溢出内滚/右轨长内容。mock 分支 res.end() 后必须 return，
 *  否则请求落到 proxy/404 处理会二次写响应打挂 dev server（技能既有教训） */
function dispatchMockPlugin(): Plugin {
  const member = (i: number) => `broker@node${String(i).padStart(2, '0')}`;
  const buildMeta = (partitions: number, nodeCount: number) => {
    const rows = [];
    for (let p = 1; p <= partitions; p++) {
      const replicas = [0, 13, 27].map((offset, idx) => ({
        memberId: member(((p - 1 + offset * 7) % nodeCount) + 1),
        priority: 3 - idx,
      }));
      rows.push({
        partitionGroup: 'raft-partition',
        partitionId: p,
        targetPriority: 3,
        primaryMemberId: replicas[0].memberId,
        partitionMembers: replicas,
      });
    }
    return rows;
  };
  const dispatchVo = () => {
    const target = buildMeta(120, 40);
    const current = buildMeta(90, 30);
    const landing = target.flatMap((p) =>
      [...p.partitionMembers].sort((a, b) => b.priority - a.priority).map((m) => ({ pid: p.partitionId, member: m.memberId })),
    );
    const now = Date.now();
    const executions = landing.map((slot, i) => ({
      dispatchPlanExecutionId: 1000 + i,
      executionOrder: i,
      state: i < 150 ? 'SUCCEED' : i === 150 ? 'EXECUTED' : 'WAIT',
      memberId: slot.member,
      message: '',
      startTime: now - (360 - i) * 3000,
      endTime: i < 150 ? now - (360 - i) * 2900 : -1,
      dueDate: -1,
      remaining: i < 150 ? -1 : 360 - i,
      planType: 'DISTRIBUTE_PARALLEL',
      executionType: slot.pid <= 90 ? 'BOOTSTRAP' : 'JOIN',
      partitionId: slot.pid,
    }));
    return {
      business: {
        clusterMeta: {
          version: 9,
          replicationFactor: 3,
          currentReplicationFactor: 3,
          currentPartitionCount: 90,
          createTime: now - 86400000,
          updateTime: now - 60000,
          meta: current,
          lastMeta: current.slice(0, 60),
        },
        dispatchPlan: {
          dispatchPlanId: 2251799813685446,
          dispatchPlanType: 'DISTRIBUTE_PARALLEL',
          dispatchState: 'EXECUTING',
          applyPlan: true,
          initialize: false,
          oldPartitionsCount: 90,
          expectPartitionsCount: 120,
          oldReplicationFactor: 3,
          expectReplicationFactor: 3,
          executionPlan: executions,
          meta: target,
          oldMeta: current,
          transferSourceId: [],
        },
      },
      admin: {
        clusterMeta: {
          version: 4,
          replicationFactor: 1,
          currentReplicationFactor: 1,
          currentPartitionCount: 1,
          createTime: now - 86400000,
          updateTime: now - 60000,
          meta: {
            partitionGroup: 'admin-partition',
            partitionId: 1,
            targetPriority: 1,
            primaryMemberId: member(1),
            partitionMembers: [{ memberId: member(1), priority: 1 }],
          },
          lastMeta: {
            partitionGroup: 'admin-partition',
            partitionId: 1,
            targetPriority: 1,
            primaryMemberId: member(1),
            partitionMembers: [{ memberId: member(1), priority: 1 }],
          },
        },
        dispatchPlan: null,
      },
    };
  };
  return {
    name: 'dispatch-mock',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        if (req.url === '/api/v1/webapp/dispatch') {
          res.setHeader('Content-Type', 'application/json');
          res.end(JSON.stringify({ code: 0, success: true, message: 'ok', data: dispatchVo(), timestamp: Date.now() }));
          return;
        }
        if (req.url === '/api/v1/webapp/dispatch/events') {
          res.writeHead(200, { 'Content-Type': 'text/event-stream', 'Cache-Control': 'no-cache', Connection: 'keep-alive' });
          const timer = setInterval(() => res.write(': ping\n\n'), 15000);
          res.on('close', () => clearInterval(timer));
          return;
        }
        next();
      });
    },
  };
}

export default defineConfig({
  base: '/webapp/',
  plugins: [react(), licenseHeaderPlugin(), ...(process.env.DISPATCH_MOCK ? [dispatchMockPlugin()] : [])],
  build: {
    outDir: '../src/main/resources/static/webapp',
    emptyOutDir: true,
    sourcemap: false,
  },
  server: {
    port: 5177,
    proxy: {
      '/api': {
        // 本地联调可用 WEBAPP_API_TARGET 指到其他 broker 实例（默认 2024 用户本地端口）
        target: process.env.WEBAPP_API_TARGET ?? 'http://127.0.0.1:2024',
        changeOrigin: true,
      },
    },
  },
});
