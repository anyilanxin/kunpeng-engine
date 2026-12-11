# Spring Runtime for Camunda 8 Connectors

This module provides a Spring-based implementation for an embedded Connector Runtime on top of the [Connector Runtime Core](../connector-runtime-core) module.

**Note**: the recommended way to run the Connector Runtime in a Spring Boot application is to use the [Spring Boot starter](../spring-boot-starter-connectors).

## Usage

To add the embeddable Connector runtime to your Spring Boot project, add the following dependency to your Spring project:

```xml
<dependency>
  <groupId>com.anyilanxin.kunpeng</groupId>
  <artifactId>kunpeng-connector-runtime-spring</artifactId>
  <version>${version.connectors}</version>
</dependency>
```

## Spring Configuration

The following Spring `@Configuration` classes are available to configure the Connector Runtime:
* [`OutboundConnectorRuntimeConfiguration`](src/main/java/com/anyilanxin/connector/runtime/outbound/OutboundConnectorRuntimeConfiguration.java) - for outbound Connectors

