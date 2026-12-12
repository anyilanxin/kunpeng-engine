# orcheng-script-outbound-connector 更改说明

[English](./CHANGES.md)

本目录的代码来源于 Camunda Community Hub 的 script-connector 项目——凡未单独注明来源的内容均来自
该项目；来自其他项目的部分是例外，会在其所在目录单独附来源说明：

- 上游仓库：<https://github.com/camunda-community-hub/script-connector>
- 导入时的来源提交（含上游最后一次提交）：<https://github.com/camunda-community-hub/script-connector/commit/7acc5cb4ba6c0750f7b366df38f112f30ecf8578>
- 上游仓库的 fork 存档（用作代码存档）：<https://github.com/zxuanhong/script-connector/commit/7acc5cb4ba6c0750f7b366df38f112f30ecf8578>

本目录是上级 `connector/` 树默认来源（Camunda Connectors 仓库）之外的例外来源，参见
[../../CHANGES.zh-CN.md](../../CHANGES.zh-CN.md)。

## 为什么 Fork

将项目导入本仓库一方面是为了日常维护方便，另一方面是为了后续可以自由修改与扩展——
按自身需要调整代码、加入自己的文件，而不受上游发布节奏的约束。

## 本仓库的更改

1. 导入时提取上游仓库根目录全部内容至本目录：上游 Maven 工程结构（根 `pom.xml`、`connector` 与
   `runtime` 两个模块、`.github/` 工作流与社区文件）当时原样保留。
2. 导入后的调整：裁剪为仅保留 `connector` 模块（移除 `runtime` 示例应用、`.github/` 工作流、docker
   与社区文件）并扁平化为单模块布局（`src/`、`element-templates/` 上移至目录根部）；构建文件由
   Maven `pom.xml` 替换为按模块 `pom.xml` 翻译的 Gradle `build.gradle`（内部 `io.camunda.connector`
   构件映射为本地 `project(...)` 引用，版本统一收拢在本仓库 dependency-bom）；全部 `pom.xml` 已删除。
3. 按本仓 connector-standards 规范重整：目录更名为 `script-outbound-connector`（按方向后缀命名
   模块）；实现包由 `io.camunda.community.connector.script` 迁移至本引擎自己的命名空间
   `com.anyilanxin.kunpeng.connector.script`；出站入口类移入 `outbound` 方向包并改名
   （`ScriptConnector` → `ScriptOutboundFunction`、`ScriptConnectorLegacy` →
   `ScriptLegacyOutboundFunction`，服务注册同步）；SPI 服务文件名随新包名。连接器 type、
   element-template id 与注解取值不变。
4. element-templates 改为本仓 Gradle 插件（`kunpeng.element-template`，任务
   `generateElementTemplates`）从 `@ElementTemplate` 注解自动生成；已提交的
   `element-templates/script-connector.json` 按此再生成，现与当前源码一致：新增 `jobTimeout`
   属性、`resultExpression`/`resultVariable` 描述与 `retryBackoff` 默认值（`PT30S`）随当前代码、
   省略空的 `metadata.keywords`。

5. 连接器树包名前缀统一：实现包由 `com.anyilanxin.kunpeng.connector.script` 迁至
   `com.anyilanxin.connector.script`（物理目录、SPI 服务文件名与内容同步）。版权行按上游来源如实：上游带 2017 camunda 行的保留并在其后追加 anyilanxin 行；上游无头的社区
   贡献者文件第一行写 `Copyright camunda-community-hub contributors`（并非 camunda services GmbH
   的代码）；原本无头的文件补完整 Apache 2.0 头。

6. element-template id 与连接器 type 迁移到 `com.anyilanxin.connector` 命名空间：
   `SCRIPT_CONNECTOR_ID` 现为 `com.anyilanxin.connector:script-connector`（type
   `com.anyilanxin.connector:script-connector:1`），生成模板与 `fileNames` 映射同步。

## 版权与许可注意事项

- 上游项目以 Apache 2.0 协议发布。
- 新增文件的适用协议以各文件自身的 license header 与版权声明为准。
