# Kunpeng Connectors

This directory hosts the Connector ecosystem of the engine: the SDK for writing connectors, the
runtime that executes them as workers against the engine's gRPC endpoint, the out-of-the-box
connectors, and the element-template generator tooling.

[中文](./README.zh-CN.md)

## Layout

| Directory | Purpose |
|-----------|---------|
| [`connector-sdk/`](connector-sdk) | API and helpers for writing connectors: `core` (annotations, contexts, secret API), `validation` (bean validation wiring), `test` (test harness for connector functions) |
| [`connector-commons/`](connector-commons) | Shared building blocks: `http-base` / `http-client` (HTTP plumbing), `connector-object-mapper`, `connector-utils`, `host-ip-validator(-annotation)`, `connector-test-utils` |
| [`connector-runtime/`](connector-runtime) | The connector runtime: `connector-runtime-core` (framework-free core), `connector-runtime-spring` (Spring wiring), `spring-boot-starter-connectors` (recommended entry point), `connector-runtime-application` (standalone runner), `connector-runtime-bundle` (aggregate artifact), `connector-feel` / `jackson-datatype-feel` (FEEL support) |
| [`connector-bounds/`](connector-bounds) | Out-of-the-box connectors: `script-outbound-connector`, `rest-outbound-connector`, `email-watch-inbound-connector`, `file-watch-inbound-connector` |
| [`element-template-generator/`](element-template-generator) | Element-template tooling: `annotations`, `generator-core`, Maven/Gradle plugins, `http-dsl`, `openapi-parser`, `postman-collections-parser`, `congen-cli`, `validator`, `uniquet` |
| [`connector-runtime-bundle/`](connector-runtime-bundle) | Bundles a chosen set of connectors into one runtime artifact |

## Coordinates

All modules are published under the group `com.anyilanxin.kunpeng` with artifact names prefixed
`kunpeng-connector-` (for example `com.anyilanxin.kunpeng:kunpeng-connector-spring-boot-starter-connectors`).

## Quick start

Run connectors in your Spring Boot application:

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

Connector functions on the classpath are discovered automatically and registered as job workers.
See the [runtime README](connector-runtime/README.md) for configuration, discovery and secrets,
and the [generator README](element-template-generator/README.md) for element-template tooling.

## Provenance & changes

This tree originates from the Camunda Connectors project and was adapted to this engine
(namespace, client, contracts, templates). See [CHANGES.md](CHANGES.md) for the full list of
adjustments.

## License

Use under terms of the [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0)
