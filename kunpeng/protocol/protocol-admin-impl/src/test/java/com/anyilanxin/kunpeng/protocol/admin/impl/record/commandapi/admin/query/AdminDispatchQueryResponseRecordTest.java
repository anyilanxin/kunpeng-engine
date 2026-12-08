/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at https://mozilla.org/MPL/2.0/.
 *
 * Software distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.kunpeng.protocol.admin.impl.record.commandapi.admin.query;

import static org.assertj.core.api.Assertions.assertThat;

import com.anyilanxin.kunpeng.protocol.admin.impl.record.command.resource.NodeOrdinalMetaRecord;
import com.anyilanxin.kunpeng.protocol.admin.record.command.admin.AdminDispatchType;
import org.agrona.concurrent.UnsafeBuffer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 管理面调度查询响应序列化往返：节点序号注册表（NODE_SOURCE_META key3）经真实 write/wrap 编码解码双向验证。
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
@DisplayName("AdminDispatchQueryResponseRecord 序列化往返")
class AdminDispatchQueryResponseRecordTest {

  @Test
  void nodeOrdinalMetaSurvivesFullFrameRoundTrip() {
    final var source = new AdminDispatchQueryResponseRecord();
    source.getDispatchPlan().setDispatchPlanType(AdminDispatchType.CHANGE_REPLICATION);
    final NodeOrdinalMetaRecord meta = source.getNodeOrdinalMeta();
    meta.setVersion(3);
    meta.setMaxNodeOrdinal(7);
    meta.nodeOrdinals().add().setMemberId("broker@node01").setNodeOrdinal(1);
    meta.nodeOrdinals().add().setMemberId("broker@node02").setNodeOrdinal(2);

    final var bytes = new byte[source.getLength()];
    source.write(new UnsafeBuffer(bytes), 0);

    final var decoded = new AdminDispatchQueryResponseRecord();
    decoded.wrap(new UnsafeBuffer(bytes));
    assertThat(decoded.getNodeOrdinalMeta().getVersion()).isEqualTo(3);
    assertThat(decoded.getNodeOrdinalMeta().getMaxNodeOrdinal()).isEqualTo(7);
    assertThat(decoded.getNodeOrdinalMeta().getNodeOrdinals())
        .extracting("memberId", "nodeOrdinal")
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("broker@node01", 1),
            org.assertj.core.groups.Tuple.tuple("broker@node02", 2));
  }

  @Test
  void emptyNodeOrdinalMetaEncodesAndDecodes() {
    final var source = new AdminDispatchQueryResponseRecord();
    source.getDispatchPlan().setDispatchPlanType(AdminDispatchType.CHANGE_REPLICATION);

    final var bytes = new byte[source.getLength()];
    source.write(new UnsafeBuffer(bytes), 0);

    final var decoded = new AdminDispatchQueryResponseRecord();
    decoded.wrap(new UnsafeBuffer(bytes));
    assertThat(decoded.getNodeOrdinalMeta()).isNotNull();
    assertThat(decoded.getNodeOrdinalMeta().getNodeOrdinals()).isEmpty();
  }
}
