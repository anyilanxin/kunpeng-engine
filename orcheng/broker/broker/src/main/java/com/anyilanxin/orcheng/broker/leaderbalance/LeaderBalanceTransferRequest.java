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
package com.anyilanxin.orcheng.broker.leaderbalance;

import java.nio.charset.StandardCharsets;

/**
 * 协调式 leader 转移请求：目标分区 id 与转移目标成员（必须是该分区现有成员）。
 *
 * <p>wire 编码（手工定长头 + UTF-8）：{@code [4B partitionId][4B member 长度][member 字节]}。
 *
 * @param partitionId 业务分区 id
 * @param targetMember 转移目标成员 id（分区现有成员，成员集合不变式的落点）
 * @author zxuanhong
 * @since 2026.11.0
 */
public record LeaderBalanceTransferRequest(int partitionId, String targetMember) {

  public byte[] encode() {
    final var member = targetMember.getBytes(StandardCharsets.UTF_8);
    final var buffer = new byte[Integer.BYTES + Integer.BYTES + member.length];
    buffer[0] = (byte) (partitionId >> 24);
    buffer[1] = (byte) (partitionId >> 16);
    buffer[2] = (byte) (partitionId >> 8);
    buffer[3] = (byte) partitionId;
    buffer[4] = (byte) (member.length >> 24);
    buffer[5] = (byte) (member.length >> 16);
    buffer[6] = (byte) (member.length >> 8);
    buffer[7] = (byte) member.length;
    System.arraycopy(member, 0, buffer, 8, member.length);
    return buffer;
  }

  public static LeaderBalanceTransferRequest decode(final byte[] bytes) {
    if (bytes == null || bytes.length < 8) {
      throw new IllegalArgumentException("Malformed leader balance transfer request");
    }
    int partitionId = 0;
    for (var i = 0; i < 4; i++) {
      partitionId = (partitionId << 8) | (bytes[i] & 0xFF);
    }
    int memberLength = 0;
    for (var i = 4; i < 8; i++) {
      memberLength = (memberLength << 8) | (bytes[i] & 0xFF);
    }
    if (memberLength < 0 || 8 + memberLength != bytes.length) {
      throw new IllegalArgumentException("Malformed leader balance transfer request");
    }
    return new LeaderBalanceTransferRequest(
        partitionId, new String(bytes, 8, memberLength, StandardCharsets.UTF_8));
  }
}
