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
package com.anyilanxin.orcheng.protocol.common;

/**
 * 请求语言头契约常量：客户端 SDK、网关 gRPC/REST 端点与 webapp 查询面四方引用同一常量，不写字面量。 头取值为 {@link
 * LanguageType#tag()}（精确匹配，非法值由各入口响亮拒绝）。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public interface LanguageConstant {

  /** 请求语言头名（gRPC metadata 与 HTTP header 同名同值） */
  String X_ORCHENG_LANGUAGE = "x-orcheng-language";
}
