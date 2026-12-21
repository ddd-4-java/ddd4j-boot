<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="DDD4J" width="104"></a>
</p>

<h1 align="center">DDD4J Boot</h1>

<p align="center">
  <strong>在 Spring Boot 中使用 DDD4J 的仓储、命令总线和领域事件</strong>
</p>

<p align="center">
  <a href="#versions"><img src="https://img.shields.io/badge/Language-Java-ED8B00" alt="Java"></a>
  <a href="#architecture"><img src="https://img.shields.io/badge/Spring%20Boot-6DB33F" alt="Spring Boot"></a>
  <a href="#build"><img src="https://img.shields.io/badge/Build-Maven-A63232" alt="Maven"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#quickstart">快速开始</a> ·
  <a href="#integration">接入项目</a> ·
  <a href="#samples">订单示例</a> ·
  <a href="#architecture">架构</a> ·
  <a href="#configuration">配置</a> ·
  <a href="#modules">模块</a> ·
  <a href="#versions">版本选择</a> ·
  <a href="#build">构建与测试</a> ·
  <a href="#docs">文档</a> ·
  <a href="#contributing">贡献</a>
</p>

**DDD4J Boot** 把 [DDD4J](https://github.com/ddd-4-java/ddd4j) 的仓储、命令总线和领域事件接入 Spring Boot。下单时，应用服务用现有的事务管理器加载商品、核对售价并保存订单。把命令执行器声明为 Spring Bean 后，`CommandBus` 就能按命令类型找到它。

<p align="center">
  <img src="assets/ddd4j-boot-layers.zh-CN.svg" width="100%" alt="Spring Boot 应用定义用例和事务，自动配置装配适配器，DDD4J 提供领域接口。">
</p>

第一次使用可以从[快速开始](#quickstart)入手。已有项目可直接[接入依赖](#integration)，或查看[订单示例](#samples)。

<a id="quickstart"></a>

## 快速开始 · 用 Spring 分派一条命令

给 `CommandBus` 发送 `Ping`。Spring 收集 `PingHandler`，执行器返回 `R.ok("pong")`。这段示例只加载仓储与命令总线配置，无需数据库、Docker 或 Web 服务。

```java
CommandBus bus = context.getBean(CommandBus.class);
R<String> reply = bus.execute(new Ping());
```

使用 Bash 和当前分支要求的 JDK。先在[构建矩阵](config/consistency/ddd4j-boot-build-matrix.tsv)查找与你的 Spring Boot 应用匹配的维护线。确保 Maven 能解析对应的 `io.ddd4j` 与 `io.github.easy4j` 依赖。以下命令默认克隆项目主线。如果已有源码，请在仓库根目录从 `./mvnw -v` 开始。

```bash
git clone https://github.com/ddd-4-java/ddd4j-boot.git
cd ddd4j-boot
./mvnw -v
./mvnw -B -ntp -pl :ddd4j-boot-core -am compile dependency:build-classpath \
  -Dmdep.outputFile=target/classpath.txt -DincludeScope=runtime
```

这一步编译核心模块，并将运行时类路径写入 `ddd4j-boot-core/target/classpath.txt`。在同一个终端执行下面两步。核心测试和完整验证见[构建与测试](#build)。

<details>
<summary><strong>1. 创建 Demo.java</strong> · 展开并运行完整命令</summary>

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

**2. 编译并运行**

```bash
base=ddd4j-boot-core/target
classpath="$base/classes:$(cat "$base/classpath.txt")"
mkdir -p "$base/demo"
javac -cp "$classpath" -d "$base/demo" "$base/Demo.java" &&
  java -cp "$base/demo:$classpath" org.example.boot.Demo &&
  echo 'Ping -> pong'
```

看到 `Ping -> pong` 就表示执行器已注册，返回值已校验，Spring 上下文已关闭。示例显式加载 [Ddd4jRepositoryAutoConfiguration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java)。在常规 Spring Boot 应用中，自动配置和组件扫描负责装配这些 Bean。

<a id="integration"></a>

## 接入已有 Spring Boot 应用

保留应用的父 POM 和 Starter。在应用的 `<properties>` 中定义 `ddd4j.boot.version`，值取所选[根 POM](pom.xml) 的 `revision`。将以下内容合并到应用的 `pom.xml`。BOM 和核心模块使用同一版本。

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

[BOM](ddd4j-boot-bom/pom.xml) 管理版本。`ddd4j-boot-core` 引入 `ddd4j-core` 和 `ddd4j-runtime-spring`，提供仓储、命令总线与领域事件的自动装配。已有 MVC 应用可以再加入 `ddd4j-boot-web-webmvc`，响应式应用可加入 `ddd4j-boot-web-webflux`。保留应用原有的 Web Starter。

<a id="local-build"></a>

<details>
<summary>从源码安装 Boot BOM 和核心模块</summary>

如果已能解析 DDD4J 和 Easy4J，但缺少本分支的 Boot 快照，可以从本仓库根目录构建 BOM 和核心模块，安装到本地 Maven 仓库。

```bash
./mvnw -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

</details>

<a id="handlers"></a>

### 注册执行器

将上例的 `Ping` 和 `PingHandler` 放入 Spring 扫描的包中。`supportedCommands()` 声明可处理的命令类型。在应用服务的构造函数中注入 `CommandBus`，通过 `bus.execute(new Ping())` 发送命令。用 `getData()` 读取结果，业务失败时查看 `getCode()` 和 `getMsg()`。

如果应用已提供自己的总线，查看 [Ddd4jRepositoryAutoConfigurationTest](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfigurationTest.java) 中的 `customCommandBusShouldTakePrecedence`。同一测试类还验证了仓储 Bean 的注册与关闭时解绑。

<a id="samples"></a>

## 订单示例 · 支付重试与履约

同一笔订单先支付，再履约。如果收银端这时重试支付，应该返回首次支付的结果，同时保留最新的履约状态。下面的示例会分别验证支付响应和订单状态。

| 操作 | HTTP | 观察结果 |
| --- | --- | --- |
| 创建商品并购买两件 | `201`、`201` | 服务端计算总价 2,500 分，状态为 `AWAITING_PAYMENT` |
| 首次支付并用相同键和金额重试 | `200`、`200` | 两次都返回已确认的订单 `CONFIRMED` |
| 另一租户查询该订单 | `404` | 看不到原租户的订单 |
| 使用相同的键改付 2,501 分 | `409` | 与已确认的支付冲突 |
| 履约、重试支付、再查询订单 | `200`、`200`、`200` | `fulfillmentState` 依次为 `FULFILLED`、`PENDING`、`FULFILLED` |

### 用 Spring MVC 和 MyBatis 启动

以下请求针对商品交易示例。先查看[示例清单](ddd4j-boot-samples/pom.xml)，确认源码中有 `ddd4j-boot-samples/run-catalog.sh` 和 `ddd4j-boot-sample-webmvc`。若当前分支只有[独立订单入口](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java)，请另取 [GitHub 仓库](https://github.com/ddd-4-java/ddd4j-boot) 中带有交易示例的源码运行。两套示例使用不同的 HTTP 契约。

准备 Docker、OpenSSL、unzip 和 curl。在仓库根目录运行以下命令。

```bash
./mvnw -pl :ddd4j-boot-sample-webmvc -am package
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

脚本启动临时 MySQL，应用监听 `127.0.0.1:8080`。支付在本地确认。请在第二个 Bash 终端依次发送请求，完成后用 Ctrl+C 停止应用并清理临时库。

> `local` 和 `cqrs` 信任演示请求头，仅限本机使用。运行 Shiro 或 Sa-Token 示例前，按 `ddd4j-boot-samples/CATALOG.md` 的说明设置独立的临时角色口令。

<a id="requests"></a>

<details>
<summary><strong>运行 9 次 HTTP 请求</strong> · 商品、订单、支付、履约与重试</summary>

在新启动的实例上执行一次。订单 `T001` 购买两件单价 1,250 分的商品，服务端计算总价。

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

预期状态码依次为 `201 201 200 200 404`。`grossAmountCent` 为 `2500`，订单状态从 `AWAITING_PAYMENT` 变为 `CONFIRMED`。MVC 将业务字段放在 `data` 下，WebFlux 直接返回顶层字段。继续在同一终端修改金额，验证 `409`。

```bash
catalog_request "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2501}'
```

最后，履约后重放原支付请求，再读取当前订单。支付接口返回首次确认时的快照，查询接口返回最新状态。

```bash
catalog_request "$base/orders/T001/fulfill" -d '{}'
catalog_request "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}'
catalog_request "$base/orders/T001"
```

</details>

<details>
<summary><strong>可选 · 在 MVC 中分页查商品，验证批量改价回滚</strong></summary>

保持 MVC 应用运行，在刚才的请求终端继续操作。先查第一页，再把 `S1` 的售价改为 1,600 分。第二次调价同时提交 `S1` 和不存在的 `missing`，检查整批变更是否被拒绝。

```bash
catalog_request "$base/goods?page=1&size=10&name=Lun"
catalog_request -X PUT "$base/goods/LUNCH/skus/prices" -d '{"prices":{"S1":1600}}'
catalog_request -X PUT "$base/goods/LUNCH/skus/prices" -d '{"prices":{"S1":20,"missing":50}}'
catalog_request "$base/goods/LUNCH"
catalog_request "$base/orders/T001"
```

预期状态码为 `200 200 404 200 200`。第一页的 `data.records[0].spuCode` 为 `LUNCH`。第二次调价返回 `404` 后，商品的 `data.skus[0].salePriceCent` 仍是 `1600`。订单 `T001` 保留下单时的单价 `data.items[0].unitPriceCent = 1250`，总额 `data.grossAmountCent` 仍是 `2500`。

</details>

### 用 WebFlux 和 R2DBC 对比两种查询

在第一个终端按 `Ctrl+C` 停止 MVC 应用并移除临时库。运行以下命令，启动独立的 CQRS 示例。

```bash
./mvnw -pl :ddd4j-boot-sample-webflux-cqrs -am package
./ddd4j-boot-samples/run-catalog.sh r2dbc cqrs
```

新应用使用空库。在请求终端沿用[上文](#requests)的 `base` 和 `catalog_request`，先重新发送创建商品 `LUNCH` 的请求，再比较订单查询与投影查询。

```bash
catalog="${base%/api}/orders/catalog"
catalog_request "$catalog/orders/P001" \
  -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
catalog_request "$base/orders/P001"
catalog_request "$catalog/orders/P001"
catalog_request "$catalog/projections/orders/P001" -d '{}'
catalog_request "$catalog/orders/P001"
```

预期结果为 `201 200 404 200 200`。订单 `P001` 提交后可以立即从业务表读取。此时投影尚未更新，所以第一次查投影返回 `404`。更新投影后再次查询得到 `200`。验证结束后按 `Ctrl+C` 清理临时环境。

### 切换示例应用

[示例工程](ddd4j-boot-samples/README.md) 包含分层、认证和消息集成示例。完整的商品交易示例由 **12 个共享模块和 8 个可独立启动的应用**组成。两个 Web 技术栈使用相同的领域模型，分别演示同步事务和响应式事务。

<details>
<summary>查看全部八个应用和启动参数</summary>

| 场景 | Spring MVC | WebFlux |
| :--- | :--- | :--- |
| 商品与订单 | `webmvc` `mybatis local` | `webflux` `r2dbc local` |
| CQRS | `webmvc-cqrs` `mybatis cqrs` | `webflux-cqrs` `r2dbc cqrs` |
| Shiro | `webmvc-shiro` `jpa shiro` | `webflux-shiro` `r2dbc shiro` |
| Sa-Token | `webmvc-satoken` `mybatisplus satoken` | `webflux-satoken` `r2dbc satoken` |

Spring MVC 可以切换 MyBatis、MyBatis-Plus 和 JPA。WebFlux 使用 R2DBC。Panache 单独验证映射和索引，不参与八个应用的启动。

表中每组参数对应 `run-catalog.sh` 的持久化方式和应用场景。切换前先打包对应模块。

</details>

### 从示例到业务项目

顺着 `CatalogController` → `CatalogService` → `TradeOrder` 阅读一笔交易。应用服务组织事务，商品和订单聚合维护价格与状态约束，仓储保存聚合。把支付超时、租户越界和整批回滚保留为业务回归场景。

<a id="architecture"></a>

## Spring 如何装配领域组件

| 层次 | 职责 | 典型接口与实现 |
| :--- | :--- | :--- |
| 业务应用 | 定义用例、聚合边界、权限策略和事务范围 | 应用服务、聚合、仓储实现 |
| [DDD4J Boot](ddd4j-boot-core) | 根据类路径、配置和已有 Bean 选择适配器，管理注册与解绑 | `Ddd4jCoreAutoConfiguration`、`Ddd4jRepositoryAutoConfiguration` |
| [DDD4J](https://github.com/ddd-4-java/ddd4j) | 定义 Java 领域契约，提供持久化实现和 Spring 运行时支持 | `AggregateRoot`、`Repository`、`CommandBus`、`DomainEventPublisher` |

<a id="features"></a>

### 按业务复杂度选择

- **领域模型与仓储**　应用服务直接调用聚合。Spring 管理事务，仓储负责恢复和保存聚合。适合读写共用一套业务表的服务。
- **命令查询职责分离（CQRS）**　当写入流程和查询视图各自演进时，用 `CommandBus` 按类型分派命令。查询可以读取业务表，也可以读取独立投影。
- **事件溯源（ES）**　需要从历史事件重建聚合时，选用 DDD4J 的 `EventStore` 和 `EventSourcingRepository`。普通仓储和 CQRS 均可独立使用。商品交易示例从业务表重建投影。

<a id="configuration"></a>

## 自动装配与配置

Spring Boot 从 `spring.factories` 或 `AutoConfiguration.imports` 发现自动配置，再根据类路径、应用类型、配置属性及已有 Bean 决定装配哪些组件。用 `--debug` 查看条件评估报告。

例如，在支持多种认证适配器的 MVC 应用中，可以选择 Spring Security 提供身份，并暂时关闭消息功能。可用属性依所选模块而定。

```yaml
ddd4j:
  auth:
    provider: security
  mq:
    enabled: false
```

`provider` 选择身份来源。登录方式、接口访问规则和租户授权仍由业务应用配置。

下表列出完整装配下的常用属性。部分维护线只提供其中一部分，使用前请在本分支的自动配置类中核对属性名和生效条件。

<details>
<summary>自动配置开关、默认值和生效条件</summary>

| 配置项 | 默认值 | 生效条件与行为 |
| :--- | :--- | :--- |
| [`ddd4j.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) | `true` | 启用核心上下文桥接、仓储和命令总线。数据与消息适配器还有各自的条件 |
| [`ddd4j.web.mvc.enabled`](ddd4j-boot-web/ddd4j-boot-web-webmvc/src/main/java/io/ddd4j/boot/web/webmvc/Ddd4jWebMvcAutoConfiguration.java) | `true` | 核心开启、Servlet 应用且包含 MVC 类 |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | 核心开启、响应式应用且包含 WebFlux 类 |
| [`ddd4j.auth.provider`](ddd4j-boot-auth) | 按类路径匹配 | 同时引入多个适配器时，显式选择 `security`、`shiro` 或 `satoken` |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope/src/main/java/io/ddd4j/boot/data/datascope/Ddd4jDataScopeAutoConfiguration.java) | `true` | 可唯一确定 `DataScopeProvider` 时提供数据权限校验器 |
| [`ddd4j.cache.enabled`](ddd4j-boot-cache/src/main/java/io/ddd4j/boot/cache/Ddd4jCacheAutoConfiguration.java) | `true` | 绑定缓存属性。业务通过 `CacheKit.register(biz, cache)` 注册缓存实例 |
| `ddd4j.projection.durable.enabled` | `false` | 启用 JPA 持久化投影，需配置事件读取与检查点服务 |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | 启用消息核心配置，通过 `ddd4j.mq.broker` 选择适配器 |
| `ddd4j.mq.reliable.enabled` | `false` | 需同时启用核心和 MQ，并提供 JPA 相关依赖 |
| `ddd4j.observability.tracing.enabled` | `false` | 链路追踪与 `ddd4j.observability.projection.enabled` 投影指标分别控制 |

</details>

### 选择持久化适配器

在[数据模块清单](ddd4j-boot-data/pom.xml)中核对当前分支支持的实现。

| 技术 | Maven 构件 | 默认装配条件 |
| :--- | :--- | :--- |
| MyBatis | `ddd4j-boot-data-mybatis-native` | 存在 `DataSource`，类路径中没有 `MybatisPlusInterceptor` |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | 存在 `DataSource`，应用未声明自己的 `MybatisPlusInterceptor` |
| JPA | `ddd4j-boot-data-jpa` | 根据唯一候选 `EntityManagerFactory` 创建 `JpaRepositoryScope` |
| R2DBC | `ddd4j-boot-data-r2dbc` | 根据唯一候选 `ConnectionFactory` 创建 `R2dbcTransactions` |

[仓储装配器](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) 从实现类读取泛型信息，将符合条件的单例仓储以 Spring 代理的形式注册。事务内的仓储应复用受管资源。使用 MyBatis 时，通过 Spring 管理的 Mapper 写入，避免在同一用例内另开会话提交。

### 领域事件、投影与可靠消息

| 需求 | 实现方式 |
| :--- | :--- |
| 通知进程内订阅者 | [Spring 事件发布器](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) 把领域事件交给 Spring。需要提交后通知时，由应用明确指定发布时机 |
| 可恢复地更新读模型 | 提供 `ProjectionService` 和 `EventChunkReader`，按业务节奏调用 `ProjectionRunner.runOnce(view)`。视图和检查点在同一事务中提交或一起回滚 |
| 向其他服务可靠投递 | 应用在业务事务中显式写入 Outbox，提交后由派发器发送。消费端通过 Inbox 按消费者去重 |

后两种方式需要 JPA 和事务管理器。持久化投影使用 `io.ddd4j:ddd4j-data-event-store-jpa`，可靠消息使用 `io.ddd4j:ddd4j-data-mq-store-jpa`。派发器还需 `MQOutboxSender`。应用负责触发执行和重试。

<a id="modules"></a>

## Maven 模块

从[根工程](pom.xml)确认当前分支提供的模块。引入依赖时请选择具体构件。例如，Kafka 使用 `ddd4j-boot-mq-kafka`，`ddd4j-boot-mq` 列出消息子模块。

| 模块 | 用途 | 主要内容 |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | 应用依赖管理 | 统一 Boot 集成模块的版本 |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | 依赖基线 | DDD4J 与第三方依赖管理 |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | 父工程 | 示例构建、插件和 BOM 导入 |
| [ddd4j-boot-core](ddd4j-boot-core) | 核心装配 | Spring 上下文、仓储、命令、领域事件与投影 |
| [ddd4j-boot-web](ddd4j-boot-web) | Web 适配 | Spring MVC、WebFlux、Javalin、Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | 数据访问 | 仓储适配、加解密、数据权限、外部服务与操作日志 |
| [ddd4j-boot-auth](ddd4j-boot-auth) | 认证与授权 | Spring Security、Shiro、Sa-Token、许可证 |
| [ddd4j-boot-cache](ddd4j-boot-cache) | 缓存配置 | 缓存属性绑定与 `CacheKit` 接入 |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | 消息通信 | 消息配置、序列化、可靠投递与消息适配器 |
| `ddd4j-boot-observability` | 可观测性 | 链路追踪与投影指标 |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | 技术扩展 | COLA、Dubbo、Jackson、PF4J、Excel、二维码等 |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | 示例工程 | 分层、交易、CQRS、鉴权、数据源与消息集成 |

<a id="versions"></a>

## 版本选择与兼容性

按应用的 Spring Boot 主次版本在[维护分支](https://github.com/ddd-4-java/ddd4j-boot/branches)中选择对应版本线。在[构建矩阵](config/consistency/ddd4j-boot-build-matrix.tsv)中查看 JDK、Maven、Spring Boot 与 DDD4J 的组合。比对以下值时，请使用同一份源码。

| 依据 | 如何使用 |
| --- | --- |
| `java.version`、[Maven Wrapper](.mvn/wrapper/maven-wrapper.properties) | 选择 JDK，并用 `./mvnw -v` 核对实际运行环境。 |
| `spring-boot.version` | 对照应用父 POM 或依赖管理中的 Spring Boot 版本。 |
| `revision` | 作为 `io.ddd4j.boot` 下 BOM 和模块的版本。 |
| `ddd4j.version` | 对应 `io.ddd4j` 下的领域和运行时构件。 |

迁移时先核对 Servlet、校验和持久化 API 所用的 `javax` 或 `jakarta` 命名空间。更新适配器后，复验自定义 Bean、事务回滚、支付重试和租户隔离。

<a id="build"></a>

## 构建与测试

在仓库根目录运行。核心测试覆盖运行时注册和清理。完整构建还会按当前分支运行集成测试，请先准备 Docker 等所需服务。

```bash
./mvnw -B -ntp -pl :ddd4j-boot-core -am test -DskipTests=false
./mvnw -B -ntp clean verify -DskipTests=false
```

- **交易验收**　提供 `scripts/verify_catalog_baseline.py` 的分支可运行 `python3 scripts/verify_catalog_baseline.py`，检查 MVC 和 WebFlux 的交易场景。
- **快照无法解析**　核对 Maven 仓库访问权限和 [POM](pom.xml) 中的快照坐标。如果只缺少 Boot 模块，参见[从源码安装](#local-build)。
- **示例启动失败**　确认所选应用的 `target` 下已有 `-exec.jar`。端口占用时，在启动命令前设置 `SERVER_PORT=18080`，并同步更新请求地址。
- **发布前复核**　若分支提供 `scripts/verify-production.sh`，按该分支的发布要求检查依赖收敛、软件物料清单、许可证与漏洞扫描。

<a id="docs"></a>

## 文档与社区

[DDD4J](https://github.com/ddd-4-java/ddd4j) · [示例指南](ddd4j-boot-samples/README.md) · [MVC 请求流程](docs/guides/webmvc-flow.md) · [WebFlux 请求流程](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md) · [安全政策](SECURITY.md)

<a id="contributing"></a>

### 参与贡献

欢迎提交文档改进、复现用例和适配器修复。在 [Issues](https://github.com/ddd-4-java/ddd4j-boot/issues) 中提供分支、JDK、最小复现步骤和预期行为。请勿公开凭据或未披露的漏洞细节。

Pull Request 请提交到对应维护分支，说明行为变化和测试结果。修改自动装配时，请覆盖默认行为、自定义 Bean 和上下文关闭。参阅[贡献约定](AGENTS.md)和 [CI 工作流](.github/workflows/verify.yml)。

### 许可证

项目源码使用 [Apache License 2.0](LICENSE)。第三方依赖遵循各自的许可证。
