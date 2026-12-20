<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="DDD4J" width="104"></a>
</p>

<h1 align="center">DDD4J Boot</h1>

<p align="center">
  <strong>Domain-driven design and CQRS components for Spring Boot</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-8-ED8B00" alt="Java 8"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-2.3.12.RELEASE-6DB33F" alt="Spring Boot 2.3.12.RELEASE"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> ·
  <a href="#quickstart">Quickstart</a> ·
  <a href="#integration">Integration</a> ·
  <a href="#samples">Orders</a> ·
  <a href="#architecture">Architecture</a> ·
  <a href="#modules">Modules</a> ·
  <a href="#versions">Versions</a> ·
  <a href="#docs">Docs</a>
</p>

DDD4J Boot integrates [DDD4J](https://github.com/ddd-4-java/ddd4j) repositories and domain events with Spring. Start by calculating a total and confirming a payment in Java. Then explore how the Spring MVC adapter handles requests.

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="The application owns use cases and transactions. DDD4J Boot wires adapters to DDD4J domain interfaces.">
</p>

**Current branch** · `2.3.x` · Spring Boot 2.3.12.RELEASE · JDK 8 · DDD4J 1.0.x · [Build requirements](#versions)

<a id="quickstart"></a>

## Quickstart · Calculate an order total

Use JDK 8 and Maven settings with access to DDD4J and Easy4J snapshots. These Bash commands use the [Money](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/domain/order/model/vo/Money.java) class on this branch. No database or web server is required.

Run from the repository root to price two books at CNY 59.90 each.

```bash
./mvnw -pl :ddd4j-boot-sample-domain -am test dependency:build-classpath -Dmdep.outputFile=target/cp.txt
target=ddd4j-boot-samples/ddd4j-boot-sample-domain/target
cp="$target/classes:$(cat "$target/cp.txt")"
cat > "$target/PriceDemo.java" <<'JAVA'
import io.ddd4j.boot.sample.domain.order.model.vo.Money;
import java.math.BigDecimal;

public class PriceDemo {
    public static void main(String[] args) {
        Money price = new Money(new BigDecimal("59.90"), "CNY");
        Money total = price.multiply(BigDecimal.valueOf(2));
        System.out.println(total.currency() + " " + total.amount());
    }
}
JAVA
javac -proc:none -cp "$cp" "$target/PriceDemo.java"
java -cp "$target:$cp" PriceDemo
```

Expect `CNY 119.80`. A negative price or an attempt to add amounts in different currencies raises `IllegalArgumentException`.

<a id="integration"></a>

## Integrate an existing application

Keep your Spring Boot parent and starters. Add the core module to `dependencies` and make sure Maven can resolve the [current snapshot](pom.xml).

```xml
<dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-core</artifactId>
    <version>2.3.x.20260630-SNAPSHOT</version>
</dependency>
```

[Core auto-configuration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) connects the Spring context and the domain event publisher. Application services define transactions, domain objects enforce business rules and infrastructure implements repositories.

<a id="samples"></a>

## From order creation to payment

After the [quickstart](#quickstart), continue at the repository root. Pass both books to [Order](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/domain/order/model/aggregate/Order.java) as a single line item. The aggregate calculates the total and records domain events. The payment method `DEMO` is a label. No money changes hands.

```bash
target=ddd4j-boot-samples/ddd4j-boot-sample-domain/target
cp="$target/classes:$(cat "$target/cp.txt")"
cat > "$target/OrderDemo.java" <<'JAVA'
import io.ddd4j.boot.sample.domain.order.model.aggregate.Order;
import io.ddd4j.boot.sample.domain.order.model.entity.OrderItem;
import io.ddd4j.boot.sample.domain.order.model.vo.Address;
import io.ddd4j.boot.sample.domain.order.model.vo.Money;
import java.math.BigDecimal;
import java.util.Collections;

public class OrderDemo {
    public static void main(String[] args) {
        Money price = new Money(new BigDecimal("59.90"), "CNY");
        OrderItem books = new OrderItem("B1", "DDD Book", 2, price);
        Address address = new Address("Zhejiang", "Hangzhou", "Xihu", "1 West Road", "310000");
        Order order = Order.create("T001", 7L, address, Collections.singletonList(books));
        System.out.println(order.getStatus() + " " + order.getTotalAmount().amount());
        order.pay("DEMO");
        System.out.println(order.getStatus());
        order.getDomainEvents().forEach(event -> System.out.println(event.getClass().getSimpleName()));
        if (args.length > 0) {
            order.pay("DEMO");
        }
    }
}
JAVA
javac -proc:none -cp "$cp" "$target/OrderDemo.java"
java -cp "$target:$cp" OrderDemo
```

The output shows the initial state and total, the state after payment, and the two events recorded by the aggregate.

```text
PENDING 119.80
PAID
OrderCreatedEvent
OrderPaidEvent
```

In the same shell, run `java -cp "$target:$cp" OrderDemo retry`. The second call to `pay` throws `IllegalStateException` because only a pending order can be paid.

### Spring MVC order endpoints · Source reference

These endpoints use a separate order model. The controller imports `io.ddd4j.sample.order.application.OrderApplicationService` from the legacy `ddd4j-sample-order-application` module. DDD4J 1.0.x uses the `io.ddd4j.sample.app` package in [`ddd4j-sample-app`](https://github.com/ddd-4-java/ddd4j/tree/feature/1.0.x/ddd4j-samples/ddd4j-sample-app), so that module cannot directly replace the legacy dependency. Snapshots that expose only `io.ddd4j.sample.order.app` also lack the required class. To try payment locally, start with the [price example](#quickstart) and then run `OrderDemo`.

The [sample build](ddd4j-boot-samples/pom.xml) omits `ddd4j-boot-sample-order`. Maven cannot select this module with `-pl` at the repository root.

[OrderBootApplication](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderBootApplication.java) uses in-memory storage by default. The payment endpoint takes the order ID and an `Idempotency-Key` header. It calculates the total from the order lines.

[OrderControllerTest](ddd4j-boot-samples/ddd4j-boot-sample-order/src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java) illustrates this flow with MockMvc.

| Request | Behavior |
| --- | --- |
| `POST /api/orders` | Create `BOOT-ORDER-001` and read the order ID from the response |
| `POST /api/orders/{orderId}/lines` | Add two books for a total of 119.80 |
| `POST /api/orders/{orderId}/pay` | Supply an `Idempotency-Key` and check for `PAID` |
| `GET /api/orders/{orderId}` | Verify the order number |

Read the [controller](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) for authorization and request parameters. Compare the in-memory and PostgreSQL settings in the [application configuration](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/resources/application.yml).

<a id="architecture"></a>

## How Spring wires the domain components

Application services define transactions and the order aggregate owns totals and state. [Repository auto-configuration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) connects Spring-managed repositories to DDD4J. Choose [Spring MVC](docs/guides/webmvc-flow.md) or [WebFlux](docs/guides/webflux-flow.md) for HTTP endpoints.

<a id="modules"></a>

## Modules and examples

| Use case | Entry points |
| --- | --- |
| Dependency and build management | [BOM](ddd4j-boot-bom/pom.xml) · [Dependencies](ddd4j-boot-dependencies/pom.xml) · [Parent](ddd4j-boot-parent/pom.xml) |
| Runtime and requests | [Core](ddd4j-boot-core) · [Web](ddd4j-boot-web) · [Auth](ddd4j-boot-auth) |
| Data and messaging | [Data](ddd4j-boot-data) · [Cache](ddd4j-boot-cache) · [MQ](ddd4j-boot-mq) |
| Extensions and monitoring | [Extensions](ddd4j-boot-extensions) · [Observability](ddd4j-boot-observability) |

The [sample project](ddd4j-boot-samples/pom.xml) covers layering, authentication, connection pools and messaging. Choose one application and follow its dependencies into the shared modules.

<details>
<summary>Browse the sample modules on this branch</summary>

- [layered](ddd4j-boot-samples/ddd4j-boot-sample-layered/pom.xml)
- [domain](ddd4j-boot-samples/ddd4j-boot-sample-domain/pom.xml)
- [adapter](ddd4j-boot-samples/ddd4j-boot-sample-adapter/pom.xml)
- [client](ddd4j-boot-samples/ddd4j-boot-sample-client/pom.xml)
- [app](ddd4j-boot-samples/ddd4j-boot-sample-app/pom.xml)
- [infrastructure](ddd4j-boot-samples/ddd4j-boot-sample-infrastructure/pom.xml)
- [common](ddd4j-boot-samples/ddd4j-boot-sample-common/pom.xml)
- [starter-druid](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid/pom.xml)
- [starter-druid-amqp](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-amqp/pom.xml)
- [starter-druid-kafka](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-kafka/pom.xml)
- [starter-druid-mqtt-client1](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-mqtt-client1/pom.xml)
- [starter-druid-mqtt-client2](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-mqtt-client2/pom.xml)
- [starter-druid-mqtt-server](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-mqtt-server/pom.xml)
- [starter-druid-rocketmq](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-rocketmq/pom.xml)
- [starter-druid-war](ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-war/pom.xml)
- [starter-hikaricp](ddd4j-boot-samples/ddd4j-boot-sample-starter-hikaricp/pom.xml)
- [starter-hikaricp-amqp](ddd4j-boot-samples/ddd4j-boot-sample-starter-hikaricp-amqp/pom.xml)
- [starter-hikaricp-kafka](ddd4j-boot-samples/ddd4j-boot-sample-starter-hikaricp-kafka/pom.xml)
- [starter-hikaricp-rocketmq](ddd4j-boot-samples/ddd4j-boot-sample-starter-hikaricp-rocketmq/pom.xml)
- [starter-hikaricp-war](ddd4j-boot-samples/ddd4j-boot-sample-starter-hikaricp-war/pom.xml)
- [starter-r2dbc-webflux](ddd4j-boot-samples/ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml)
- [auth-satoken](ddd4j-boot-samples/ddd4j-boot-sample-auth-satoken/pom.xml)
- [auth-security](ddd4j-boot-samples/ddd4j-boot-sample-auth-security/pom.xml)
- [auth-shiro](ddd4j-boot-samples/ddd4j-boot-sample-auth-shiro/pom.xml)

</details>

<a id="versions"></a>

## Versions and build requirements

| Branch | JDK | Spring Boot | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- |
| `2.3.x` | 8 | 2.3.12.RELEASE | `1.0.x.20260630-SNAPSHOT` | 3.9.16 |

<a id="docs"></a>

## Documentation and contributing

- [Spring MVC](docs/guides/webmvc-flow.md) · [WebFlux](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- [DDD](docs/concepts/DDD%20思维导图.md) · [CQRS](docs/concepts/CQRS%20思维导图.md) · [Architecture](docs/concepts/ddd4j-boot.png)

Include the branch, JDK, reproduction steps and expected result in bug reports. Remove credentials. Review the [CI workflow](.github/workflows/verify.yml) and run `./mvnw clean verify` at the repository root before contributing.

## License

[Apache License 2.0](LICENSE)
