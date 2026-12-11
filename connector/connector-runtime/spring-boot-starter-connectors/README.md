# Spring Boot Starter for the Connector Runtime

This module provides a Spring Boot starter for the Connector runtime. The runtime code itself is
provided by the [Connector Runtime Spring](../connector-runtime-spring) module.

The starter builds on the engine client starter: the injected client is a `OrchengClient`, and
all `orcheng.client.*` options apply. For a local engine installation, point the client at the
default gRPC endpoint:

```yaml
orcheng:
  client:
    grpc-address: http://127.0.0.1:24108
```

Refer to the [top-level documentation](../README.md) for the Connector runtime.

## Configuration

The Connector runtime used with this starter can be configured via the following properties:

| Property                                        | Description                                                        | Default |
|-------------------------------------------------|--------------------------------------------------------------------|---------|
| `orcheng.connector.secretprovider.environment.enabled` | Whether the environment-based secret provider is active.    | `true`  |
| `orcheng.connector.secretprovider.discovery.enabled`  | Whether additional secret providers are discovered via `ServiceLoader`. | `true` |

### Overriding Connector Configuration

You can override connector configuration using the engine client's native configuration. This is
useful when you need to customize connector types for specific use cases.

**YAML configuration example:**

```yaml
orcheng:
  client:
    worker:
      override:
        "[com.anyilanxin.connector:http-json:1]":
          type: "com.anyilanxin.eaat:http-json:1"
```

**Properties file example:**

```properties
orcheng.client.worker.override.[com.anyilanxin.connector:http-json:1].type=com.anyilanxin.eaat:http-json:1
```

This configuration intercepts jobs with the original type and remaps them to be handled by a
worker with a different type. In the example above:
- Jobs with type `com.anyilanxin.connector:http-json:1` are intercepted
- They are remapped to be handled by the worker configured for `com.anyilanxin.eaat:http-json:1`
- This enables gradual connector migration without changing BPMN models

For connector registration via environment variables instead of classpath discovery, refer to the
[Manual Discovery section](../README.md#manual-discovery) of the runtime documentation.

## Health endpoints

The starter registers the `orchengClient` and `startupCheck` health indicators. Example grouping
for readiness/liveness/startup probes:

```yaml
management:
  endpoint:
    health:
      group:
        readiness:
          include: orchengClient
        liveness:
          include: orchengClient
        startup:
          include: startupCheck
```
