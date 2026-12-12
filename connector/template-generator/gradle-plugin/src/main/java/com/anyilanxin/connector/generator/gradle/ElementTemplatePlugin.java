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

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import org.gradle.api.GradleException;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.JavaExec;
import org.gradle.api.tasks.SourceSet;

/**
 * 元素模板生成插件（对外发布形态，插件 id {@code com.anyilanxin.connector.template-generator}）：注册 {@code
 * generateElementTemplates} 任务（JavaExec），对 {@code @ElementTemplate} 注解的连接器 函数类自动生成
 * element-templates JSON。
 *
 * <p>与仓库内 buildSrc 形态（{@code template-generator}，生成器经工程引用解析）的差异仅在 依赖来源：本插件经私有 configuration
 * 解析<b>插件自身的发布坐标</b>（版本在构建期烘焙进 jar 资源）， 其 POM 传递依赖天然带上 generator-core 与 SDK；类路径 = 目标模块 main 源集的
 * output + compileClasspath（连接器类与注解全量可见）+ 该 configuration。
 *
 * <p>任务为显式执行（不挂 build 生命周期）：产物入库为基准，避免每次构建重写源控文件。
 */
public class ElementTemplatePlugin implements Plugin<Project> {

  static final String EXTENSION_NAME = "elementTemplate";
  static final String CONFIGURATION_NAME = "elementTemplateGenerator";
  static final String TASK_NAME = "generateElementTemplates";
  static final String MAIN_CLASS =
      "com.anyilanxin.connector.generator.gradle.ElementTemplateGenerationMain";

  private static final String GENERATOR_GROUP = "com.anyilanxin.orcheng";
  private static final String GENERATOR_ARTIFACT =
      "orcheng-connector-element-template-gradle-plugin";

  @Override
  public void apply(Project project) {
    project.getPluginManager().apply("java");
    ElementTemplateExtension extension =
        project.getExtensions().create(EXTENSION_NAME, ElementTemplateExtension.class);
    extension.getHybrid().convention(false);
    extension.getVersionHistory().convention(false);
    extension.getOutputDir().convention("element-templates");

    project.afterEvaluate(
        project1 -> {
          if (extension.getConnectors().get().isEmpty()) {
            throw new GradleException(
                "elementTemplate.connectors must not be empty when the element template plugin is applied in "
                    + project1.getPath());
          }

          Configuration generator =
              project1
                  .getConfigurations()
                  .create(
                      CONFIGURATION_NAME,
                      configuration -> {
                        configuration.setCanBeConsumed(false);
                        configuration.setCanBeResolved(true);
                        configuration.setDescription(
                            "Generator runtime for the template-generator plugin");
                      });
          generator
              .getDependencies()
              .add(
                  project1
                      .getDependencies()
                      .create(
                          GENERATOR_GROUP + ":" + GENERATOR_ARTIFACT + ":" + generatorVersion()));

          JavaPluginExtension java = project1.getExtensions().getByType(JavaPluginExtension.class);
          SourceSet main = java.getSourceSets().getByName(SourceSet.MAIN_SOURCE_SET_NAME);
          project1
              .getTasks()
              .register(
                  TASK_NAME,
                  JavaExec.class,
                  task -> {
                    task.setGroup("element template");
                    task.setDescription(
                        "Generates element-templates JSON from @ElementTemplate annotated connector classes");
                    task.getMainClass().set(MAIN_CLASS);
                    task.setWorkingDir(project1.getProjectDir());
                    task.classpath(
                        project1.files(main.getOutput(), main.getCompileClasspath(), generator));
                    task.setArgs(buildArgs(extension));
                  });
        });
  }

  private static List<String> buildArgs(ElementTemplateExtension extension) {
    List<String> args = new ArrayList<>();
    args.add("--output");
    args.add(extension.getOutputDir().get());
    for (String connector : extension.getConnectors().get()) {
      args.add("--connector");
      args.add(connector);
    }
    extension
        .getFileNames()
        .get()
        .forEach(
            (templateId, fileName) -> {
              args.add("--file-name");
              args.add(templateId + "=" + fileName);
            });
    extension
        .getFeatures()
        .get()
        .forEach(
            (name, value) -> {
              args.add("--feature");
              args.add(name + "=" + value);
            });
    String versionedDir = extension.getVersionedDir().getOrNull();
    if (versionedDir != null) {
      args.add("--versioned-dir");
      args.add(versionedDir);
    }
    if (extension.getHybrid().get()) {
      args.add("--hybrid");
    }
    if (extension.getVersionHistory().get()) {
      args.add("--version-history");
    }
    return args;
  }

  /** 插件自身版本（构建期经 processResources 注入 jar 内 generator.properties），用于拼生成器坐标。 */
  private static String generatorVersion() {
    Properties properties = new Properties();
    try (InputStream in = ElementTemplatePlugin.class.getResourceAsStream("generator.properties")) {
      if (in == null) {
        throw new GradleException(
            "generator.properties is missing from the element template plugin jar");
      }
      properties.load(in);
    } catch (IOException exception) {
      throw new GradleException(
          "Failed to read generator.properties from the element template plugin jar", exception);
    }
    String version = properties.getProperty("version");
    if (version == null || version.isBlank()) {
      throw new GradleException("generator.properties carries no version");
    }
    return version;
  }
}
