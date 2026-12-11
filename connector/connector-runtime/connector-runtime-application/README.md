# Connector Runtime Application

A standalone Spring Boot application that boots the [Connector Runtime](../README.md). Use it to
run connectors as a self-contained process next to the engine, or as the skeleton for your own
runtime bundle.

## Run

The application ships with no connectors on the classpath — add the connector jars you want to
run as dependencies, or launch it with connector jars on the classpath:

```bash
java -cp 'kunpeng-connector-runtime-application-VERSION.jar:kunpeng-rest-outbound-connector-VERSION.jar' \
    com.anyilanxin.connector.runtime.app.ConnectorRuntimeApplication
```

Note that you need to use `;` instead of `:` on Windows machines. Alternatively, register
connectors manually via `CONNECTOR_{NAME}_*` environment variables (see
[Manual Discovery](../README.md#manual-discovery)).

## Configuration

The bundled configuration (`src/main/resources/application.yml`) points at a local engine
installation and tunes worker defaults:

```yaml
kunpeng:
  client:
    grpc-address: http://127.0.0.1:24108
    worker:
      defaults:
        max-jobs-active: 100
        stream-enabled: true
```

All `kunpeng.client.*` options of the engine client starter apply. The engine's default gRPC
endpoint is `127.0.0.1:24108` (derived from `start-port − port-offset`).

## Endpoints

- `GET /outbound` — lists the registered outbound connectors with their job types
- `/actuator/health` — readiness (`kunpengClient`), liveness (`kunpengClient`) and startup
  (`startupCheck`) health groups
- `/actuator/prometheus`, `/actuator/metrics`, `/actuator/loggers` — metrics and log inspection

The HTTP port defaults to `8080` (`server.port`).

## License

Use under terms of the [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0)
