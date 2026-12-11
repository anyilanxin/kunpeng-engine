# Connector Runtime

Modules in this directory contain the standard implementation of a **Connector runtime** that
consumes jobs from the engine's gRPC endpoint and dispatches them to Connector functions.

## Runtime modules

The Connector runtime is shipped as 3 artifacts:

* [`connector-runtime-core`](connector-runtime-core): The core runtime classes and utilities,
independent of any framework. This module only provides a basic library that can be used to build
a custom Connector runtime.
* [`connector-runtime-spring`](connector-runtime-spring): The Spring-based runtime implementation.
Built on top of `connector-runtime-core`, this module provides a Spring configuration for an
embedded Connector Runtime.
* [`spring-boot-starter-connectors`](spring-boot-starter-connectors): A Spring Boot starter for
the Connector Runtime. This module provides a Spring Boot autoconfiguration for an embedded
Connector Runtime. It is built on top of `connector-runtime-spring`.
**The Spring Boot starter is the recommended way of using the Connector Runtime in a Spring Boot
application.**

Additional modules:

* [`connector-runtime-application`](connector-runtime-application): A standalone runnable
application that boots the runtime — useful for running connectors as a separate process.
* [`connector-runtime-bundle`](connector-runtime-bundle): Aggregates a chosen set of connectors
into a single runtime artifact.
* [`connector-feel`](connector-feel) and [`jackson-datatype-feel`](jackson-datatype-feel): FEEL
expression evaluation and the matching Jackson datatype used by the runtime.

## Usage

### Run in your Spring Boot project

Add the embeddable Connector runtime to your Spring Boot project:

```xml
<dependency>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-spring-boot-starter-connectors</artifactId>
  <version>${version.kunpeng-connector}</version>
</dependency>
```

### Configuration

The runtime is configured through the engine client configuration (`kunpeng.client.*`) provided by
the client starter that this starter builds on.

Point the client at a local engine installation (default gRPC endpoint):

```yaml
kunpeng:
  client:
    grpc-address: http://127.0.0.1:24108
```

Further client options include `kunpeng.client.plaintext`, `kunpeng.client.tenant-id`,
`kunpeng.client.language`, `kunpeng.client.ca-certificate-path` and
`kunpeng.client.override-authority`.

Worker defaults can be tuned under `kunpeng.client.worker.defaults` (for example
`max-jobs-active`, `stream-enabled`), and job types can be remapped per worker via
`kunpeng.client.worker.override.<original-type>.type` — see the
[starter README](spring-boot-starter-connectors) for details.

## Building Connector runtime bundles

Often, you want to build one application/deployment that not only contains the pure runtime, but
also some connectors themselves.

There are two ways of achieving this:

1. Create a build that depends on this runtime, but also add connectors as dependencies.
2. Add connectors to the classpath of the runtime.

The **first approach** has the clear advantage that the build tool resolves possible dependency
conflicts, for example because two connectors use different versions of Jackson. For example:

```xml
  <dependencies>
    <dependency>
      <groupId>com.anyilanxin.kunpeng</groupId>
      <artifactId>kunpeng-connector-spring-boot-starter-connectors</artifactId>
      <version>${version.kunpeng-connector}</version>
    </dependency>
    <dependency>
      <groupId>com.anyilanxin.kunpeng</groupId>
      <artifactId>kunpeng-rest-outbound-connector</artifactId>
      <version>${version.kunpeng-connector}</version>
    </dependency>
    <dependency>
      <groupId>com.anyilanxin.kunpeng</groupId>
      <artifactId>kunpeng-script-outbound-connector</artifactId>
      <version>${version.kunpeng-connector}</version>
    </dependency>
  </dependencies>
```

We generally recommend preferring this approach.

The **second approach (classpath)** has the advantage that you can assemble a runtime with plain
command-line instructions, without any build tooling:

```bash
java -cp 'kunpeng-connector-runtime-application-VERSION.jar:kunpeng-rest-outbound-connector-VERSION.jar' \
    com.anyilanxin.connector.runtime.app.ConnectorRuntimeApplication
```

Note that you need to use `;` instead of `:` on Windows machines. To minimize the risk of
connectors bringing different versions of the same library, consider shading and relocating
common libraries inside each connector jar.

## Connector discovery

### Automatic Connector Discovery

The runtime picks up outbound connectors available on the classpath automatically unless
[overridden through manual configuration](#manual-discovery). The automatic discovery is based on
the Java ServiceLoader mechanism. It looks for all classes implementing the
`com.anyilanxin.connector.api.outbound.OutboundConnectorFunction` or
`com.anyilanxin.connector.api.inbound.InboundConnectorExecutable` interfaces. For automatic
discovery to work, you need to create a file
`META-INF/services/com.anyilanxin.connector.api.outbound.OutboundConnectorFunction` or
`META-INF/services/com.anyilanxin.connector.api.inbound.InboundConnectorExecutable` in your
connector jar file. This file must contain the fully qualified class name of your connector
class.

It uses the default configuration specified through the `@OutboundConnector` annotation in these
cases.

### Manual Discovery

Use environment variables to configure connectors and their configuration explicitly, without
[auto-discovery](#automatic-connector-discovery):

| Environment variable                          | Purpose                                                       |
|:----------------------------------------------|:--------------------------------------------------------------|
| `CONNECTOR_{NAME}_FUNCTION` (required)        | Function to be registered as job worker with the given `NAME` |
| `CONNECTOR_{NAME}_TYPE` (optional)            | Job type to register for worker with `NAME`                   |
| `CONNECTOR_{NAME}_INPUT_VARIABLES` (optional) | Variables to fetch for worker with `NAME`                     |

Through that configuration you define all job workers to run. Specifying optional values allows
you to override `@OutboundConnector` provided connector configuration.

```bash
CONNECTOR_HTTPJSON_FUNCTION=com.anyilanxin.connector.rest.outbound.HttpJsonOutboundFunction
CONNECTOR_HTTPJSON_TYPE=com.anyilanxin.connector:http-json:1

java -cp 'kunpeng-connector-runtime-application-VERSION.jar:kunpeng-rest-outbound-connector-VERSION.jar' \
    com.anyilanxin.connector.runtime.app.ConnectorRuntimeApplication
```

## Secrets

You can define a custom secret provider by implementing the `SecretProvider` interface
(`com.anyilanxin.connector.api.secret.SecretProvider`). This secret provider is used by the
runtime to resolve secrets. You can also define multiple secret providers.

### Secret Provider Discoverability

You can make your custom secret provider discoverable in 2 ways:

- Using the Java `ServiceLoader` pattern:
    - Add a file `META-INF/services/com.anyilanxin.connector.api.secret.SecretProvider` to the
      classpath
    - The file should contain the fully qualified name of your secret provider class
- By defining your `SecretProvider` as a Spring bean:
    - All Spring beans implementing the `SecretProvider` interface are automatically discovered
      by the runtime
    - Note that if you define a custom secret provider as a Spring bean, other providers defined
      using the `ServiceLoader` pattern will not be discovered

When using the Spring Boot starter, the secret providers are discovered in the following order:

1. Secret providers defined as Spring beans have the highest priority. If they are discovered,
   the `ServiceLoader` pattern is not used.
2. Secret providers defined using the `ServiceLoader` pattern have the second priority.
3. If no secret provider is discovered, the default secret provider is used. It resolves
   secrets from environment variables.

Therefore, a combination of the 2 ways of defining secret providers is **not possible**. If you
want to define multiple secret providers, make sure that all of them are defined using the same
method (e.g. all of them are Spring beans).

### Secret Provider priority

If multiple secret providers are discovered, all of them can be used to resolve secrets. The
default strategy is to use the first secret provider that returns a non-null value for a given
secret name. The order of lookup is non-deterministic.

You can change this behavior by implementing the `SecretProviderAggregator` interface. Define
your custom aggregator as a Spring bean, and it will be used instead of the default one.

### Secrets as environment variables

To inject secrets during connector function execution, export them as environment variables:

```bash
export MY_SECRET='foo'
```

Reference the secret in the request payload prefixed with `secrets.MY_SECRET`.

## License

Use under terms of the [Apache License, Version 2.0](http://www.apache.org/licenses/LICENSE-2.0)
