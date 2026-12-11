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
package com.anyilanxin.connector.filewatch.subscription;

import java.util.Objects;

/**
 * Data model of an event consumed by inbound Connector (e.g. originating from an external system)
 */
public class WatchServiceSubscriptionEvent {
  private final String directory;
  private final String fileName;
  private final String monitoredEvent;

  public WatchServiceSubscriptionEvent(String monitoredEvent, String directory, String fileName) {
    this.monitoredEvent = monitoredEvent;
    this.directory = directory;
    this.fileName = fileName;
  }

  public String getMonitoredEvent() {
    return monitoredEvent;
  }

  public String getDirectory() {
    return directory;
  }

  public String getFileName() {
    return fileName;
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
    WatchServiceSubscriptionEvent that = (WatchServiceSubscriptionEvent) o;
    return Objects.equals(fileName, that.fileName);
  }

  @Override
  public String toString() {
    return "WatchServiceSubscriptionEvent{"
        + "monitoredEvent='"
        + monitoredEvent
        + '\''
        + "directory='"
        + directory
        + '\''
        + "fileName='"
        + fileName
        + '\''
        + '}';
  }
}
