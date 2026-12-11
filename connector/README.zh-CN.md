# Kunpeng 连接器

本目录承载引擎的连接器生态：编写连接器的 SDK、把连接器作为 worker 挂到引擎 gRPC 接入点执行的运行时、开箱即用的连接器实现，以及 element-template 模板生成工具链。

[English](./README.md)

## 目录结构

| 目录 | 用途 |
|------|------|
| [`connector-sdk/`](connector-sdk) | 编写连接器的 API 与辅助件：`core`（注解、上下文、密钥 API）、`validation`（bean 校验接线）、`test`（连接器函数测试基座） |
| [`connector-commons/`](connector-commons) | 公共构件：`http-base` / `http-client`（HTTP 基础设施）、`connector-object-mapper`、`connector-utils`、`host-ip-validator(-annotation)`、`connector-test-utils` |
| [`connector-runtime/`](connector-runtime) | 连接器运行时：`connector-runtime-core`（无框架核心）、`connector-runtime-spring`（Spring 接线）、`spring-boot-starter-connectors`（推荐接入方式）、`connector-runtime-application`（独立启动器）、`connector-runtime-bundle`（聚合制品）、`connector-feel` / `jackson-datatype-feel`（FEEL 支持） |
| [`connector-bounds/`](connector-bounds) | 开箱连接器：`script-outbound-connector`、`rest-outbound-connector`、`email-watch-inbound-connector`、`file-watch-inbound-connector` |
| [`element-template-generator/`](element-template-generator) | 模板工具链：`annotations`、`generator-core`、Maven/Gradle 双插件、`http-dsl`、`openapi-parser`、`postman-collections-parser`、`congen-cli`、`validator`、`uniquet` |
| [`connector-runtime-bundle/`](connector-runtime-bundle) | 把选定的连接器集合装配为单一运行时制品 |

## 坐标

全部模块以 `com.anyilanxin.kunpeng` 为 group 发布，制品名统一 `kunpeng-connector-` 前缀（如
`com.anyilanxin.kunpeng:kunpeng-connector-spring-boot-starter-connectors`）。

## 快速开始

在你的 Spring Boot 应用中接入连接器运行时：

```xml
<dependency>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-spring-boot-starter-connectors</artifactId>
  <version>${version.kunpeng-connector}</version>
</dependency>
```

```yaml
kunpeng:
  client:
    grpc-address: http://127.0.0.1:24108
```

类路径上的连接器函数会被自动发现并注册为 job worker。配置、发现机制与密钥体系见
[运行时 README](connector-runtime/README.md)，模板工具链见
[生成器 README](element-template-generator/README.md)。

## 来源与变更

本树源自 Camunda Connectors 项目并已按本引擎适配（命名空间、客户端、契约、模板）。
全部调整清单见 [CHANGES.zh-CN.md](CHANGES.zh-CN.md)。

## 许可

依据 [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0) 使用
