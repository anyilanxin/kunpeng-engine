/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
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
package com.anyilanxin.kunpeng.client.loadbalancer;

import static org.assertj.core.api.Assertions.assertThat;

import io.grpc.Attributes;
import io.grpc.EquivalentAddressGroup;
import io.grpc.LoadBalancer.PickResult;
import io.grpc.LoadBalancer.PickSubchannelArgs;
import io.grpc.LoadBalancer.Subchannel;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link KunpengSubchannelPicker} P2C selection logic with stub subchannels.
 *
 * @author zxuanhong
 * @since 2026.9.0
 */
class KunpengSubchannelPickerTest {

  @Test
  void emptyReadyListReturnsNoResult() {
    final KunpengSubchannelPicker picker = new KunpengSubchannelPicker(List.of());
    final PickResult result = picker.pickSubchannel(args());
    assertThat(result).isSameAs(PickResult.withNoResult());
  }

  @Test
  void singleReadyAlwaysPicked() {
    final StubSubchannel sub = new StubSubchannel();
    final TrackedSubchannel tracked = new TrackedSubchannel(sub, new GatewayMetrics(), "host1:24108");
    final KunpengSubchannelPicker picker = new KunpengSubchannelPicker(List.of(tracked));
    for (int i = 0; i < 50; i++) {
      final PickResult r = picker.pickSubchannel(args());
      assertThat(r.getSubchannel()).isSameAs(sub);
    }
  }

  @Test
  void p2cBiasesTowardLessLoadedSubchannel() {
    final StubSubchannel light = new StubSubchannel();
    final StubSubchannel heavy = new StubSubchannel();
    final GatewayMetrics lightMetrics = new GatewayMetrics();
    final GatewayMetrics heavyMetrics = new GatewayMetrics();
    // Dynamic-discovery style load: gateway-reported active connections.
    lightMetrics.setActiveConnections(0);
    heavyMetrics.setActiveConnections(20);
    final List<TrackedSubchannel> ready =
        List.of(
            new TrackedSubchannel(light, lightMetrics, "light:24108"),
            new TrackedSubchannel(heavy, heavyMetrics, "heavy:24108"));

    final KunpengSubchannelPicker picker = new KunpengSubchannelPicker(ready);
    final Map<Subchannel, Integer> counts = new HashMap<>();
    for (int i = 0; i < 500; i++) {
      final PickResult r = picker.pickSubchannel(args());
      counts.merge(r.getSubchannel(), 1, Integer::sum);
    }
    // P2C with 2 candidates picks heavy only when both random draws land on it (~25%).
    // Expected ratio is ~3:1, so assert light gets at least 2x heavy's count.
    assertThat(counts.get(light)).isGreaterThan(counts.get(heavy) * 2);
  }

  @Test
  void p2cBiasesTowardLowerLatencyWhenLoadIsEqual() {
    final StubSubchannel fast = new StubSubchannel();
    final StubSubchannel slow = new StubSubchannel();
    final GatewayMetrics fastMetrics = new GatewayMetrics();
    final GatewayMetrics slowMetrics = new GatewayMetrics();
    // Both gateways report zero active connections; latency becomes the tiebreaker.
    for (int i = 0; i < 5; i++) {
      slowMetrics.recordStream(System.nanoTime() - 1_000_000_000L, Status.OK);
    }
    final List<TrackedSubchannel> ready =
        List.of(
            new TrackedSubchannel(fast, fastMetrics, "fast:24108"),
            new TrackedSubchannel(slow, slowMetrics, "slow:24108"));

    final KunpengSubchannelPicker picker = new KunpengSubchannelPicker(ready);
    final Map<Subchannel, Integer> counts = new HashMap<>();
    for (int i = 0; i < 500; i++) {
      final PickResult r = picker.pickSubchannel(args());
      counts.merge(r.getSubchannel(), 1, Integer::sum);
    }
    assertThat(counts.get(fast)).isGreaterThan(counts.get(slow) * 2);
  }

  private static PickSubchannelArgs args() {
    return new PickSubchannelArgs() {
      @Override
      public MethodDescriptor<?, ?> getMethodDescriptor() {
        return null;
      }

      @Override
      public Metadata getHeaders() {
        return new Metadata();
      }

      @Override
      public io.grpc.CallOptions getCallOptions() {
        return io.grpc.CallOptions.DEFAULT;
      }
    };
  }

  /** Minimal Subchannel stub — only getSubchannel() in PickResult needs to return same instance. */
  private static final class StubSubchannel extends Subchannel {
    @Override
    public void shutdown() {}

    @Override
    public void requestConnection() {}

    @Override
    public List<EquivalentAddressGroup> getAllAddresses() {
      return new ArrayList<>();
    }

    @Override
    public Attributes getAttributes() {
      return Attributes.EMPTY;
    }
  }
}
