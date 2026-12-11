# kunpeng-rest-outbound-connector 更改说明

[English](./CHANGES.md)

本目录的代码来源于 Camunda Connectors 仓库——即上级 `connector/` 树的默认来源；导入来源提交
与全树层面的后续调整（版权头统一、裁剪、Gradle 构建文件、目录更名）见
[../../CHANGES.zh-CN.md](../../CHANGES.zh-CN.md)。本文件只记录本目录内的局部调整：

1. 按本仓 connector-standards 规范重整：目录由 `rest` 更名为 `rest-outbound-connector`（按方向
   后缀命名模块）；实现包由 `io.camunda.connector.http.rest` 迁移至本引擎自己的命名空间
   `com.anyilanxin.kunpeng.connector.rest`；出站入口类移入 `outbound` 方向包并改名
   （`HttpJsonFunction` → `HttpJsonOutboundFunction`，测试类随同）；服务注册随新 FQCN。
   连接器 type、element-template id 与注解取值不变。
2. element-templates 改为本仓 Gradle 插件（`kunpeng.element-template`，任务
   `generateElementTemplates`，启用 hybrid 与版本历史）从 `@ElementTemplate` 注解自动生成；
   `element-templates/http-json-connector.json` 与 `hybrid/http-json-connector-hybrid.json`
   按此再生成，现与当前 http-base 源码一致：新增 `jobTimeout`、移除 `storeResponse`、
   `resultExpression` 提示与默认值及 `retryBackoff` 默认值随当前代码、属性顺序随当前生成器。
   `versioned/` 历史快照未触碰。

3. 连接器树包名前缀统一：实现包由 `com.anyilanxin.kunpeng.connector.rest` 迁至
   `com.anyilanxin.connector.rest`（物理目录、SPI 服务文件名与内容同步）。版权行按上游来源如实：上游带 2017 camunda 行的保留并在其后追加 anyilanxin 行；上游无头的社区
   贡献者文件第一行写 `Copyright camunda-community-hub contributors`（并非 camunda services GmbH
   的代码）；原本无头的文件补完整 Apache 2.0 头。

4. element-template id 与连接器 type 迁移到 `com.anyilanxin.connector` 命名空间：模板 id 现为
   `com.anyilanxin.connector:http-json-v2`（hybrid 变体仍带后缀）、`TYPE` 现为
   `com.anyilanxin.connector:http-json:1`；再生成的模板、versioned 快照与 README 类型表同步。

## 版权与许可注意事项

- 上游项目以 Apache 2.0 协议发布。文件协议头已在原有版权之上追加了 anyilanxin 版权声明，
  请勿修改或删除。
- 新增文件的适用协议以各文件自身的 license header 与版权声明为准。
