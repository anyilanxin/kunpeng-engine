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
package com.anyilanxin.connector.test.utils;

import java.io.IOException;
import java.util.Properties;

public class DockerImages {
  private static final Properties PROPERTIES = new Properties();

  static {
    try {
      PROPERTIES.load(
          DockerImages.class.getClassLoader().getResourceAsStream("docker-images.properties"));
    } catch (IOException e) {
      throw new RuntimeException("Failed to load docker images from properties file", e);
    }
  }

  public static String get(String key) {
    return PROPERTIES.getProperty(key);
  }
}
