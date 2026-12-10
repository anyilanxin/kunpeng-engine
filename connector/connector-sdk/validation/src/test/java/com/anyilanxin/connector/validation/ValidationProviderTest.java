/*
 * Copyright Camunda Services GmbH and/or licensed to Camunda Services GmbH
 * Copyright © 2026 anyilanxin zxh (anyilanxin@aliyun.com)
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.anyilanxin.connector.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.catchException;

import com.anyilanxin.connector.api.error.ConnectorInputException;
import com.anyilanxin.connector.api.validation.ValidationProvider;
import com.anyilanxin.connector.validation.impl.DefaultValidationProvider;
import org.junit.jupiter.api.Test;

class ValidationProviderTest {
  private static final ValidationProvider VALIDATION_PROVIDER = new DefaultValidationProvider();

  @Test
  void shouldPassValidationWithValidObject() {
    // given
    User user =
        mockUser(
            "Peter Parker", "peter.parker@marvel.com", "Definitely not a super hero", 18, true);
    // then
    assertThatNoException()
        .isThrownBy(
            // when
            () -> VALIDATION_PROVIDER.validate(user));
  }

  @Test
  void shouldFailValidationWithInvalidObject() {
    // given
    User user =
        mockUser("Green Goblin", "weird", "Definitely not a trustworthy person", 160, false);
    // when
    Exception exception = catchException(() -> VALIDATION_PROVIDER.validate(user));
    // then
    assertThat(exception)
        .isInstanceOf(ConnectorInputException.class)
        .hasMessageContaining(
            "ValidationException: Found constraints violated while validating input:")
        .hasMessageContaining("working:")
        .hasMessageContaining("email:")
        .hasMessageContaining("age:");
  }

  private User mockUser(String name, String email, String aboutMe, int age, boolean working) {
    User user = new User();
    user.setAge(age);
    user.setEmail(email);
    user.setName(name);
    user.setAboutMe(aboutMe);
    user.setWorking(working);
    return user;
  }
}
