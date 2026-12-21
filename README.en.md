<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="DDD4J" width="104"></a>
</p>

<h1 align="center">DDD4J Boot</h1>

<p align="center">
  <strong>Use DDD4J repositories, the command bus and domain events in Spring Boot.</strong>
</p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Language-Java-ED8B00" alt="Java"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/Spring%20Boot-6DB33F" alt="Spring Boot"></a>
  <a href="#build"><img src="https://img.shields.io/badge/Build-Maven-A63232" alt="Maven"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#integration">Integration</a> ·
  <a href="#samples">Orders</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#configuration">Configuration</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#versions">Compatibility</a> ·
  <a href="#build">Build and test</a> ·
  <a href="#docs">Docs</a> ·
  <a href="#contributing">Contributing</a>
</p>

**DDD4J Boot** integrates [DDD4J](https://github.com/ddd-4-java/ddd4j) repositories, command handling and domain events with Spring Boot. When placing an order, your service can use its existing transaction manager to load the product, check the price and save the order. Register a handler as a Spring bean and `CommandBus` will find it by command type.

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="Spring Boot defines use cases and transactions. Auto-configuration connects adapters to DDD4J domain interfaces.">
</p>

Start with the [quickstart](#quickstart), [add the dependencies](#integration) to an existing application or explore the [order examples](#samples).

<a id="quickstart"></a>

## Quickstart · Dispatch a command with Spring

Send `Ping` to `CommandBus`. Spring discovers `PingHandler`, which returns `R.ok("pong")`. The example loads only the repository and command bus configuration. It needs no database, Docker or web server.

```java
CommandBus bus = context.getBean(CommandBus.class);
R<String> reply = bus.execute(new Ping());
```

Use Bash and the JDK required by your branch. Pick a maintenance line for your Spring Boot application in the [build matrix](config/consistency/ddd4j-boot-build-matrix.tsv). Maven must be able to resolve its `io.ddd4j` and `io.github.easy4j` dependencies. The clone command uses the default branch. If you already have the sources, start at `./mvnw -v` in the repository root.

```bash
git clone https://github.com/ddd-4-java/ddd4j-boot.git
cd ddd4j-boot
./mvnw -v
./mvnw -B -ntp -pl :ddd4j-boot-core -am compile dependency:build-classpath \
  -Dmdep.outputFile=target/classpath.txt -DincludeScope=runtime
```

This step compiles the core module and writes the runtime classpath to `ddd4j-boot-core/target/classpath.txt`. Run the next two steps in the same terminal. See [Build and test](#build) for the core tests and full verification.

<details>
<summary><strong>1. Create Demo.java</strong> · Expand and run the complete command</summary>

```bash
cat > ddd4j-boot-core/target/Demo.java <<'JAVA'
package org.example.boot;

import io.ddd4j.core.api.R;
import io.ddd4j.core.cqrs.command.Command;
import io.ddd4j.core.cqrs.command.CommandBus;
import io.ddd4j.core.cqrs.command.CommandExecutor;
import io.ddd4j.boot.core.Ddd4jRepositoryAutoConfiguration;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Set;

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
        try (ConfigurableApplicationContext context =
                new AnnotationConfigApplicationContext(Ddd4jRepositoryAutoConfiguration.class, PingHandler.class)) {
            CommandBus bus = context.getBean(CommandBus.class);
            R<String> reply = bus.execute(new Ping());
            if (!"pong".equals(reply.getData())) {
                throw new IllegalStateException("Ping failed");
            }
        }
    }
}
JAVA
```

</details>

**2. Compile and run**

```bash
base=ddd4j-boot-core/target
classpath="$base/classes:$(cat "$base/classpath.txt")"
mkdir -p "$base/demo"
javac -cp "$classpath" -d "$base/demo" "$base/Demo.java" &&
  java -cp "$base/demo:$classpath" org.example.boot.Demo &&
  echo 'Ping -> pong'
```

`Ping -> pong` confirms that Spring registered the handler, the reply matched and the context closed. This small example loads [Ddd4jRepositoryAutoConfiguration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) explicitly. A regular Spring Boot application uses auto-configuration and component scanning to wire these beans.

<a id="integration"></a>

## Integrate an existing Spring Boot application

Keep your application’s parent POM and starters. Set `ddd4j.boot.version` in the application’s `<properties>` to the `revision` from the selected [root POM](pom.xml). Merge the following into the application POM so the BOM and core module share the same version.

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>io.ddd4j.boot</groupId>
      <artifactId>ddd4j-boot-bom</artifactId>
      <version>${ddd4j.boot.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<dependencies>
  <dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-core</artifactId>
    <version>${ddd4j.boot.version}</version>
  </dependency>
</dependencies>
```

The [BOM](ddd4j-boot-bom/pom.xml) manages versions. `ddd4j-boot-core` brings in `ddd4j-core` and `ddd4j-runtime-spring` and configures repositories, the command bus and domain events. Add `ddd4j-boot-web-webmvc` for Spring MVC or `ddd4j-boot-web-webflux` for a reactive application. Keep your existing web starter.

<a id="local-build"></a>

<details>
<summary>Install the Boot BOM and core module from source</summary>

If DDD4J and Easy4J resolve but the Boot snapshots are missing, run this from the repository root to install the BOM and core module in your local Maven repository.

```bash
./mvnw -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

</details>

<a id="handlers"></a>

### Register a handler

Put `Ping` and `PingHandler` from the example in a package scanned by Spring. The handler lists accepted command types in `supportedCommands()`. Inject `CommandBus` into the service constructor and call `bus.execute(new Ping())`. Read the result with `getData()` and inspect `getCode()` and `getMsg()` on business failures.

If your application already provides a bus, see `customCommandBusShouldTakePrecedence` in [Ddd4jRepositoryAutoConfigurationTest](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfigurationTest.java). The same class checks that repositories register on startup and detach on shutdown.

<a id="samples"></a>

## Order sample · Payment retries and fulfillment

An order is paid and then fulfilled. If the checkout client retries the payment, it should receive the original payment response while the order stays fulfilled. The sample lets you check both results.

| Operation | HTTP | What to look for |
| --- | --- | --- |
| Create a product and order two units | `201`, `201` | The server calculates 2,500 cents. The order is `AWAITING_PAYMENT` |
| Pay and retry with the same key and amount | `200`, `200` | Both responses show `CONFIRMED` |
| Read the order from a different tenant | `404` | The order is invisible to the other tenant |
| Reuse the key with 2,501 cents | `409` | The request conflicts with the confirmed payment |
| Fulfill, retry payment and read the order | `200`, `200`, `200` | `fulfillmentState` is `FULFILLED`, then `PENDING`, then `FULFILLED` |

### Start Spring MVC with MyBatis

These requests target the catalog sample. Check the [sample manifest](ddd4j-boot-samples/pom.xml) and confirm the checkout has `ddd4j-boot-samples/run-catalog.sh` and `ddd4j-boot-sample-webmvc`. If your branch provides only the [standalone order controller](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java), get a separate checkout with the catalog sample from [GitHub](https://github.com/ddd-4-java/ddd4j-boot). The two examples use different HTTP contracts.

Prepare Docker, OpenSSL, unzip and curl. Run these commands from the repository root.

```bash
./mvnw -pl :ddd4j-boot-sample-webmvc -am package
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

The launcher starts a temporary MySQL instance and serves HTTP on `127.0.0.1:8080`. Payments are simulated locally. Send the requests in sequence from a second Bash terminal. Press Ctrl+C in the first terminal to stop the application and clean up the temporary database.

> The `local` and `cqrs` modes trust demo headers. Keep them on loopback. Before running Shiro or Sa-Token, set separate temporary role passwords as described in `ddd4j-boot-samples/CATALOG.md`.

<a id="requests"></a>

<details>
<summary><strong>Run nine HTTP requests</strong> · Product, order, payment, fulfillment and retries</summary>

Run once on a fresh instance. Order `T001` contains two units at 1,250 cents each. The server calculates the total.

```bash
base=http://127.0.0.1:8080/api
catalog_request() {
  curl -sS -w '\nHTTP %{http_code}\n' -H 'X-Tenant-Id: shop-a' \
    -H 'Content-Type: application/json' "$@"
}

catalog_request "$base/goods/LUNCH" \
  -d '{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
catalog_request "$base/orders/T001" \
  -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'

for attempt in 1 2; do
  catalog_request "$base/orders/T001/payment" \
    -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}'
done

curl -sS -w '\nHTTP %{http_code}\n' -H 'X-Tenant-Id: shop-b' "$base/orders/T001"
```

Expect `201 201 200 200 404` in order. The total `grossAmountCent` is `2500` and the state changes from `AWAITING_PAYMENT` to `CONFIRMED`. MVC wraps the fields in `data`. WebFlux returns them at the JSON root. Change the amount in the same terminal to verify the `409` response.

```bash
catalog_request "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2501}'
```

Finally, fulfill the order, replay the original payment and fetch the order. The payment endpoint returns the original snapshot. The query endpoint returns the current state.

```bash
catalog_request "$base/orders/T001/fulfill" -d '{}'
catalog_request "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}'
catalog_request "$base/orders/T001"
```

</details>

<details>
<summary><strong>Optional · Page through products and verify a batch price rollback in MVC</strong></summary>

Keep the MVC application running and use the same request terminal. Fetch the first page and change the price of `S1` to 1,600 cents. The next batch includes both `S1` and an unknown SKU, `missing`. Check that the entire batch is rejected.

```bash
catalog_request "$base/goods?page=1&size=10&name=Lun"
catalog_request -X PUT "$base/goods/LUNCH/skus/prices" -d '{"prices":{"S1":1600}}'
catalog_request -X PUT "$base/goods/LUNCH/skus/prices" -d '{"prices":{"S1":20,"missing":50}}'
catalog_request "$base/goods/LUNCH"
catalog_request "$base/orders/T001"
```

Expect `200 200 404 200 200`. The first page shows `LUNCH` in `data.records[0].spuCode`. After the second price update returns `404`, the product still has `data.skus[0].salePriceCent = 1600`. Order `T001` keeps its original unit price, `data.items[0].unitPriceCent = 1250`, and total, `data.grossAmountCent = 2500`.

</details>

### Compare two reads with WebFlux and R2DBC

Press `Ctrl+C` in the first terminal to stop the MVC app and remove its temporary database. Start the separate CQRS sample with these commands.

```bash
./mvnw -pl :ddd4j-boot-sample-webflux-cqrs -am package
./ddd4j-boot-samples/run-catalog.sh r2dbc cqrs
```

The new application starts with an empty database. Reuse `base` and `catalog_request` from the [earlier requests](#requests), create `LUNCH` again and compare the order with its projection.

```bash
catalog="${base%/api}/orders/catalog"
catalog_request "$catalog/orders/P001" \
  -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
catalog_request "$base/orders/P001"
catalog_request "$catalog/orders/P001"
catalog_request "$catalog/projections/orders/P001" -d '{}'
catalog_request "$catalog/orders/P001"
```

Expect `201 200 404 200 200`. You can read `P001` from the order table immediately after commit. The first projection read returns `404` because the view has not caught up yet. After updating the projection, the same read returns `200`. Press `Ctrl+C` to remove the temporary environment.

### Switch sample applications

The [samples](ddd4j-boot-samples/README.md) cover layering, authentication and messaging. The full catalog and order workflow includes **12 shared modules and 8 runnable applications**. Both web stacks use the same domain model with different transaction mechanisms.

<details>
<summary>Show all eight applications and launcher arguments</summary>

| Scenario | Spring MVC | WebFlux |
| :--- | :--- | :--- |
| Catalog and orders | `webmvc` `mybatis local` | `webflux` `r2dbc local` |
| CQRS | `webmvc-cqrs` `mybatis cqrs` | `webflux-cqrs` `r2dbc cqrs` |
| Shiro | `webmvc-shiro` `jpa shiro` | `webflux-shiro` `r2dbc shiro` |
| Sa-Token | `webmvc-satoken` `mybatisplus satoken` | `webflux-satoken` `r2dbc satoken` |

Spring MVC supports MyBatis, MyBatis-Plus and JPA. WebFlux uses R2DBC. Panache has separate mapping and index checks and runs outside these eight applications.

Each pair of arguments selects the persistence adapter and scenario for `run-catalog.sh`. Package the corresponding module before switching.

</details>

### From the sample to your own service

Follow `CatalogController` → `CatalogService` → `TradeOrder`. The service coordinates the transaction, the aggregates enforce price and state invariants, and the repositories persist them. Keep payment retries, tenant isolation and batch rollback as regression cases.

<a id="architecture"></a>

## How Spring wires the domain components

| Layer | Responsibility | Key types |
| :--- | :--- | :--- |
| Application | Defines use cases, aggregate boundaries, authorization and transactions | Application services, aggregates, repository implementations |
| [DDD4J Boot](ddd4j-boot-core) | Selects adapters by classpath, properties and existing beans, then manages their bindings | `Ddd4jCoreAutoConfiguration`, `Ddd4jRepositoryAutoConfiguration` |
| [DDD4J](https://github.com/ddd-4-java/ddd4j) | Defines Java domain contracts and provides persistence adapters and the Spring runtime | `AggregateRoot`, `Repository`, `CommandBus`, `DomainEventPublisher` |

<a id="features"></a>

### Choosing a programming model

- **Aggregates and repositories.** Let services call aggregates directly. Spring manages transactions and repositories load and save aggregates. This works well when reads and writes share the same tables.
- **Command Query Responsibility Segregation (CQRS).** When writes and query views evolve independently, dispatch commands by type through `CommandBus`. Queries can read the operational tables or a separate projection.
- **Event sourcing.** To rebuild an aggregate from its history, use DDD4J’s `EventStore` and `EventSourcingRepository`. Conventional repositories and CQRS work independently of event sourcing. The catalog sample builds its projection from business tables.

<a id="configuration"></a>

## Auto-configuration

Spring Boot discovers candidates in `spring.factories` or `AutoConfiguration.imports`. The classpath, application type, properties and existing beans determine which configurations apply. Start with `--debug` to inspect the condition evaluation report.

For example, an MVC application with multiple authentication adapters can select Spring Security as the identity provider and disable messaging. Available properties depend on the modules you include.

```yaml
ddd4j:
  auth:
    provider: security
  mq:
    enabled: false
```

The `provider` setting selects the source of the current identity. The application defines login, endpoint access and tenant authorization policies.

The table covers the full set of adapters. Some maintenance lines include only a subset. Check the property names and conditions in your branch’s auto-configuration classes before enabling a feature.

<details>
<summary>Configuration switches, defaults and conditions</summary>

| Property | Default | Behavior |
| :--- | :--- | :--- |
| [`ddd4j.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) | `true` | Enables the core context bridge, repository registration and command bus. Data and messaging adapters have separate conditions |
| [`ddd4j.web.mvc.enabled`](ddd4j-boot-web/ddd4j-boot-web-webmvc/src/main/java/io/ddd4j/boot/web/webmvc/Ddd4jWebMvcAutoConfiguration.java) | `true` | Requires core, a Servlet application and MVC classes |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | Requires core, a reactive application and WebFlux classes |
| [`ddd4j.auth.provider`](ddd4j-boot-auth) | Classpath | Explicitly select `security`, `shiro` or `satoken` if several adapters are present |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope/src/main/java/io/ddd4j/boot/data/datascope/Ddd4jDataScopeAutoConfiguration.java) | `true` | Provides a validator when Spring can select one `DataScopeProvider` |
| [`ddd4j.cache.enabled`](ddd4j-boot-cache/src/main/java/io/ddd4j/boot/cache/Ddd4jCacheAutoConfiguration.java) | `true` | Binds cache properties. Register instances with `CacheKit.register(biz, cache)` |
| `ddd4j.projection.durable.enabled` | `false` | Enables durable JPA projections with an event reader and a checkpoint service |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | Enables messaging configuration. Select an adapter with `ddd4j.mq.broker` |
| `ddd4j.mq.reliable.enabled` | `false` | Requires core, messaging and the JPA dependencies |
| `ddd4j.observability.tracing.enabled` | `false` | Tracing and projection metrics (`ddd4j.observability.projection.enabled`) are independent |

</details>

### Choose a persistence adapter

Check the [data module list](ddd4j-boot-data/pom.xml) for the adapters available on your branch.

| Technology | Maven artifact | Default conditions |
| :--- | :--- | :--- |
| MyBatis | `ddd4j-boot-data-mybatis-native` | A `DataSource` is available and `MybatisPlusInterceptor` is absent from the classpath |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | A `DataSource` is available and the application supplies no `MybatisPlusInterceptor` bean |
| JPA | `ddd4j-boot-data-jpa` | Builds `JpaRepositoryScope` from a single candidate `EntityManagerFactory` |
| R2DBC | `ddd4j-boot-data-r2dbc` | Builds `R2dbcTransactions` from a single candidate `ConnectionFactory` |

The [repository registrar](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) resolves the aggregate type from the implementation and registers eligible singleton repositories with their Spring proxies intact. Use transaction-bound resources throughout a use case. With MyBatis, write through Spring-managed mappers so a separate session cannot commit outside the transaction.

### Domain events, projections and reliable messaging

| Use case | Implementation |
| :--- | :--- |
| Notify local subscribers | The [Spring event publisher](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) hands domain events to Spring. The application controls whether to notify subscribers after commit |
| Resume a projection | Supply `ProjectionService` and `EventChunkReader` and schedule `ProjectionRunner.runOnce(view)`. The view and checkpoint commit or roll back together |
| Deliver to other services | Write the outbox entry explicitly within the business transaction and dispatch after commit. The inbox deduplicates per consumer |

Both durable integrations require JPA and a transaction manager. Use `io.ddd4j:ddd4j-data-event-store-jpa` for projections and `io.ddd4j:ddd4j-data-mq-store-jpa` for reliable messaging. The dispatcher also needs an `MQOutboxSender`. The application schedules work and retries.

<a id="modules"></a>

## Maven modules

Check the [root project](pom.xml) for the modules available on your branch. Depend on a concrete artifact such as `ddd4j-boot-mq-kafka`. The `ddd4j-boot-mq` aggregator lists the messaging modules.

| Module | Role | Includes |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | Consumer BOM | Versions for the Boot integration modules |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | Build dependencies | DDD4J and third-party dependency management |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | Parent POM | Sample builds, plugins and BOM import |
| [ddd4j-boot-core](ddd4j-boot-core) | Core | Spring context, repositories, commands, domain events and projections |
| [ddd4j-boot-web](ddd4j-boot-web) | Web | Spring MVC, WebFlux, Javalin and Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | Data | Repository adapters, encryption, data permissions, external services and audit logging |
| [ddd4j-boot-auth](ddd4j-boot-auth) | Authentication | Spring Security, Shiro, Sa-Token and licensing |
| [ddd4j-boot-cache](ddd4j-boot-cache) | Cache | Cache properties and `CacheKit` integration |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | Messaging | Configuration, serialization, reliable delivery and messaging adapters |
| `ddd4j-boot-observability` | Observability | Distributed tracing and projection metrics |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | Extensions | COLA, Dubbo, Jackson, PF4J, Excel, QR codes and more |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | Samples | Layering, commerce, CQRS, authentication, data sources and messaging |

<a id="versions"></a>

## Version selection and compatibility

Choose a [maintenance branch](https://github.com/ddd-4-java/ddd4j-boot/branches) matching your application’s Spring Boot major and minor versions. Check its JDK, Maven, Spring Boot and DDD4J pairing in the [build matrix](config/consistency/ddd4j-boot-build-matrix.tsv). Compare these values in a single checkout.

| Source | How to use it |
| --- | --- |
| `java.version` and the [Maven Wrapper](.mvn/wrapper/maven-wrapper.properties) | Select a JDK, then check the active toolchain with `./mvnw -v`. |
| `spring-boot.version` | Compare with the Spring Boot parent or dependency management in the application. |
| `revision` | Use for the BOM and modules under `io.ddd4j.boot`. |
| `ddd4j.version` | Identifies domain and runtime artifacts under `io.ddd4j`. |

Before migrating, check whether the Servlet, validation and persistence APIs use `javax` or `jakarta`. After updating adapters, retest custom beans, transaction rollback, payment retries and tenant isolation.

<a id="build"></a>

## Build and test

Run these commands at the repository root. Core tests cover registration and cleanup. Prepare Docker and any other services required by the branch before running the full build.

```bash
./mvnw -B -ntp -pl :ddd4j-boot-core -am test -DskipTests=false
./mvnw -B -ntp clean verify -DskipTests=false
```

- **Catalog verification**　On branches with `scripts/verify_catalog_baseline.py`, run `python3 scripts/verify_catalog_baseline.py` to exercise MVC and WebFlux trade scenarios.
- **Missing snapshots**　Check your Maven repository permissions and the coordinates in the [POM](pom.xml). If only Boot artifacts are missing, [install from source](#local-build).
- **Sample startup failures**　Look for the `-exec.jar` under the selected application’s `target` directory. If the port is busy, prefix the launch command with `SERVER_PORT=18080` and change the request URL too.
- **Before release**　If the branch includes `scripts/verify-production.sh`, follow its release requirements for dependency convergence, software bills of materials, licenses and vulnerability scans.

<a id="docs"></a>

## Documentation and community

[DDD4J](https://github.com/ddd-4-java/ddd4j) · [Sample guide](ddd4j-boot-samples/README.md) · [MVC request flow](docs/guides/webmvc-flow.md) · [WebFlux request flow](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md) · [Security policy](SECURITY.md)

<a id="contributing"></a>

### Contributing to DDD4J Boot

Documentation improvements, reproducible test cases and adapter fixes are welcome. When [filing an issue](https://github.com/ddd-4-java/ddd4j-boot/issues), include the branch, JDK, minimal reproduction and expected behavior. Keep credentials and undisclosed vulnerabilities out of public issues.

Target the appropriate maintenance branch with your pull request and describe the behavior change and tests. For auto-configuration, cover defaults, user-defined beans and context shutdown. See the [project guidelines](AGENTS.md) and [CI workflow](.github/workflows/verify.yml).

### License

The source code is licensed under the [Apache License 2.0](LICENSE). Third-party dependencies retain their own licenses.
