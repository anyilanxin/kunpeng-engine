/*
 * Copyright © 2026 anyilanxin zxh(anyilanxin@aliyun.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package elementtemplate

import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.JavaExec

/** {@code kunpeng.element-template} 插件扩展：声明模块的模板生成配置。 */
class ElementTemplatePluginExtension {

    /** 连接器函数类 FQCN 列表（必填，非空校验失败即报错） */
    List<String> connectors = []

    /** 模板 id → 文件名映射（可选；缺省按模板名 kebab 化推导文件名） */
    Map<String, String> fileNames = [:]

    /** 生成 hybrid 变体到 element-templates/hybrid/（默认 false） */
    boolean hybrid = false

    /** 版本变更时把当前模板快照进 versioned 目录（默认 false） */
    boolean versionHistory = false

    /** GenerationFeature 开关（可选） */
    Map<String, Boolean> features = [:]

    /** 输出目录（相对模块目录，默认 element-templates） */
    String outputDir = 'element-templates'

    /** versioned 目录（缺省取 <outputDir>/versioned） */
    String versionedDir = null

    /** 生成器运行器工程路径（默认本仓 element-template-generator/gradle-plugin 模块） */
    String generatorProjectPath = ':connector:element-template-generator:gradle-plugin'
}

/**
 * 元素模板生成插件：注册 {@code generateElementTemplates} 任务（JavaExec），对
 * {@code @ElementTemplate} 注解的连接器函数类自动生成 element-templates JSON。
 *
 * <p>类路径 = 模块 main 源集的 compileClasspath + output（连接器类与其注解、传递类型全量可见，
 * 等价并优于上游 maven 插件的 includeDependencies 机制）+ 生成器运行器 configuration。
 * 任务为显式执行（不挂 build 生命周期）：产物入库为基准，避免每次构建重写源控文件。
 */
class ElementTemplatePlugin implements Plugin<Project> {

    static final String MAIN_CLASS = 'com.anyilanxin.connector.generator.gradle.ElementTemplateGenerationMain'
    static final String CONFIGURATION_NAME = 'elementTemplateGenerator'
    static final String TASK_NAME = 'generateElementTemplates'

    @Override
    void apply(Project project) {
        project.pluginManager.apply('java')
        def ext = project.extensions.create('elementTemplate', ElementTemplatePluginExtension)

        project.afterEvaluate {
            if (!ext.connectors) {
                throw new GradleException(
                        "elementTemplate.connectors must not be empty when the kunpeng.element-template plugin is applied in ${project.path}")
            }

            def configuration = project.configurations.create(CONFIGURATION_NAME) {
                canBeConsumed = false
                canBeResolved = true
            }
            project.dependencies.add(CONFIGURATION_NAME, project.project(ext.generatorProjectPath))

            project.tasks.register(TASK_NAME, JavaExec) {
                group = 'element template'
                description = 'Generates element-templates JSON from @ElementTemplate annotated connector classes'
                mainClass = MAIN_CLASS
                workingDir = project.projectDir
                classpath = project.files(
                        project.sourceSets.main.output,
                        project.sourceSets.main.compileClasspath,
                        configuration)
                args = buildArgs(ext)
            }
        }
    }

    private static List<String> buildArgs(ElementTemplatePluginExtension ext) {
        def args = ['--output', ext.outputDir]
        ext.connectors.each { args += ['--connector', it] }
        ext.fileNames.each { id, name -> args += ['--file-name', "${id}=${name}"] }
        ext.features.each { name, value -> args += ['--feature', "${name}=${value}"] }
        if (ext.versionedDir) {
            args += ['--versioned-dir', ext.versionedDir]
        }
        if (ext.hybrid) {
            args += ['--hybrid']
        }
        if (ext.versionHistory) {
            args += ['--version-history']
        }
        args
    }
}
