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
package com.anyilanxin.orcheng.cluster.config;

import static com.anyilanxin.orcheng.protocol.common.ClusterCommonConstant.PARTITION_SOURCE_KEY;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

/**
 * {@link PartitionResourceMeta} 与 {@link BusinessResourceMetaUtils} 的 JSON wire 兼容性测试：
 * 验证存量 raft 持久元数据中的旧键名（sourceId / agentSourceIds）可正常反序列化，且写出仍保持旧键名。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class PartitionResourceMetaTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  @Test
  void shouldDeserializeLegacyJsonKeysIntoRenamedComponents() {
    final String legacyJson = "{\"sourceId\":7,\"agentSourceIds\":[1,2,3]}";

    final PartitionResourceMeta meta =
        BusinessResourceMetaUtils.getResourceMeta(Map.of(PARTITION_SOURCE_KEY, legacyJson));

    assertThat(meta.resourceId()).isEqualTo(7);
    assertThat(meta.proxiedResourceIds()).containsExactlyInAnyOrder(1, 2, 3);
  }

  @Test
  void shouldSerializeUsingLegacyJsonKeysForWireCompatibility() {
    final PartitionResourceMeta meta = new PartitionResourceMeta(9, Set.of(4, 5));

    final String json = MAPPER.writeValueAsString(meta);

    assertThat(json).contains("\"sourceId\":9");
    assertThat(json).contains("\"agentSourceIds\"");
    assertThat(json).doesNotContain("\"resourceId\"");
    assertThat(json).doesNotContain("\"proxiedResourceIds\"");

    final PartitionResourceMeta roundTrip = MAPPER.readValue(json, PartitionResourceMeta.class);
    assertThat(roundTrip).isEqualTo(meta);
  }
}
