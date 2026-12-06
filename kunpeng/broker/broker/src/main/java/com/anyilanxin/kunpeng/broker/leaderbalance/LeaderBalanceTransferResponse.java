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
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package com.anyilanxin.kunpeng.broker.leaderbalance;

import java.nio.charset.StandardCharsets;

/**
 * 协调式 leader 转移请求的应答：{@code success=false} 时 {@code detail} 携带拒绝原因（既有准入规则或 转移失败语义，如
 * LAG_TOO_HIGH、他人当选）。
 *
 * <p>wire 编码：{@code [1B success][4B detail 长度][detail 字节]}。
 *
 * @param success 目标成员已被观察到当选为该分区 leader 时为 true
 * @param detail 失败原因或补充说明，成功时可为空
 * @author zxuanhong
 * @since 2026.11.0
 */
public record LeaderBalanceTransferResponse(boolean success, String detail) {

  public byte[] encode() {
    final var detailBytes = detail.getBytes(StandardCharsets.UTF_8);
    final var buffer = new byte[1 + Integer.BYTES + detailBytes.length];
    buffer[0] = success ? (byte) 1 : (byte) 0;
    buffer[1] = (byte) (detailBytes.length >> 24);
    buffer[2] = (byte) (detailBytes.length >> 16);
    buffer[3] = (byte) (detailBytes.length >> 8);
    buffer[4] = (byte) detailBytes.length;
    System.arraycopy(detailBytes, 0, buffer, 5, detailBytes.length);
    return buffer;
  }

  public static LeaderBalanceTransferResponse decode(final byte[] bytes) {
    if (bytes == null || bytes.length < 5) {
      throw new IllegalArgumentException("Malformed leader balance transfer response");
    }
    int detailLength = 0;
    for (var i = 1; i < 5; i++) {
      detailLength = (detailLength << 8) | (bytes[i] & 0xFF);
    }
    if (detailLength < 0 || 5 + detailLength != bytes.length) {
      throw new IllegalArgumentException("Malformed leader balance transfer response");
    }
    return new LeaderBalanceTransferResponse(
        bytes[0] != 0, new String(bytes, 5, detailLength, StandardCharsets.UTF_8));
  }
}
