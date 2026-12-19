<h1 align="center">DDD4J Boot</h1>

<p align="center">
  <strong>Domain-driven design and CQRS components for Spring Boot</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-21-ED8B00" alt="Java 21"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-4.0.8-6DB33F" alt="Spring Boot 4.0.8"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.md">简体中文</a> · <a href="#quickstart">Quickstart</a> · <a href="#integration">Integration</a> · <a href="#samples">Order sample</a> · <a href="#modules">Modules</a> · <a href="#docs">Docs</a>
</p>

DDD4J Boot integrates [DDD4J](https://github.com/ddd-4-java/ddd4j) repositories and domain events with Spring. The order sample models money and order rules in Java and exposes them through Spring MVC.

| Branch | JDK | Spring Boot | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- |
| `4.0.x` | 21 | 4.0.8 | `3.0.x.20260630-SNAPSHOT` | 4.0.0-rc-6 |

<a id="quickstart"></a>

## Quickstart · Calculate an order total

Use JDK 21 and Maven settings with access to DDD4J and Easy4J snapshots. These Bash commands use the [Money](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/domain/order/model/vo/Money.java) class on this branch. No database or web server is required.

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
    <version>4.0.x.20260630-SNAPSHOT</version>
</dependency>
```

[Core auto-configuration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) connects the Spring context and the domain event publisher. Application services define transactions, domain objects enforce business rules and infrastructure implements repositories.

<a id="samples"></a>

## From order creation to payment

[OrderControllerTest](ddd4j-boot-samples/ddd4j-boot-sample-order/src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java) illustrates this flow with MockMvc.

| Request | Behavior |
| --- | --- |
| `POST /api/orders` | Create `BOOT-ORDER-001` and read the order ID from the response |
| `POST /api/orders/{orderId}/lines` | Add two books for a total of 119.80 |
| `POST /api/orders/{orderId}/pay` | Supply an `Idempotency-Key` and check for `PAID` |
| `GET /api/orders/{orderId}` | Verify the order number |

Read the [controller](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) for authorization and request parameters. Compare the in-memory and PostgreSQL settings in the [application configuration](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/resources/application.yml).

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
- [order](ddd4j-boot-samples/ddd4j-boot-sample-order/pom.xml)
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

<a id="docs"></a>

## Documentation and contributing

- [Spring MVC](docs/guides/webmvc-flow.md) · [WebFlux](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- [DDD](docs/concepts/DDD%20思维导图.md) · [CQRS](docs/concepts/CQRS%20思维导图.md) · [Architecture](docs/concepts/ddd4j-boot.png)

Include the branch, JDK, reproduction steps and expected result in bug reports. Remove credentials. Review the [CI workflow](.github/workflows/verify.yml) and run `./mvnw clean verify` at the repository root before contributing.

## License

[Apache License 2.0](LICENSE)