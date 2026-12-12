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
package com.anyilanxin.orcheng.configuration.broker.rocksdb;

/**
 * 公共 key 前缀存储（format_version=8 的核心能力）档位（配置面取值）。配置模块不依赖 rocksdbjni，消费侧（rocksdb 模块）映射为 {@code
 * org.rocksdb.OptimizeKeyCommonPrefix}。
 *
 * <p>启用后每个数据块与索引块把其键的公共用户 key 前缀只存一次（而非每个重启点重复存储），缩小块体积、降低 block cache 占用并加速 Seek——键高度前缀化的负载收益最大。
 *
 * @author zxuanhong
 * @since 2026.12.0
 */
public enum KeyCommonPrefixOptimization {
  /** 关闭公共前缀存储（此时 format_version=8 无额外收益） */
  DISABLED,
  /** 仅在索引形态支持快速 seek 时启用——本引擎 kHashSearch + kDataBlockBinaryAndHash 满足该条件（默认） */
  IF_FAST_SEEK,
  /** 无条件启用（不受索引形态约束） */
  ENABLED
}
