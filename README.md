<h1 align="center">DDD4J Boot</h1>

<p align="center">
  <strong>面向 Spring Boot 的领域驱动设计与 CQRS 组件</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-21-ED8B00" alt="Java 21"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-4.1.0-6DB33F" alt="Spring Boot 4.1.0"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> · <a href="#quickstart">快速开始</a> · <a href="#integration">接入</a> · <a href="#samples">订单示例</a> · <a href="#modules">模块</a> · <a href="#docs">文档</a>
</p>

DDD4J Boot 把 [DDD4J](https://github.com/ddd-4-java/ddd4j) 的仓储和领域事件接入 Spring。订单示例展示了怎样用 Java 表达金额和订单规则，再通过 Spring MVC 接收请求。

| 分支 | JDK | Spring Boot | DDD4J | Maven Wrapper |
| --- | --- | --- | --- | --- |
| `4.1.x` | 21 | 4.1.0 | `3.0.x.20260630-SNAPSHOT` | 4.0.0-rc-6 |

<a id="quickstart"></a>

## 快速开始 · 计算订单金额

准备 JDK 21 和可解析 DDD4J、Easy4J 快照的 Maven 配置。以下命令使用 Bash，直接运行本分支的 [Money](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/domain/order/model/vo/Money.java)，无需启动数据库或 Web 服务。

在仓库根目录执行，购买两本单价 59.90 元的书。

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

预期输出为 `CNY 119.80`。尝试传入负数单价或将两种货币的金额相加，`Money` 会抛出 `IllegalArgumentException`。

<a id="integration"></a>

## 接入已有应用

保留已有 Spring Boot 父 POM 和 Starter。在 `dependencies` 中添加下面的核心模块，确认 Maven 可解析 [当前开发快照](pom.xml)。

```xml
<dependency>
    <groupId>io.ddd4j.boot</groupId>
    <artifactId>ddd4j-boot-core</artifactId>
    <version>4.1.x.20260630-SNAPSHOT</version>
</dependency>
```

[核心自动配置](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) 连接 Spring 上下文与领域事件发布器。应用服务决定事务范围，领域对象维护业务约束，基础设施实现仓储。

<a id="samples"></a>

## 从下单到支付

[OrderControllerTest](ddd4j-boot-samples/ddd4j-boot-sample-order/src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java) 使用 MockMvc 演示以下流程。

| 请求 | 业务行为 |
| --- | --- |
| `POST /api/orders` | 创建订单 `BOOT-ORDER-001`，从响应中取得订单 ID |
| `POST /api/orders/{orderId}/lines` | 添加两本书，总金额为 119.80 |
| `POST /api/orders/{orderId}/pay` | 传入 `Idempotency-Key`，订单状态变为 `PAID` |
| `GET /api/orders/{orderId}` | 核对订单号 |

从 [HTTP 入口](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) 查看授权和请求参数。对照[应用配置](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/resources/application.yml)区分内存演示与 PostgreSQL 集成。

<a id="modules"></a>

## 模块与示例

| 使用场景 | 入口 |
| --- | --- |
| 依赖与构建 | [BOM](ddd4j-boot-bom/pom.xml) · [Dependencies](ddd4j-boot-dependencies/pom.xml) · [Parent](ddd4j-boot-parent/pom.xml) |
| 运行时与请求处理 | [Core](ddd4j-boot-core) · [Web](ddd4j-boot-web) · [Auth](ddd4j-boot-auth) |
| 数据与消息 | [Data](ddd4j-boot-data) · [Cache](ddd4j-boot-cache) · [MQ](ddd4j-boot-mq) |
| 扩展与监控 | [Extensions](ddd4j-boot-extensions) · [Observability](ddd4j-boot-observability) |

[示例工程](ddd4j-boot-samples/pom.xml) 包含分层、认证、连接池和消息集成。按需选择一个启动入口，公共模块由应用引用。

<details>
<summary>查看本分支的示例模块</summary>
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

## 文档与贡献

- [Spring MVC](docs/guides/webmvc-flow.md) · [WebFlux](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- [DDD](docs/concepts/DDD%20思维导图.md) · [CQRS](docs/concepts/CQRS%20思维导图.md) · [架构图](docs/concepts/ddd4j-boot.png)

提交问题时请提供分支、JDK、复现步骤和预期结果，移除凭据。提交变更前请参考 [CI 工作流](.github/workflows/verify.yml)，在仓库根目录执行 `./mvnw clean verify`。

## 许可证

[Apache License 2.0](LICENSE)