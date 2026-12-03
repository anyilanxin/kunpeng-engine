/*
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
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
package com.anyilanxin.kunpeng.broker.client.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.anyilanxin.kunpeng.protocol.common.LanguageType;
import com.anyilanxin.kunpeng.protocol.common.api.RequestRecordValue;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

/** 请求语言盖章装饰器契约：resolver 盖章、显式语言不覆盖、UNSET/null 不盖、retry 路径同样生效。 */
class LanguageAwareBrokerClientTest {

  /** 测试用最小 RequestRecordValue（空载体，stamp 只操作 language 字段） */
  private static final class TestValue implements RequestRecordValue {
    @Override
    public void reset() {}

    @Override
    public int getLength() {
      return 0;
    }

    @Override
    public void write(final org.agrona.MutableDirectBuffer buffer, final int offset) {}
  }

  /** 测试用最小 BrokerRequest 载体 */
  private static final class TestRequest extends BrokerRequest<TestValue> {
    private TestRequest() {
      super(2, 9, 1, new TestValue());
    }
  }

  private final BrokerClient delegate = mock(BrokerClient.class);

  @Test
  void shouldStampLanguageFromResolver() {
    final TestRequest request = new TestRequest();
    final LanguageAwareBrokerClient client =
        new LanguageAwareBrokerClient(delegate, () -> LanguageType.ZH_TW);

    client.sendRequest(request);

    assertEquals(LanguageType.ZH_TW, request.language());
    verify(delegate).sendRequest(request);
  }

  @Test
  void shouldNotOverrideExplicitLanguage() {
    final TestRequest request = new TestRequest();
    request.setLanguage(LanguageType.EN);
    final LanguageAwareBrokerClient client =
        new LanguageAwareBrokerClient(delegate, () -> LanguageType.ZH_TW);

    client.sendRequest(request);

    assertEquals(LanguageType.EN, request.language());
  }

  @Test
  void shouldNotStampWhenResolverYieldsUnsetOrNull() {
    final TestRequest request = new TestRequest();
    new LanguageAwareBrokerClient(delegate, () -> null).sendRequest(request);
    assertEquals(LanguageType.UNSET, request.language());

    final TestRequest second = new TestRequest();
    new LanguageAwareBrokerClient(delegate, () -> LanguageType.UNSET).sendRequest(second);
    assertEquals(LanguageType.UNSET, second.language());
  }

  @Test
  void shouldStampOnRetryPath() {
    final TestRequest request = new TestRequest();
    final LanguageAwareBrokerClient client =
        new LanguageAwareBrokerClient(delegate, () -> LanguageType.ZH_CN);

    client.sendRequestWithRetry(request);

    assertEquals(LanguageType.ZH_CN, request.language());
    verify(delegate).sendRequestWithRetry(request);
  }
}
