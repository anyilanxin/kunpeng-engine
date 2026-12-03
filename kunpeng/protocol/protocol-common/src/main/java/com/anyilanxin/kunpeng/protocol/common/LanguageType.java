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
package com.anyilanxin.kunpeng.protocol.common;

/**
 * 请求语言类型（全链路单一事实源）：客户端 SDK（gRPC 请求头）、REST 端点（HTTP 请求头）、webapp 查询面（前端请求头与查询信封）、 传输帧信封
 * ApiRequest.language 与日志命令元数据 RecordMetadata.language 共用同一取值域。
 *
 * <p>wire 码（{@link #wireCode()}）进 SBE 帧字段（uint8，0 起）；tag（{@link #tag()}）是请求头取值（与 webapp 前端 i18n
 * 语言值一致）。两向解析（{@link #fromWireCode(short)} / {@link #fromTag(String)}）遇非法值直接抛出，不做静默兜底；
 * 未携带语言（缺头/旧段帧）统一以 {@link #UNSET} 表达，消费端按集群兜底语言（ClusterCfg.fallbackLanguage）处理。
 *
 * <p>新增语言 = 枚举加值 + tag 唯一；wire 码只顺延不复用。SBE 帧字段为 uint8，加值无需 schema 演进。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
public enum LanguageType {
  /** 未携带（缺头、旧协议段帧、跨时间边界生成的记录）：消费端走集群兜底语言 */
  UNSET((short) 0, null),

  /** 简体中文 */
  ZH_CN((short) 1, "zh-CN"),

  /** 繁体中文 */
  ZH_TW((short) 2, "zh-TW"),

  /** 英语 */
  EN((short) 3, "en");

  private final short wireCode;
  private final String tag;

  LanguageType(final short wireCode, final String tag) {
    this.wireCode = wireCode;
    this.tag = tag;
  }

  /** SBE 帧字段取值（uint8 wire 码） */
  public short wireCode() {
    return wireCode;
  }

  /** 请求头取值（与 webapp 前端 i18n 语言值一致）；{@link #UNSET} 无头值 */
  public String tag() {
    return tag;
  }

  /**
   * wire 码 → 语言类型。
   *
   * @param wireCode SBE 帧字段值
   * @return 对应语言；0 为 {@link #UNSET}
   * @throws IllegalArgumentException wire 码不在已知取值域（新版本互访需同步升级，不静默降级）
   */
  public static LanguageType fromWireCode(final short wireCode) {
    for (final LanguageType type : values()) {
      if (type.wireCode == wireCode) {
        return type;
      }
    }
    throw new IllegalArgumentException("未知语言 wire 码: " + wireCode);
  }

  /**
   * 请求头值 → 语言类型（值须为精确 tag）。
   *
   * @param tag 请求头携带的语言标识（非空）
   * @return 对应语言
   * @throws IllegalArgumentException 标识不在已知取值域（网关/客户端入口响亮失败，不静默兜底）
   */
  public static LanguageType fromTag(final String tag) {
    if (tag == null || tag.isBlank()) {
      throw new IllegalArgumentException("语言标识为空");
    }
    for (final LanguageType type : values()) {
      if (type.tag != null && type.tag.equals(tag)) {
        return type;
      }
    }
    throw new IllegalArgumentException("未知语言标识: " + tag);
  }
}
