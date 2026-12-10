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

## 版权与许可注意事项

- 上游项目以 Apache 2.0 协议发布。文件协议头已在原有版权之上追加了 anyilanxin 版权声明，
  请勿修改或删除。
- 新增文件的适用协议以各文件自身的 license header 与版权声明为准。
