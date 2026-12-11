/*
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
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.orcheng.engine.query;

import com.anyilanxin.orcheng.cluster.cluster.AtomixCluster;

/**
 * 引擎只读查询统一通道：单一 subject 集群消息应答远端请求（先例：webapp-monitoring-snapshot），请求信封携带 查询类型与目标分区，{@link
 * QueryProcessor} 按类型注册、同命令分发同构——新增查询即新增处理器，通道零改动。
 *
 * <p>实现装配在 broker 进程（数据真身在分区 RocksDB）；消费方（Web 控制台所在网关进程）按目标分区 leader 节点单播。查询不进 raft、不占协议编号；跨进程载荷
 * JSON 编码（字段名即契约）。
 *
 * <p>路由契约：流程定义查询固定路由部署分区，其余查询显式指定分区，不做跨分区聚合。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface EngineQueryService {

  /** 引擎查询统一单播 subject（唯一订阅，处理器按查询类型路由） */
  String SUBJECT = "engine-query";

  /**
   * 注册统一查询 subject 的应答处理器（处理器集合随构造注入，注册后查询即刻可答）。
   *
   * @param atomixCluster 集群通信面
   */
  void register(AtomixCluster atomixCluster);

  /** 摘除统一查询 subject 的应答处理器 */
  void unregister(AtomixCluster atomixCluster);
}
