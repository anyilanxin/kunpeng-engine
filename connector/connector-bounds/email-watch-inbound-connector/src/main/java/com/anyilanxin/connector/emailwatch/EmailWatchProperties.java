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
package com.anyilanxin.connector.emailwatch;

/** Configuration properties for inbound Connector */
public class EmailWatchProperties {

  private String username;
  private String password;
  private String url;
  private String port;
  private String timeout;
  private String folder;
  private String pollingInterval;

  public String getUsername() {
    return username;
  }

  public String getPassword() {
    return password;
  }

  public String getUrl() {
    return url;
  }

  public String getPort() {
    return port;
  }

  public String getTimeout() {
    return timeout;
  }

  public String getFolder() {
    return folder;
  }

  public String getPollingInterval() {
    return pollingInterval;
  }

  public void setUsername(String username) {
    this.username = username;
  }

  public void setPassword(String password) {
    this.password = password;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public void setPort(String port) {
    this.port = port;
  }

  public void setTimeout(String timeout) {
    this.timeout = timeout;
  }

  public void setFolder(String folder) {
    this.folder = folder;
  }

  public void setPollingInterval(String pollingInterval) {
    this.pollingInterval = pollingInterval;
  }

  @Override
  public String toString() {
    return "EmailWatchProperties{"
        + "username='"
        + username
        + '\''
        + "url='"
        + url
        + '\''
        + "port='"
        + port
        + '\''
        + "timeout='"
        + timeout
        + '\''
        + "folder='"
        + folder
        + '\''
        + "polling interval='"
        + pollingInterval
        + '\''
        + '}';
  }
}
