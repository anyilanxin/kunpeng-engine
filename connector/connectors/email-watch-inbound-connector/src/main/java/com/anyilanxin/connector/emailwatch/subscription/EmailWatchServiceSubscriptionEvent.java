/*
 * Copyright camunda-community-hub contributors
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
package com.anyilanxin.connector.emailwatch.subscription;

import java.util.Objects;

/**
 * Data model of an event consumed by inbound Connector (e.g. originating from an external system)
 */
public class EmailWatchServiceSubscriptionEvent {
  private final Object[] from;
  private final Object[] replyTo;
  private final String subject;
  private final Object[] body;

  public EmailWatchServiceSubscriptionEvent(
      Object[] from, Object[] replyTo, String subject, Object[] body) {
    this.from = from;
    this.replyTo = replyTo;
    this.subject = subject;
    this.body = body;
  }

  public Object[] getFrom() {
    return from;
  }

  public Object[] getReplyTo() {
    return replyTo;
  }

  public String getSubject() {
    return subject;
  }

  public Object[] getBody() {
    return body;
  }

  @Override
  public boolean equals(Object o) {
    System.out.println("checking...");
    if (this == o) {
      return true;
    }
    if (o == null || getClass() != o.getClass()) {
      return false;
    }
    EmailWatchServiceSubscriptionEvent that = (EmailWatchServiceSubscriptionEvent) o;
    return Objects.equals(from, that.from);
  }

  @Override
  public String toString() {
    return "EmailWatchServiceSubscriptionEvent{"
        + "from='"
        + from
        + '\''
        + "reply to='"
        + replyTo
        + '\''
        + "subject='"
        + subject
        + '\''
        + "body='"
        + body
        + '\''
        + '}';
  }
}
