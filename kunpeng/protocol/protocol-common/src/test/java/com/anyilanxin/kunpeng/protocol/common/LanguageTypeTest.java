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
package com.anyilanxin.kunpeng.protocol.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** 请求语言枚举解析契约：wire 码/tag 双向解析、非法值响亮失败。 */
class LanguageTypeTest {

  @ParameterizedTest
  @MethodSource("tags")
  void shouldResolveTagRoundTrip(final LanguageType type) {
    if (type == LanguageType.UNSET) {
      assertNull(type.tag());
      return;
    }
    assertEquals(type, LanguageType.fromTag(type.tag()));
  }

  @ParameterizedTest
  @MethodSource("wireCodes")
  void shouldResolveWireCodeRoundTrip(final LanguageType type) {
    assertEquals(type, LanguageType.fromWireCode(type.wireCode()));
  }

  private static Stream<LanguageType> tags() {
    return Stream.of(LanguageType.values());
  }

  private static Stream<Arguments> wireCodes() {
    return Stream.of(Arguments.of(LanguageType.UNSET), Arguments.of(LanguageType.ZH_CN));
  }

  @Test
  void shouldRejectUnknownTag() {
    assertThrows(IllegalArgumentException.class, () -> LanguageType.fromTag("fr-FR"));
  }

  @Test
  void shouldRejectBlankTag() {
    assertThrows(IllegalArgumentException.class, () -> LanguageType.fromTag(" "));
    assertThrows(IllegalArgumentException.class, () -> LanguageType.fromTag(null));
  }

  @Test
  void shouldRejectUnknownWireCode() {
    assertThrows(IllegalArgumentException.class, () -> LanguageType.fromWireCode((short) 99));
  }
}
