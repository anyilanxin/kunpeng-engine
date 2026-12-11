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

import com.anyilanxin.orcheng.repository.business.BusinessRepository;

/**
 * 引擎查询处理器 SPI（同命令处理器同构的统一封装）：一个查询类型一个处理器，类型名即注册键； 请求体类型由处理器声明，通道在分发前完成反序列化。 新增查询 = 实现本接口 +
 * 构造注入，通道与注册机制零改动。
 *
 * <p>实现纪律：
 *
 * <ul>
 *   <li>process 在目标分区 actor 线程内执行（与引擎写串行），可直接使用传入仓储的复用缓冲——字段提取须在 回调内完成（跨迭代步缓冲覆写）；
 *   <li>纯只读，不写任何列族；前置校验失败抛 {@link IllegalArgumentException}（回包 400），处理失败抛其他异常（回包 500），不做兜底；
 *   <li>请求/响应体为跨进程 JSON 契约（record，字段名即契约），响应不含大字段除非该查询明确需要（如定义详情的 XML）。
 * </ul>
 *
 * @param <Q> 请求体类型（JSON 反序列化目标）
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface QueryProcessor<Q> {

  /**
   * 查询类型名（注册键，取 {@link QueryTypes} 常量）。
   *
   * @return 类型名
   */
  String type();

  /**
   * 请求体类型（信封 payload 反序列化目标）。
   *
   * @return 请求体类型
   */
  Class<Q> requestType();

  /**
   * 处理查询（目标分区 actor 线程内执行）。
   *
   * @param repository 目标分区仓储（读路径，复用缓冲仅在本调用内有效）
   * @param request 反序列化后的请求体
   * @return 领域响应体（JSON 编码进响应信封 data）
   */
  Object process(BusinessRepository repository, Q request);
}
