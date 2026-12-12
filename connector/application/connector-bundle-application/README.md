# Connector Bundle Application

A standalone Spring Boot application that aggregates the [Connector Runtime](../../README.md)
together with **every out-of-the-box connector** of this tree (`connector/connectors/`) in a
single runnable jar: script, REST, e-mail watch and file watch. Run it as one self-contained
process next to the engine when you want all connectors available without picking jars
yourself.

The classpath aggregation is driven by `build.gradle`: every module found under
`connector/connectors/` with a `build.gradle` is added as a dependency, so a newly added
connector joins the bundle automatically.

## Run

Build the executable jar and point it at the engine:

```bash
./gradlew :connector:application:connector-bundle-application:bootJar
java -jar connector/application/connector-bundle-application/build/libs/orcheng-connector-bundle-application-VERSION.jar
```

### Docker

```bash
./gradlew :connector:application:connector-bundle-application:bootJar
docker build -t orcheng-connector-bundle connector/application/connector-bundle-application
```

The image runs `/start.sh`, which launches the jar through the Spring Boot PropertiesLauncher
with `-Dloader.path=/opt/custom/`: mount additional connector jars, secret providers or other
libraries into `/opt/custom/` to extend the bundle without rebuilding the image.

## Configuration

The bundled configuration (`src/main/resources/application.yml`) tunes worker defaults; the
engine endpoint is set at startup:

```yaml
orcheng:
  client:
    grpc-address: http://127.0.0.1:24108
    worker:
      defaults:
        max-jobs-active: 100
        stream-enabled: true
```

An `http://` address opens a plaintext channel, an `https://` address uses TLS (an explicit
`orcheng.client.plaintext` property overrides both). All `orcheng.client.*` options of the
engine client starter apply. The engine's default gRPC endpoint is `127.0.0.1:24108`
(derived from `start-port − port-offset`).

## Endpoints

- `GET /outbound` — lists the registered outbound connectors with their job types
- `/actuator/health` — readiness (`orchengClient`), liveness (`orchengClient`) and startup
  (`startupCheck`) health groups
- `/actuator/prometheus`, `/actuator/metrics`, `/actuator/loggers` — metrics and log inspection

The HTTP port defaults to `8080` (`server.port`).

## License

Use under terms of the [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0)
