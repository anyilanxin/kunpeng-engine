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
package com.anyilanxin.connector.filewatch;

/** Configuration properties for inbound Connector */
public class FileWatchProperties {

  private String eventToMonitor;
  private String directory;
  private String pollingInterval;

  public String getEventToMonitor() {
    return eventToMonitor;
  }

  public String getDirectory() {
    return directory;
  }

  public String getPollingInterval() {
    return pollingInterval;
  }

  public void setEventToMonitor(String eventToMonitor) {
    this.eventToMonitor = eventToMonitor;
  }

  public void setDirectory(String directory) {
    this.directory = directory;
  }

  public void setPollingInterval(String pollingInterval) {
    this.pollingInterval = pollingInterval;
  }

  @Override
  public String toString() {
    return "FileWatchProperties{"
        + "event to monitor='"
        + eventToMonitor
        + '\''
        + "directory='"
        + directory
        + '\''
        + "polling interval='"
        + pollingInterval
        + '\''
        + '}';
  }
}
