/*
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
package com.anyilanxin.connector.generator.gradle;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;

/** {@code elementTemplate} 扩展：声明模块的模板生成配置（managed interface，DSL 物化）。 */
public interface ElementTemplateExtension {

  /** 连接器函数类 FQCN 列表（必填；为空时插件在配置期报错） */
  ListProperty<String> getConnectors();

  /** 模板 id → 文件名映射（可选；缺省按模板名 kebab 化推导文件名） */
  MapProperty<String, String> getFileNames();

  /** 生成 hybrid 变体到 {@code <outputDir>/hybrid/}（默认 false） */
  Property<Boolean> getHybrid();

  /** 版本变更时把当前模板快照进 versioned 目录（默认 false） */
  Property<Boolean> getVersionHistory();

  /** GenerationFeature 开关（可选） */
  MapProperty<String, Boolean> getFeatures();

  /** 输出目录（相对项目目录，默认 {@code element-templates}） */
  Property<String> getOutputDir();

  /** versioned 目录（缺省取 {@code <outputDir>/versioned}） */
  Property<String> getVersionedDir();
}
