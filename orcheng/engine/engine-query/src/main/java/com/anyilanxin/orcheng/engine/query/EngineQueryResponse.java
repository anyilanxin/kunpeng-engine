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

/**
 * 引擎查询响应信封（跨进程 JSON 契约，字段名即契约）：成功与失败共用一个形态，错误路径必达—— 请求方永远拿到结构化回包而不是超时。
 *
 * @param success 是否成功
 * @param code 状态码（200 成功；404 查询类型未注册；400 请求非法；500 处理失败）
 * @param message 失败原因（成功固定 "OK"）
 * @param data 领域响应体（成功时为处理器产出，失败为 null）
 * @author zxuanhong
 * @since 2026.9.0
 */
public record EngineQueryResponse(boolean success, int code, String message, Object data) {

  private static final int OK = 200;
  private static final int BAD_REQUEST = 400;
  private static final int NOT_FOUND = 404;
  private static final int ERROR = 500;

  public static EngineQueryResponse ok(final Object data) {
    return new EngineQueryResponse(true, OK, "OK", data);
  }

  public static EngineQueryResponse notFound(final String type) {
    return new EngineQueryResponse(false, NOT_FOUND, "未注册的查询类型: " + type, null);
  }

  public static EngineQueryResponse badRequest(final String message) {
    return new EngineQueryResponse(false, BAD_REQUEST, message, null);
  }

  public static EngineQueryResponse error(final String message) {
    return new EngineQueryResponse(false, ERROR, message, null);
  }
}
