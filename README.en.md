<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="Ddd4j" width="104"></a>
</p>

<h1 align="center">Ddd4j Boot</h1>

<p align="center">
  <strong>Domain-driven design and CQRS for Spring Boot</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-17-ED8B00" alt="Java 17"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-3.4.13-6DB33F" alt="Spring Boot 3.4.13"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml?query=branch%3Amaster"><img src="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml/badge.svg?branch=master" alt="Verify master"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#versions">Versions</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#samples">Samples</a> ·
  <a href="#docs">Docs</a> ·
  <a href="#contributing">Contributing</a>
</p>

**Ddd4j Boot** wires [Ddd4j](https://github.com/ddd-4-java/ddd4j) repositories, commands and domain events into Spring Boot. Keep your parent POM, data sources and transaction management and choose the web, MyBatis-Plus, authentication and messaging adapters you need.

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="The application defines use cases and transactions. Ddd4j Boot wires adapters to Ddd4j domain contracts.">
</p>

> `master` uses JDK 17 and Spring Boot 3.4.13. The [quickstart](#quickstart) and [order sample](#samples) describe this branch. For new projects, [choose a maintenance branch](#versions). [3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) adds eight commerce apps, durable projections and observability.

<a id="architecture"></a>

## 1. Architecture

In a typical Spring Boot service, an application service loads an aggregate through a repository, invokes its domain methods and saves the changes in the same transaction. Ddd4j Boot manages the Spring lifecycle of repository bindings, command executors and event publishers. The aggregate owns the business rules.

```text
Spring Boot                     Ddd4j Boot
  Repository beans ──────────► RepositoryRegistry
  CommandExecutor beans ─────► CommandBus

HTTP / MQ → Application Service → Aggregate
                │                     │
                ▼                     ▼
            Repository          Domain Event
                │                     │
                ▼                     ▼
             Database          Spring listeners
```

| Layer | Responsibility | Key types |
| :--- | :--- | :--- |
| Application | Defines use cases, aggregate boundaries, authorization and transactions | Application services, aggregates, repository implementations |
| [Ddd4j Boot](ddd4j-boot-core) | Selects adapters by classpath, properties and existing beans, then manages their bindings | `Ddd4jCoreAutoConfiguration`, `Ddd4jRepositoryAutoConfiguration` |
| [Ddd4j](https://github.com/ddd-4-java/ddd4j/tree/feature/2.0.x) | Defines Java domain contracts and provides persistence adapters and the Spring runtime | `AggregateRoot`, `Repository`, `CommandBus`, `DomainEventPublisher` |

### Choosing a programming model

- **Aggregates and repositories.** Let services call aggregates directly. Spring manages transactions and repositories load and save aggregates. This works well when reads and writes share the same tables.
- **Command Query Responsibility Segregation (CQRS).** When writes and query views evolve independently, dispatch commands by type through `CommandBus`. Queries can read the operational tables or a separate projection.
- **Event sourcing.** To rebuild an aggregate from its history, use Ddd4j’s `EventStore` and `EventSourcingRepository`. Conventional repositories and CQRS work independently of event sourcing.

<a id="features"></a>

## 2. Features

- **Repository discovery.** Registration uses the aggregate type in `Repository<M, ID>`. Check type resolution when using proxies or indirect inheritance.
- **Command routing.** Build a default bus from `CommandExecutor` beans. An application-defined `CommandBus` takes precedence.
- **Web integration.** Spring MVC and WebFlux modules can share a classpath. The application type selects the request context, exception handling and interception mechanisms. Javalin and Vert.x have separate adapters.
- **Persistence.** Configure MyBatis-Plus interceptors for pagination, optimistic locking and full-table operation protection.
- **Identity and data access.** Spring Security, Shiro and Sa-Token can supply the current subject. The data scope module obtains application-specific permissions from `DataScopeProvider`.
- **Events and messaging.** Spring handles local events. Choose from 13 messaging adapters for communication between services. The order sample implements its own outbox dispatch.

<a id="versions"></a>

## 3. Compatibility

Select the branch matching your Spring Boot major and minor version. See the [maintenance build matrix](https://github.com/ddd-4-java/ddd4j-boot/blob/3.4.x/config/consistency/ddd4j-boot-build-matrix.tsv) for the exact versions.

| Spring Boot branches | JDK | DDD4J | Maven |
| :--- | :---: | :---: | :---: |
| [2.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.3.x) · [2.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.4.x) · [2.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.5.x) · [2.6.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.6.x) · [2.7.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.7.x) | 8 | 1.0.x | 3 |
| [3.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.0.x) · [3.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.1.x) · [3.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.2.x) · [3.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.3.x) · [3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) · [3.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.5.x) | 17 | 2.0.x | 3 |
| [4.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.0.x) · [4.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.1.x) · [4.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.2.x) | 21 | 3.0.x | 4 |

The [root POM](pom.xml) uses Ddd4j `2.0.x.20260630-SNAPSHOT`. The `master` and `3.4.x` branches share the `3.4.x.20260630-SNAPSHOT` coordinates despite different sources and module sets. Use a separate local Maven repository to test this branch.

<a id="quickstart"></a>

## 4. Quickstart

### 4.1 Import the BOM and core module

In an existing Spring Boot 3.4 application, keep your parent POM and starters. Merge these two sections into `pom.xml`. Maven needs access to matching snapshots under `io.ddd4j.boot`, `io.ddd4j` and `io.github.easy4j`.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.boot</groupId>
      <artifactId>ddd4j-boot-bom</artifactId>
      <version>3.4.x.20260630-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-core</artifactId>
    <version>3.4.x.20260630-SNAPSHOT</version>
  </dependency>
</dependencies>
```

The [BOM](ddd4j-boot-bom/pom.xml) manages a subset of integration modules. On `master`, specify the `ddd4j-boot-core` version explicitly as shown above. The core module brings in `ddd4j-core` and `ddd4j-runtime-spring`.

If Ddd4j and Easy4J resolve but the Boot snapshots are missing, run this from the repository root to install the BOM and core module in your local Maven repository.

```bash
mvn -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

### 4.2 Register a command

Place both types in the same package as your application service and include it in component scanning. The executor declares the command types it handles in `supportedCommands()` and returns `R<T>` from `execute`. Spring discovers the executor at startup.

```java
import io.ddd4j.core.api.R;
import io.ddd4j.core.cqrs.command.Command;
import io.ddd4j.core.cqrs.command.CommandExecutor;
import org.springframework.stereotype.Component;

import java.util.Set;

final class Ping implements Command {
}

@Component
class PingHandler implements CommandExecutor<Ping> {
    @Override
    public Set<Class<? extends Command>> supportedCommands() {
        return Set.of(Ping.class);
    }

    @Override
    public R<String> execute(Ping command) {
        return R.ok("pong");
    }
}
```

Inject `CommandBus` through the service constructor and call `R<String> reply = bus.execute(new Ping());`. Read the result with `reply.getData()` or inspect `getCode()` and `getMsg()` on business failure.

<details>
<summary><strong>Runnable example</strong> · Two files, no database or Docker required</summary>

Create the following files in an empty directory. Use JDK 17 and Maven 3.9.16 with the snapshots above available to Maven.

**`pom.xml`**

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>3.4.13</version>
    <relativePath/>
  </parent>
  <groupId>org.example</groupId>
  <artifactId>boot-demo</artifactId>
  <version>1.0.0</version>

  <dependencyManagement>
    <dependencies>
      <dependency>
        <groupId>io.ddd4j.boot</groupId>
        <artifactId>ddd4j-boot-bom</artifactId>
        <version>3.4.x.20260630-SNAPSHOT</version>
        <type>pom</type>
        <scope>import</scope>
      </dependency>
    </dependencies>
  </dependencyManagement>

  <dependencies>
    <dependency>
      <groupId>org.springframework.boot</groupId>
      <artifactId>spring-boot-starter</artifactId>
    </dependency>
    <dependency>
      <groupId>io.ddd4j.boot</groupId>
      <artifactId>ddd4j-boot-core</artifactId>
      <version>3.4.x.20260630-SNAPSHOT</version>
    </dependency>
  </dependencies>
</project>
```

**`src/main/java/org/example/boot/Demo.java`**

```java
package org.example.boot;

import io.ddd4j.core.api.R;
import io.ddd4j.core.cqrs.command.Command;
import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.cqrs.command.CommandExecutor;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.util.Set;

@SpringBootApplication
public class Demo {
    static final class Ping implements Command {
    }

    @Component
    static class PingHandler implements CommandExecutor<Ping> {
        @Override
        public Set<Class<? extends Command>> supportedCommands() {
            return Set.of(Ping.class);
        }

        @Override
        public R<String> execute(Ping command) {
            return R.ok("pong");
        }
    }

    public static void main(String[] args) {
        try (ConfigurableApplicationContext context = SpringApplication.run(Demo.class, args)) {
            CommandBus bus = context.getBean(CommandBus.class);
            R<String> reply = bus.execute(new Ping());
            LoggerFactory.getLogger(Demo.class).info("Ping -> {}", reply.getData());
        }
    }
}
```

```bash
mvn spring-boot:run
```

The demo logs `Ping -> pong`, closes the Spring context and exits.

</details>

The [repository and command bus configuration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) collects the executors.

<a id="modules"></a>

## 5. Maven modules

The [root project](pom.xml) has 11 top-level modules. Select the JAR that implements the capability you need. For example, use `ddd4j-boot-mq-kafka` for Kafka. Its parent `ddd4j-boot-mq` is an aggregator.

| Module | Role | Includes |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | Consumer BOM | Versions for the Boot integration modules |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | Build dependencies | Ddd4j and third-party dependency management |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | Parent POM | Sample builds, plugins and BOM import |
| [ddd4j-boot-core](ddd4j-boot-core) | Core | Spring context, repositories, commands and domain events |
| [ddd4j-boot-web](ddd4j-boot-web) | Web | Spring MVC, WebFlux, Javalin and Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | Data | Repository adapters, encryption, data permissions, external services and audit logging |
| [ddd4j-boot-auth](ddd4j-boot-auth) | Authentication | Spring Security, Shiro, Sa-Token and licensing |
| [ddd4j-boot-cache](ddd4j-boot-cache) | Cache | Cache properties and `CacheKit` integration |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | Messaging | Configuration, serialization, and messaging adapters |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | Extensions | COLA, Dubbo, Jackson, PF4J, Excel, QR codes and more |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | Samples | Layering, commerce, CQRS, authentication, data sources and messaging |

<details>
<summary>37 framework JARs and the PF4J dependency POM</summary>

```text
ddd4j-boot/
├── ddd4j-boot-core
├── ddd4j-boot-cache
├── ddd4j-boot-web/
│   ├── ddd4j-boot-web-webmvc
│   ├── ddd4j-boot-web-webflux
│   ├── ddd4j-boot-web-javalin
│   └── ddd4j-boot-web-vertx
├── ddd4j-boot-data/
│   ├── ddd4j-boot-data-mybatis
│   ├── ddd4j-boot-data-crypto
│   ├── ddd4j-boot-data-external
│   ├── ddd4j-boot-data-logs
│   └── ddd4j-boot-data-datascope
├── ddd4j-boot-auth/
│   ├── ddd4j-boot-auth-satoken
│   ├── ddd4j-boot-auth-security
│   ├── ddd4j-boot-auth-shiro
│   └── ddd4j-boot-auth-license
├── ddd4j-boot-mq/
│   ├── ddd4j-boot-mq-core
│   ├── ddd4j-boot-mq-activemq
│   ├── ddd4j-boot-mq-disruptor
│   ├── ddd4j-boot-mq-kafka
│   ├── ddd4j-boot-mq-mqtt
│   ├── ddd4j-boot-mq-mqtt-mica
│   ├── ddd4j-boot-mq-nats
│   ├── ddd4j-boot-mq-ons
│   ├── ddd4j-boot-mq-pulsar
│   ├── ddd4j-boot-mq-rabbitmq
│   ├── ddd4j-boot-mq-redis-stream
│   ├── ddd4j-boot-mq-rocketmq
│   ├── ddd4j-boot-mq-sqs
│   └── ddd4j-boot-mq-tdmq
└── ddd4j-boot-extensions/
    ├── ddd4j-boot-extension-akka
    ├── ddd4j-boot-extension-cola
    ├── ddd4j-boot-extension-dubbo
    ├── ddd4j-boot-extension-excel
    ├── ddd4j-boot-extension-qlexpress
    ├── ddd4j-boot-extension-qrcode
    ├── ddd4j-boot-extension-jackson
    ├── ddd4j-boot-extension-monitor
    └── ddd4j-boot-extension-pf4j (POM)
```

</details>

<a id="configuration"></a>

## 6. Auto-configuration

This branch lists candidate configurations in [AutoConfiguration.imports](ddd4j-boot-core/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports). Spring Boot evaluates classpath, application type, properties and bean conditions. The following keys work in `application.yml`.

| Property | Default | Behavior |
| :--- | :--- | :--- |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | Requires a reactive application and WebFlux classes |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope) | `true` | Supply an application-specific `DataScopeProvider` to enforce your access rules |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | Enables messaging configuration. Select an adapter with `ddd4j.mq.broker` |

The application type selects Spring MVC or WebFlux. Authentication adapters match by classpath. Include one adapter or provide your own `SubjectProvider`.

### 6.1 Choose a persistence adapter

| Technology | Maven artifact | Default conditions |
| :--- | :--- | :--- |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | A `DataSource` is available and the application supplies no `MybatisPlusInterceptor` bean |

The [repository registrar](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) inspects generic interfaces on the implementation. Use Spring-managed mappers within the transaction.

<a id="samples"></a>

## 7. Sample applications

This branch contains 25 [sample modules](ddd4j-boot-samples/README.md). The [order sample](ddd4j-boot-samples/ddd4j-boot-sample-order/pom.xml) requires matching `ddd4j-sample-order-application`, `ddd4j-sample-order-jdbc`, `ddd4j-sample-order-kafka` and `ddd4j-sample-order-redis` artifacts. It uses in-memory adapters by default. The `postgres` profile uses PostgreSQL, Redis and Kafka.

- [Order API](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) · [Create and read test](ddd4j-boot-samples/ddd4j-boot-sample-order/src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java)
- [Layered sample](ddd4j-boot-samples/ddd4j-boot-sample-layered) · [Project layouts](docs/guides/project-layout.md) · [All modules](ddd4j-boot-samples/pom.xml)
- [Spring Security](ddd4j-boot-samples/ddd4j-boot-sample-auth-security) · [Shiro](ddd4j-boot-samples/ddd4j-boot-sample-auth-shiro) · [Sa-Token](ddd4j-boot-samples/ddd4j-boot-sample-auth-satoken)

For Spring MVC and WebFlux transactions, projections and authentication, see the [3.4.x catalog guide](https://github.com/ddd-4-java/ddd4j-boot/blob/3.4.x/ddd4j-boot-samples/CATALOG.md).

<a id="build"></a>

## 8. Build and test

This branch ships a [Maven 3.8.1 wrapper](.mvn/wrapper/maven-wrapper.properties). The commands below use Maven 3.9.16 and JDK 17 from the repository root.

| Goal | Command |
| :--- | :--- |
| Core and messaging tests | `mvn -pl :ddd4j-boot-core,:ddd4j-boot-mq-core -am test` |
| Order tests | `mvn -pl :ddd4j-boot-sample-order -am test` |

- **Missing bean.** Start with `--debug` and look up the auto-configuration class in the condition evaluation report. Check dependencies, properties and candidate beans.
- **Unresolved snapshots.** Check Maven access, snapshot versions and the order sample dependencies.

<a id="docs"></a>

## 9. Documentation and community

Most linked guides are in Simplified Chinese.

- **Framework and migration** · [Ddd4j](https://github.com/ddd-4-java/ddd4j) · [3.4.x migration guide](docs/migration-3.4x-2.0x.md)
- **Guides** · [MVC request flow](docs/guides/webmvc-flow.md) · [WebFlux request flow](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- **Concepts** · [DDD mind map](docs/concepts/DDD%20思维导图.md) · [CQRS mind map](docs/concepts/CQRS%20思维导图.md) · [Architecture](docs/concepts/ddd4j-boot.png) · [CQRS overview](docs/concepts/cqrs-overview.png)

<a id="contributing"></a>

### Contributing to Ddd4j Boot

Documentation improvements, reproducible test cases and adapter fixes are welcome. When [filing an issue](https://github.com/ddd-4-java/ddd4j-boot/issues), include the branch, JDK, minimal reproduction and expected behavior. Keep credentials and undisclosed vulnerabilities out of public issues.

Target the appropriate maintenance branch with your pull request and describe the behavior change and tests. For auto-configuration, cover defaults, user-defined beans and context shutdown. See the [project guidelines](AGENTS.md) and [CI workflow](.github/workflows/verify.yml).

### License

The source code is licensed under the [Apache License 2.0](LICENSE). Third-party dependencies retain their own licenses.
