# 元素模板生成指南

本文面向要给 kunpeng 引擎实现连接器的开发者：如何用注解声明连接器、如何在 Maven 或 Gradle
工程里自动生成 element-templates JSON（BPMN 建模侧的连接器配置面板即由该模板驱动）。
引擎内置连接器的模板同样由本机制生成，参考实现见
[script-outbound-connector](../connector/connector-bounds/script-outbound-connector/)。

## 1. 依赖与注解声明

连接器工程需要以下编译依赖（版本以当前发布为准，示例用 `2026.11.1-alpha1`）：

```xml
<dependency>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-element-template-annotations</artifactId>
  <version>2026.11.1-alpha1</version>
</dependency>
<dependency>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-sdk-core</artifactId>
  <version>2026.11.1-alpha1</version>
</dependency>
```

（Gradle 工程对应 `compileOnly` 声明这两个坐标。）

入口函数类声明 `@OutboundConnector`（或入站 `@InboundConnector`）与 `@ElementTemplate`，
输入数据类的字段用 `@TemplateProperty` 描述面板属性：

```java
@OutboundConnector(
    name = "smoke-connector",
    type = "io.smoke:smoke-connector:1",
    inputVariables = {"message"})
@ElementTemplate(
    id = "io.smoke:smoke-connector",
    name = "Smoke Connector",
    version = 1,
    inputDataClass = SmokeInput.class,
    description = "Smoke test connector")
public class SmokeOutboundFunction implements OutboundConnectorFunction {
  @Override
  public Object execute(OutboundConnectorContext context) {
    return context.bindVariables(SmokeInput.class).getMessage();
  }
}

public class SmokeInput {
  @TemplateProperty(
      label = "Message",
      description = "The message to emit",
      group = "message")
  private String message;
  // getter/setter
}
```

注意：模板 `id` 与连接器 `type` 是对外契约——已部署流程定义按它们对齐，变更会破坏既有部署。

## 2. 仓库配置

引擎构件发布在私仓（读取需要账号凭据），公共依赖来自 Maven 中央仓：

```
https://packages.aliyun.com/63581b190e55ca7465986664/maven/release
```

## 3. Gradle 接入

`settings.gradle` 里为插件解析配置仓库（`pluginManagement`），项目仓库常规配置：

```groovy
pluginManagement {
    repositories {
        maven { url 'https://packages.aliyun.com/.../maven/release' } // 凭据经 gradle.properties 或环境注入
        mavenCentral()
    }
}
```

`build.gradle` 应用插件并声明配置：

```groovy
plugins {
    id 'java'
    id 'com.anyilanxin.kunpeng.element-template' version '2026.11.1-alpha1'
}

elementTemplate {
    connectors = ['io.smoke.SmokeOutboundFunction']
    fileNames = ['io.smoke:smoke-connector': 'smoke-connector.json']  // 可选，缺省按模板名推导
    hybrid = true          // 可选：生成 hybrid/ 变体
    versionHistory = true  // 可选：版本变更时快照进 versioned/
}
```

执行生成（显式任务，不挂在日常构建上——模板 JSON 作为源码基线入库）：

```bash
./gradlew generateElementTemplates
```

## 4. Maven 接入

`<build><plugins>` 声明插件并执行 goal（绑定 `process-classes` 阶段，须显式声明
`executions`，插件才会进生命周期）：

```xml
<plugin>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-element-template-maven-plugin</artifactId>
  <version>2026.11.1-alpha1</version>
  <executions>
    <execution>
      <goals>
        <goal>generate-templates</goal>
      </goals>
    </execution>
  </executions>
  <configuration>
    <connectors>
      <connector>
        <connectorClass>io.smoke.SmokeOutboundFunction</connectorClass>
        <files>
          <file>
            <templateId>io.smoke:smoke-connector</templateId>
            <templateFileName>smoke-connector.json</templateFileName>
          </file>
        </files>
      </connector>
    </connectors>
  </configuration>
</plugin>
```

Maven 侧需要在 `settings.xml` 或 `pom.xml` 里配置私仓的 `pluginRepositories` 与凭据。
生成经 `mvn process-classes`（或前缀直调 `mvn kunpeng-connector-element-template:generate-templates`）。

## 5. 生成行为与纪律

- 输出目录默认 `element-templates/`（两侧均可配）；文件名缺省按模板名 kebab 化推导。
- 模板内容完全由注解与输入类推导：改 `@TemplateProperty`/输入类后必须重新生成并提交，
  语义差异（属性增删、默认值变化）建议记录在工程变更说明里。
- `versioned/` 是历史快照目录：仅在 `@ElementTemplate.version` 变化时自动追加当前模板
  的一份快照，不要手工编辑。
- 两种构建工具使用同一生成内核，产物完全一致。
