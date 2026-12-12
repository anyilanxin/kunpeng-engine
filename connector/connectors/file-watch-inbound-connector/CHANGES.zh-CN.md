# orcheng-file-watch-inbound-connector 更改说明

[English](./CHANGES.md)

本目录的代码来源于 Camunda Community Hub 的 file-watch 入站连接器项目——凡未单独注明来源
的内容均来自该项目；来自其他项目的部分是例外，会在其所在目录单独附来源说明：

- 上游仓库：<https://github.com/camunda-community-hub/camunda-8-inbound-connector-file-watch>
- 导入时的来源提交（含上游最后一次提交）：<https://github.com/camunda-community-hub/camunda-8-inbound-connector-file-watch/commit/e0d4a92ecf0517aee397695593b5d610cfff855f>
- 上游仓库的 fork 存档（用作代码存档）：<https://github.com/zxuanhong/camunda-8-inbound-connector-file-watch/commit/e0d4a92ecf0517aee397695593b5d610cfff855f>

本目录是上级 `connector/` 树默认来源（Camunda Connectors 仓库）之外的例外来源，参见
[../../CHANGES.zh-CN.md](../../CHANGES.zh-CN.md)。

## 为什么 Fork

将项目导入本仓库一方面是为了日常维护管理方便，另一方面是为了适配我们自己的引擎——
按自身需要调整代码、加入自己的文件，而不受上游发布节奏的约束。

## 本仓库的更改

1. 导入时提取上游仓库根目录全部内容至本目录并原样保留（上游为单模块 Maven 工程：
   `pom.xml`、`.idea/` IDE 配置文件、`renovate.json`、`element-templates/`、`img/`、`src/`、
   `LICENSE`、`README.md`）；macOS 的 `.DS_Store` 文件按仓库 `.gitignore` 规则不入库。
2. 导入的 Java 与 JSON 源文件按本仓库 Spotless 配置统一了格式（googleJavaFormat / JSON 格式化，
   仅格式调整、无语义变化）。
3. 导入后的调整（对齐 script-connector 样板）：目录由 `camunda-8-inbound-connector-file-watch`
   更名为 `inbound-connector-file-watch`（去掉 `camunda-8-` 前缀）；裁剪为单模块布局——删除
   `.idea/` IDE 配置文件、`renovate.json`、`pom.xml` 及 `src/test/` 本地联调脚手架（模块无自动
   化测试），保留 `src/main/`、`element-templates/`、`img/`、`LICENSE`、`README.md`。
4. Maven 构建文件替换为按 `pom.xml` 翻译的 Gradle `build.gradle`：内部 `io.camunda.connector` SDK
   映射为本地 `:connector:connector-sdk:core` 工程、版本经本仓库 dependency BOM 解析；仅翻译源码
   实际引用的依赖，上游模板遗留（jackson 系列、connector-validation、Maven 测试栈）不予保留。
5. 源码级 SDK 适配：`MyConnectorExecutable` 中 `InboundConnectorContext` 的关联调用由旧
   `correlate(Object)` 签名迁移为 `correlate(CorrelationRequest)`。
6. 版权头：全部 Java 源文件已补本仓标准 Apache 2.0 头并带 anyilanxin 版权声明。
7. 按本仓 connector-standards 规范重整：目录更名为 `file-watch-inbound-connector`（按方向后缀
   命名模块）；实现包由上游模板遗留的 `io.camunda.connector.inbound.*` 迁移至本引擎自己的命名
   空间 `com.anyilanxin.kunpeng.connector.filewatch.*`；入站入口类移入 `inbound` 方向包并改名
   （`MyConnectorExecutable` → `FileWatchInboundFunction`），支撑类同步改名并移出方向包
   （`FileWatchProperties`、`FileWatchEvent`、`…filewatch.subscription.*`）；服务注册随新
   FQCN。连接器 type 与注解取值不变。

8. 连接器树包名前缀统一：实现包由 `com.anyilanxin.kunpeng.connector.filewatch` 迁至
   `com.anyilanxin.connector.filewatch`（物理目录、SPI 服务文件名与内容同步）。版权行按上游来源如实：上游带 2017 camunda 行的保留并在其后追加 anyilanxin 行；上游无头的社区
   贡献者文件第一行写 `Copyright camunda-community-hub contributors`（并非 camunda services GmbH
   的代码）；原本无头的文件补完整 Apache 2.0 头。

9. 入站 element templates 改为注解生成，不再手写维护：`FileWatchInboundFunction` 补全
   `@ElementTemplate` 注解（start/intermediate 两类元素形态，模板 id
   `com.anyilanxin.connector:watch-service.*`），`FileWatchProperties` 改造为带
   `@TemplateProperty` 的 record 并附 `FileWatchPropertiesWrapper` 包装 record 适配 `inbound.*`
   绑定约定（`bindProperties` 经包装解包）；连接器 type 现为
   `com.anyilanxin.connector:watchserviceinbound:1`；生成模板自动补齐标准的 activation、
   correlation 与输出映射分组。

## 版权与许可注意事项

- 上游项目以 Apache 2.0 协议发布。
- 新增文件的适用协议以各文件自身的 license header 与版权声明为准。
