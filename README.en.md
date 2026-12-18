<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="Ddd4j" width="104"></a>
</p>

<h1 align="center">Ddd4j Boot</h1>

<p align="center">
  <strong>Domain-driven design and CQRS for Spring Boot</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-8-ED8B00" alt="Java 8"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F" alt="Spring Boot 2.7.18"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml?query=branch%3A2.7.x"><img src="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml/badge.svg?branch=2.7.x" alt="Verify 2.7.x"></a>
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

**Ddd4j Boot** integrates [Ddd4j](https://github.com/ddd-4-java/ddd4j) aggregates, repositories and domain events with Spring Boot. Keep your existing Spring Boot parent, data sources and transaction management. Start with one domain module and add command dispatch, read models or reliable messaging as your application grows.

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="The application defines use cases and transactions. Ddd4j Boot wires adapters to Ddd4j domain contracts.">
</p>

> Branch **`2.7.x`** targets **JDK 8** and **Spring Boot 2.7.18**. [Import the BOM](#quickstart) in an existing service or explore the [sample applications](#samples). See the [compatibility matrix](#versions) for other versions.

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
| [Ddd4j](https://github.com/ddd-4-java/ddd4j/tree/feature/1.0.x) | Defines Java domain contracts and provides persistence adapters and the Spring runtime | `AggregateRoot`, `Repository`, `CommandBus`, `DomainEventPublisher` |

### Choosing a programming model

- **Aggregates and repositories.** Let services call aggregates directly. Spring manages transactions and repositories load and save aggregates. This works well when reads and writes share the same tables.
- **Command Query Responsibility Segregation (CQRS).** When writes and query views evolve independently, dispatch commands by type through `CommandBus`. Queries can read the operational tables or a separate projection.
- **Event sourcing.** To rebuild an aggregate from its history, use Ddd4j’s `EventStore` and `EventSourcingRepository`. Conventional repositories and CQRS work independently of event sourcing. The catalog sample builds its projection from business tables.

<a id="features"></a>

## 2. Features

- **Repository discovery.** Infer the aggregate type from `Repository<M, ID>`, preserve the Spring transaction proxy and release the binding when the application context closes.
- **Command routing.** Build a default bus from `CommandExecutor` beans. An application-defined `CommandBus` takes precedence.
- **Web integration.** Spring MVC and WebFlux modules can share a classpath. The application type selects the request context, exception handling and interception mechanisms. Javalin and Vert.x have separate adapters.
- **Persistence.** Native MyBatis, MyBatis-Plus, JPA and R2DBC integrations use your existing data source or connection factory.
- **Identity and data access.** Spring Security, Shiro and Sa-Token can supply the current subject. The data scope module obtains application-specific permissions from `DataScopeProvider`.
- **Events and messaging.** Publish in-process domain events through Spring. Choose from 13 messaging adapters and opt into a JPA outbox and inbox for reliable delivery.
- **Observability.** Propagate trace context through MDC, TTL and outbound W3C headers. Record projection event counts, duration and errors with Micrometer or OpenTelemetry.

<a id="versions"></a>

## 3. Compatibility

Select the branch matching your Spring Boot major and minor version. Use the Maven Wrapper from that branch. The [build matrix](config/consistency/ddd4j-boot-build-matrix.tsv) lists exact versions.

| Spring Boot branches | JDK | DDD4J | Maven |
| :--- | :---: | :---: | :---: |
| [2.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.3.x) · [2.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.4.x) · [2.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.5.x) · [2.6.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.6.x) · [2.7.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.7.x) | 8 | 1.0.x | 3 |
| [3.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.0.x) · [3.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.1.x) · [3.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.2.x) · [3.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.3.x) · [3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) · [3.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.5.x) | 17 | 2.0.x | 3 |
| [4.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.0.x) · [4.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.1.x) · [4.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.2.x) | 21 | 3.0.x | 4 |

The [root POM](pom.xml) pins Spring Framework `5.3.39`, Ddd4j `1.0.x.20260630-SNAPSHOT` and Ddd4j Boot `2.7.x.20260630-SNAPSHOT`. The Ddd4j artifacts are development snapshots. Review the [JDK 8 to 17 migration](docs/migration/jdk8-to-jdk17.md) and [release requirements](docs/production-verification.md) before upgrading.

<a id="quickstart"></a>

## 4. Quickstart

### 4.1 Import the BOM and core module

In an existing Spring Boot 2.7 application, keep your parent POM and starters. Merge these two sections into `pom.xml`. Maven needs access to matching snapshots under `io.ddd4j.boot`, `io.ddd4j` and `io.github.easy4j`.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.boot</groupId>
      <artifactId>ddd4j-boot-bom</artifactId>
      <version>2.7.x.20260630-SNAPSHOT</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-core</artifactId>
  </dependency>
</dependencies>
```

The [BOM](ddd4j-boot-bom/pom.xml) manages versions. `ddd4j-boot-core` brings in `ddd4j-core` and `ddd4j-runtime-spring` and configures repositories, the command bus and domain events. Add `ddd4j-boot-web-webmvc` for Spring MVC or `ddd4j-boot-web-webflux` for a reactive application. Keep your existing web starter.

If Ddd4j and Easy4J resolve but the Boot snapshots are missing, run this from the repository root to install the BOM and core module in your local Maven repository.

```bash
./mvnw -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

### 4.2 Register a command

Place both types in the same package as your application service and include it in component scanning. The executor declares the command types it handles in `supportedCommands()` and returns `R<T>` from `execute`. Spring discovers the executor at startup.

```java
import io.ddd4j.core.api.R;
import io.ddd4j.core.cqrs.command.Command;
import io.ddd4j.core.cqrs.command.CommandExecutor;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Set;

final class Ping implements Command {
}

@Component
class PingHandler implements CommandExecutor<Ping> {
    @Override
    public Set<Class<? extends Command>> supportedCommands() {
        return Collections.singleton(Ping.class);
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

Create the following files in an empty directory. Use JDK 8 and Maven 3.9.16 with the snapshots above available to Maven.

**`pom.xml`**

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>2.7.18</version>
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
        <version>2.7.x.20260630-SNAPSHOT</version>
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

import java.util.Collections;
import java.util.Set;

@SpringBootApplication
public class Demo {
    static final class Ping implements Command {
    }

    @Component
    static class PingHandler implements CommandExecutor<Ping> {
        @Override
        public Set<Class<? extends Command>> supportedCommands() {
            return Collections.singleton(Ping.class);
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

The demo logs `Ping -> pong`, closes the Spring context and exits. With `ddd4j.enabled=false`, the lookup fails because the demo relies on the auto-configured `CommandBus`.

</details>

In a service, command handlers typically delegate to the application layer. See [CatalogCommands](ddd4j-boot-samples/ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/executor/CatalogCommands.java) and its [Spring configuration](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-cqrs/src/main/java/io/ddd4j/boot/sample/catalog/CatalogCqrsConfiguration.java).

<a id="modules"></a>

## 5. Maven modules

The [root project](pom.xml) has 12 top-level modules. Select the JAR that implements the capability you need. For example, use `ddd4j-boot-mq-kafka` for Kafka. Its parent `ddd4j-boot-mq` is an aggregator.

| Module | Role | Includes |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | Consumer BOM | Versions for the Boot integration modules |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | Build dependencies | Ddd4j and third-party dependency management |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | Parent POM | Sample builds, plugins and BOM import |
| [ddd4j-boot-core](ddd4j-boot-core) | Core | Spring context, repositories, commands, domain events and projections |
| [ddd4j-boot-web](ddd4j-boot-web) | Web | Spring MVC, WebFlux, Javalin and Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | Data | Repository adapters, encryption, data permissions, external services and audit logging |
| [ddd4j-boot-auth](ddd4j-boot-auth) | Authentication | Spring Security, Shiro, Sa-Token and licensing |
| [ddd4j-boot-cache](ddd4j-boot-cache) | Cache | Cache properties and `CacheKit` integration |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | Messaging | Configuration, serialization, reliable delivery and messaging adapters |
| [ddd4j-boot-observability](ddd4j-boot-observability/README.md) | Observability | Distributed tracing and projection metrics |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | Extensions | COLA, Dubbo, Jackson, PF4J, Excel, QR codes and more |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | Samples | Layering, commerce, CQRS, authentication, data sources and messaging |

<details>
<summary>All 42 framework JARs by artifact ID</summary>

```text
ddd4j-boot/
├── ddd4j-boot-core
├── ddd4j-boot-observability
├── ddd4j-boot-cache
├── ddd4j-boot-web/
│   ├── ddd4j-boot-web-webmvc
│   ├── ddd4j-boot-web-webflux
│   ├── ddd4j-boot-web-javalin
│   └── ddd4j-boot-web-vertx
├── ddd4j-boot-data/
│   ├── ddd4j-boot-data-mybatis
│   ├── ddd4j-boot-data-mybatis-native
│   ├── ddd4j-boot-data-jpa
│   ├── ddd4j-boot-data-r2dbc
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
    └── ddd4j-boot-extension-pf4j
```

</details>

<a id="configuration"></a>

## 6. Auto-configuration

This branch lists candidate configurations in [AutoConfiguration.imports](ddd4j-boot-core/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports). Spring Boot evaluates classpath, application type, properties and bean conditions. The following keys work in `application.yml`.

| Property | Default | Behavior |
| :--- | :--- | :--- |
| [`ddd4j.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) | `true` | Enables the core context bridge, repository registration and command bus. Data and messaging adapters have separate conditions |
| [`ddd4j.web.mvc.enabled`](ddd4j-boot-web/ddd4j-boot-web-webmvc/src/main/java/io/ddd4j/boot/web/webmvc/Ddd4jWebMvcAutoConfiguration.java) | `true` | Requires core, a Servlet application and MVC classes |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | Requires core, a reactive application and WebFlux classes |
| [`ddd4j.auth.provider`](ddd4j-boot-auth) | Classpath | Explicitly select `security`, `shiro` or `satoken` if several adapters are present |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope/src/main/java/io/ddd4j/boot/data/datascope/Ddd4jDataScopeAutoConfiguration.java) | `true` | Provides a validator when Spring can select one `DataScopeProvider` |
| [`ddd4j.cache.enabled`](ddd4j-boot-cache/src/main/java/io/ddd4j/boot/cache/Ddd4jCacheAutoConfiguration.java) | `true` | Binds cache properties. Register instances with `CacheKit.register(biz, cache)` |
| [`ddd4j.projection.durable.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jProjectionAutoConfiguration.java) | `false` | Enables durable JPA projections with an event reader and a checkpoint service |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | Enables messaging configuration. Select an adapter with `ddd4j.mq.broker` |
| [`ddd4j.mq.reliable.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jReliableDeliveryAutoConfiguration.java) | `false` | Requires core, messaging and the JPA dependencies |
| [`ddd4j.observability.tracing.enabled`](ddd4j-boot-observability/src/main/java/io/ddd4j/boot/observability/Ddd4jObservabilityAutoConfiguration.java) | `false` | Enables context propagation without a remote exporter. Configure metrics separately with `ddd4j.observability.projection.enabled` |

For example, an MVC application with multiple authentication adapters can select Spring Security as its identity provider and leave messaging disabled.

```yaml
ddd4j:
  auth:
    provider: security
  mq:
    enabled: false
```

The `provider` setting selects the source of the current identity. The application defines login, endpoint access and tenant authorization policies.

### 6.1 Choose a persistence adapter

| Technology | Maven artifact | Default conditions |
| :--- | :--- | :--- |
| MyBatis | [`ddd4j-boot-data-mybatis-native`](ddd4j-boot-data/ddd4j-boot-data-mybatis-native/src/main/java/io/ddd4j/boot/data/mybatis/nativeapi/Ddd4jNativeMybatisAutoConfiguration.java) | A `DataSource` is available and `MybatisPlusInterceptor` is absent from the classpath |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | A `DataSource` is available and the application supplies no `MybatisPlusInterceptor` bean |
| JPA | [`ddd4j-boot-data-jpa`](ddd4j-boot-data/ddd4j-boot-data-jpa/src/main/java/io/ddd4j/boot/data/jpa/Ddd4jJpaAutoConfiguration.java) | Builds `JpaRepositoryScope` from a single candidate `EntityManagerFactory` |
| R2DBC | [`ddd4j-boot-data-r2dbc`](ddd4j-boot-data/ddd4j-boot-data-r2dbc/src/main/java/io/ddd4j/boot/data/r2dbc/Ddd4jR2dbcAutoConfiguration.java) | Builds `R2dbcTransactions` from a single candidate `ConnectionFactory` |

The [repository registrar](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) resolves the aggregate type from the implementation and registers eligible singleton repositories with their Spring proxies intact. Use transaction-bound resources throughout a use case. With MyBatis, write through Spring-managed mappers so a separate session cannot commit outside the transaction.

### 6.2 Domain events, projections and reliable messaging

| Use case | Implementation |
| :--- | :--- |
| Notify local subscribers | The [Spring event publisher](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) hands domain events to Spring. The application controls whether to notify subscribers after commit |
| Resume a projection | Supply `ProjectionService` and `EventChunkReader` and schedule `ProjectionRunner.runOnce(view)`. The view and checkpoint commit or [roll back together](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jProjectionTransactionTest.java) |
| Deliver to other services | Write the outbox entry explicitly within the business transaction and dispatch after commit. The inbox [deduplicates per consumer](ddd4j-boot-mq/ddd4j-boot-mq-core/src/test/java/io/ddd4j/boot/mq/core/config/Ddd4jReliableDeliveryTransactionTest.java) |

Both durable integrations require JPA (`javax.persistence`) and a transaction manager. Use `io.ddd4j:ddd4j-data-event-store-jpa` for projections and `io.ddd4j:ddd4j-data-mq-store-jpa` for reliable messaging. The dispatcher also needs an `MQOutboxSender`. The application schedules work and retries. See [projection configuration and metrics](ddd4j-boot-observability/README.md).

<a id="samples"></a>

## 7. Sample applications

The [samples](ddd4j-boot-samples/README.md) cover application layering, authentication, messaging and a complete catalog and order workflow. The commerce example includes **12 shared modules and 8 runnable applications**. Both web stacks use the same domain model with different transaction mechanisms.

| Scenario | Spring MVC | WebFlux |
| :--- | :--- | :--- |
| Catalog and orders | [webmvc](ddd4j-boot-samples/ddd4j-boot-sample-webmvc) `mybatis local` | [webflux](ddd4j-boot-samples/ddd4j-boot-sample-webflux) `r2dbc local` |
| CQRS | [webmvc-cqrs](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-cqrs) `mybatis cqrs` | [webflux-cqrs](ddd4j-boot-samples/ddd4j-boot-sample-webflux-cqrs) `r2dbc cqrs` |
| Shiro | [webmvc-shiro](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-shiro) `jpa shiro` | [webflux-shiro](ddd4j-boot-samples/ddd4j-boot-sample-webflux-shiro) `r2dbc shiro` |
| Sa-Token | [webmvc-satoken](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-satoken) `mybatisplus satoken` | [webflux-satoken](ddd4j-boot-samples/ddd4j-boot-sample-webflux-satoken) `r2dbc satoken` |

Spring MVC supports MyBatis, MyBatis-Plus and JPA. WebFlux uses R2DBC. [Panache](ddd4j-boot-samples/ddd4j-boot-sample-infrastructure-panache) has separate mapping and index checks and runs outside these eight applications.

### 7.1 Run a sample

Use JDK 8, Git, Bash, Docker, OpenSSL, unzip and curl 7.55+. Package an application from the repository root, then pass the two arguments from the table to the [launcher](ddd4j-boot-samples/run-catalog.sh). For Spring MVC with MyBatis, run the following commands.

```bash
git clone --branch 2.7.x --single-branch https://github.com/ddd-4-java/ddd4j-boot.git
cd ddd4j-boot
./mvnw -pl :ddd4j-boot-sample-webmvc -am package -DskipTests
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

The launcher starts a disposable MySQL 8.4 container and binds the app to `127.0.0.1:8080`. In a second terminal, follow the [first order walkthrough](ddd4j-boot-samples/CATALOG.md#第一笔订单) to create a product, place an order and confirm payment. An identical retry returns `200`, a changed amount under the same key returns `409` and a read by another tenant returns `404`.

<details>
<summary>HTTP requests and expected responses</summary>

Run once on a fresh instance. Order `T001` contains two units at 1,250 cents each. The server calculates the total.

```bash
base=http://127.0.0.1:8080/api
post_trade() {
  curl -sS -w '\nHTTP %{http_code}\n' -H 'X-Tenant-Id: shop-a' \
    -H 'Content-Type: application/json' "$@"
}

post_trade "$base/goods/LUNCH" \
  -d '{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
post_trade "$base/orders/T001" \
  -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'

for attempt in 1 2; do
  post_trade "$base/orders/T001/payment" \
    -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}'
done

curl -sS -w '\nHTTP %{http_code}\n' -H 'X-Tenant-Id: shop-b' "$base/orders/T001"
```

Expect `201 201 200 200 404` in order. The total `grossAmountCent` is `2500` and the state changes from `AWAITING_PAYMENT` to `CONFIRMED`. MVC wraps the fields in `data`. WebFlux returns them at the JSON root. Change the amount in the same terminal to verify the `409` response.

```bash
post_trade "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2501}'
```

</details>

Press `Ctrl+C` to stop the application and remove its temporary database. After switching to reactive CQRS, create the product and order again and [compare the order with its projection](ddd4j-boot-samples/CATALOG.md#比较当前订单和投影).

```bash
./mvnw -pl :ddd4j-boot-sample-webflux-cqrs -am package -DskipTests
./ddd4j-boot-samples/run-catalog.sh r2dbc cqrs
```

The `local` and `cqrs` modes run without authentication. Use them only for local demos. For the authentication samples, [set role passwords](ddd4j-boot-samples/CATALOG.md#shiro-与-sa-token) first.

### 7.2 From the sample to your own service

Trace a request from the [HTTP controller](ddd4j-boot-samples/ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/CatalogController.java) through the [application service](ddd4j-boot-samples/ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/CatalogService.java) to the [order aggregate](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/model/TradeOrder.java). The domain enforces state transitions and amount constraints. Infrastructure implements repositories, and the application entry point selects the database and transaction manager.

- **Layering and dependencies** · [COLA architecture test](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/CatalogArchitectureTest.java) · [Four project layouts](docs/guides/project-layout.md) · [Layered sample](ddd4j-boot-samples/ddd4j-boot-sample-layered/README.md)
- **Transactions and consistency** · [Spring transaction boundary](ddd4j-boot-samples/ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/SpringCatalogTransactions.java) · [Payment retries](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/CatalogTradeTest.java) · [R2DBC cancellation](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/R2dbcCatalogTest.java) · [Atomic order and outbox writes](ddd4j-boot-samples/ddd4j-boot-sample-app/src/test/java/io/ddd4j/boot/sample/trade/app/integration/ReliableOrderEndToEndTest.java)
- **More integrations** · [Standalone order sample](ddd4j-boot-samples/ddd4j-boot-sample-order/README.md) · [Spring Security](ddd4j-boot-samples/ddd4j-boot-sample-auth-security) · [All sample modules](ddd4j-boot-samples/pom.xml)

<a id="build"></a>

## 8. Build and test

Run from the repository root. Core and messaging tests run independently of the sample apps. The full build requires Docker. The eight HTTP scenarios also require Python 3.9+.

| Goal | Command |
| :--- | :--- |
| Test repositories, command dispatch, projections and reliable delivery | `./mvnw -pl :ddd4j-boot-core,:ddd4j-boot-mq-core -am test` |
| Build and verify all modules | `./mvnw clean verify` |
| Build and run eight HTTP scenarios | `python3 scripts/verify_catalog_baseline.py` |
| Check release requirements | `bash scripts/verify-production.sh` |

- **Unresolved snapshots.** Check Maven repository access and versions. If `../ddd4j` has a `revision` matching this project’s `ddd4j.version`, run `python3 scripts/verify_catalog_baseline.py --upstream` to install the required foundation modules locally before testing the samples.
- **Missing bean.** Start with `--debug` and look up the auto-configuration class in the condition evaluation report. Check dependencies, properties and candidate beans.
- **Sample startup fails.** Check for `target/<artifactId>-exec.jar` in the selected module. If the port is in use, prefix the launcher with `SERVER_PORT=18080` and update the client URL.

Point `DDD4J_CVE_JAVA_HOME` to a separate JDK 17 for CVE scanning. Keep JDK 8 for the build.

[Release verification](docs/production-verification.md) requires a clean checkout and a securely injected `NVD_API_KEY`. It covers dependency convergence, the software bill of materials (SBOM), licenses and CVEs. It does not publish artifacts.

<a id="docs"></a>

## 9. Documentation and community

Most linked guides are in Simplified Chinese.

- **Framework and migration** · [Ddd4j](https://github.com/ddd-4-java/ddd4j) · [JDK 8 to 17 migration](docs/migration/jdk8-to-jdk17.md) · [Data scope migration](ddd4j-boot-data/ddd4j-boot-data-datascope/README.md)
- **Guides** · [MVC request flow](docs/guides/webmvc-flow.md) · [WebFlux request flow](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- **Concepts** · [DDD mind map](docs/concepts/DDD%20思维导图.md) · [CQRS mind map](docs/concepts/CQRS%20思维导图.md) · [Architecture](docs/concepts/ddd4j-boot.png) · [CQRS overview](docs/concepts/cqrs-overview.png)

<a id="contributing"></a>

### Contributing to Ddd4j Boot

Documentation improvements, reproducible test cases and adapter fixes are welcome. When [filing an issue](https://github.com/ddd-4-java/ddd4j-boot/issues), include the branch, JDK, minimal reproduction and expected behavior. Keep credentials and undisclosed vulnerabilities out of public issues.

Target the appropriate maintenance branch with your pull request and describe the behavior change and tests. For auto-configuration, cover defaults, user-defined beans and context shutdown. See the [project guidelines](AGENTS.md) and [CI workflow](.github/workflows/verify.yml).

### License

The source code is licensed under the [Apache License 2.0](LICENSE). Third-party dependencies retain their own licenses.
