<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="Ddd4j" width="104"></a>
</p>

<h1 align="center">Ddd4j Boot</h1>

<p align="center">
  <strong>面向 Spring Boot 的领域驱动设计（DDD）与 CQRS 开发框架</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-8-ED8B00" alt="Java 8"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-2.7.18-6DB33F" alt="Spring Boot 2.7.18"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml?query=branch%3A2.7.x"><img src="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml/badge.svg?branch=2.7.x" alt="Verify 2.7.x"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-Apache%202.0-2563EB" alt="Apache License 2.0"></a>
</p>

<p align="center">
  <a href="README.en.md">English</a> ·
  <a href="#architecture">项目架构</a> ·
  <a href="#versions">版本选择</a> ·
  <a href="#quickstart">快速开始</a> ·
  <a href="#modules">模块</a> ·
  <a href="#configuration">自动装配</a> ·
  <a href="#samples">示例</a> ·
  <a href="#docs">文档</a> ·
  <a href="#contributing">参与贡献</a>
</p>

**Ddd4j Boot** 把 [Ddd4j](https://github.com/ddd-4-java/ddd4j) 的领域模型、仓储和事件接入 Spring Boot。你可以保留现有的 Spring Boot 父工程、数据源和事务管理方式，先接入一个领域模块，再按业务需要引入命令总线、读模型和可靠消息。

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="业务应用定义用例和事务，Ddd4j Boot 装配适配器，Ddd4j 提供领域契约">
</p>

> 当前分支 **`2.7.x`** 使用 **JDK 8** 和 **Spring Boot 2.7.18**。在已有应用中[通过 BOM 接入](#quickstart)，或从[示例工程](#samples)查看完整的业务实现。其他版本请查看[兼容矩阵](#versions)。

<a id="architecture"></a>

## 1. 项目定位与架构

在一个普通的 Spring Boot 服务中，应用服务通过仓储加载聚合，调用领域方法，再在同一个事务中保存变更。Ddd4j Boot 负责把仓储代理、命令执行器和事件发布器接入 Spring 的生命周期。领域模型只需表达业务规则。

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

| 层次 | 职责 | 典型接口与实现 |
| :--- | :--- | :--- |
| 业务应用 | 定义用例、聚合边界、权限策略和事务范围 | 应用服务、聚合、仓储实现 |
| [Ddd4j Boot](ddd4j-boot-core) | 根据类路径、配置和已有 Bean 选择适配器，管理注册与解绑 | `Ddd4jCoreAutoConfiguration`、`Ddd4jRepositoryAutoConfiguration` |
| [Ddd4j](https://github.com/ddd-4-java/ddd4j/tree/feature/1.0.x) | 定义 Java 领域契约，提供持久化实现和 Spring 运行时支持 | `AggregateRoot`、`Repository`、`CommandBus`、`DomainEventPublisher` |

### 按业务复杂度选择

- **领域模型与仓储**　应用服务直接调用聚合。Spring 管理事务，仓储负责恢复和保存聚合。适合读写共用一套业务表的服务。
- **命令查询职责分离（CQRS）**　当写入流程和查询视图各自演进时，用 `CommandBus` 按类型分派命令。查询可以读取业务表，也可以读取独立投影。
- **事件溯源（ES）**　需要从历史事件重建聚合时，选用 Ddd4j 的 `EventStore` 和 `EventSourcingRepository`。普通仓储和 CQRS 均可独立使用。下文的商品交易示例从业务表重建投影。

<a id="features"></a>

## 2. 核心特性

- **仓储自动注册**　从 `Repository<M, ID>` 解析聚合类型，保留 Spring 事务代理。应用上下文关闭时自动解除本次绑定。
- **命令路由**　收集 `CommandExecutor` Bean，按命令类型构建默认总线。已有 `CommandBus` 实现可以直接接管路由。
- **Web 集成**　Spring MVC 与 WebFlux 模块可以共存。Spring 根据应用类型选择请求上下文、异常处理和拦截器。另有 Javalin 和 Vert.x 适配器。
- **持久化**　提供原生 MyBatis、MyBatis-Plus、JPA 和 R2DBC 集成，复用应用已有的数据源或连接工厂。
- **身份与数据权限**　Spring Security、Shiro 和 Sa-Token 可提供当前用户身份。数据权限模块通过 `DataScopeProvider` 获取业务授权范围。
- **事件与消息**　通过 Spring 发布进程内领域事件。跨进程投递可选择 13 个消息适配器，并按需接入基于 JPA 的 Outbox 与 Inbox。
- **可观测性**　用 MDC 和 TTL 传播追踪上下文，出站请求可携带 W3C 追踪头。用 Micrometer 或 OpenTelemetry 记录投影处理量、耗时与错误。

<a id="versions"></a>

## 3. 版本兼容矩阵

按应用的 Spring Boot 主次版本选择同名分支。各分支使用对应的 Maven Wrapper，精确版本见[构建矩阵](config/consistency/ddd4j-boot-build-matrix.tsv)。

| Spring Boot 分支 | JDK | DDD4J | Maven |
| :--- | :---: | :---: | :---: |
| [2.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.3.x) · [2.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.4.x) · [2.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.5.x) · [2.6.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.6.x) · [2.7.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.7.x) | 8 | 1.0.x | 3 |
| [3.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.0.x) · [3.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.1.x) · [3.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.2.x) · [3.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.3.x) · [3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) · [3.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.5.x) | 17 | 2.0.x | 3 |
| [4.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.0.x) · [4.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.1.x) · [4.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.2.x) | 21 | 3.0.x | 4 |

本分支使用 Spring Framework `5.3.39`。[根 POM](pom.xml) 中的 Ddd4j `1.0.x.20260630-SNAPSHOT` 和 Ddd4j Boot `2.7.x.20260630-SNAPSHOT` 均为开发快照。升级前请阅读 [JDK 8 至 17 迁移](docs/migration/jdk8-to-jdk17.md)，发布要求见[生产发布验收](docs/production-verification.md)。

<a id="quickstart"></a>

## 4. 快速开始

### 4.1 引入 BOM 和核心模块

在已有的 Spring Boot 2.7 项目中，保留原来的父 POM 和 Starter，把以下两部分合并到 `pom.xml`。Maven 需要能解析 `io.ddd4j.boot`、`io.ddd4j` 和 `io.github.easy4j` 的匹配快照。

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

[BOM](ddd4j-boot-bom/pom.xml) 管理版本。`ddd4j-boot-core` 引入 `ddd4j-core` 和 `ddd4j-runtime-spring`，提供仓储、命令总线与领域事件的自动装配。已有 MVC 应用可以再加入 `ddd4j-boot-web-webmvc`，响应式应用可加入 `ddd4j-boot-web-webflux`。保留应用原有的 Web Starter。

如果已能解析 Ddd4j 和 Easy4J，但缺少本分支的 Boot 快照，可以从本仓库根目录构建 BOM 和核心模块，安装到本地 Maven 仓库。

```bash
./mvnw -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

### 4.2 注册第一个命令

将以下类型放在应用服务所在的包中，并确保 Spring 能扫描到它。`supportedCommands()` 声明执行器可以处理的命令，`execute` 返回 `R<T>`。应用无需手动构建注册表。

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

在应用服务中通过构造函数注入 `CommandBus`，即可调用 `R<String> reply = bus.execute(new Ping());`。用 `reply.getData()` 读取结果，业务失败时通过 `getCode()` 和 `getMsg()` 获取详情。

<details>
<summary><strong>完整示例</strong> · 用两个文件跑通命令总线，无需数据库或 Docker</summary>

在空目录中创建以下两个文件。使用 JDK 8 和 Maven 3.9.16，确保 Maven 已能解析上述快照。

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

日志中出现 `Ping -> pong` 后，示例关闭 Spring 上下文并退出。设置 `ddd4j.enabled=false` 后，示例会因找不到 `CommandBus` 而失败，说明总线来自自动装配。

</details>

业务中的命令通常委托给应用服务。参考 [CatalogCommands](ddd4j-boot-samples/ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/executor/CatalogCommands.java) 和 [Spring 配置](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-cqrs/src/main/java/io/ddd4j/boot/sample/catalog/CatalogCqrsConfiguration.java)。

<a id="modules"></a>

## 5. Maven 模块

[根工程](pom.xml) 包含 12 个一级模块。下表按用途列出它们。引入依赖时，选择提供目标能力的 JAR。例如，接入 Kafka 使用 `ddd4j-boot-mq-kafka`，`ddd4j-boot-mq` 是聚合工程。

| 模块 | 用途 | 主要内容 |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | 应用依赖管理 | 统一 Boot 集成模块的版本 |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | 依赖基线 | Ddd4j 与第三方依赖管理 |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | 父工程 | 示例构建、插件和 BOM 导入 |
| [ddd4j-boot-core](ddd4j-boot-core) | 核心装配 | Spring 上下文、仓储、命令、领域事件与投影 |
| [ddd4j-boot-web](ddd4j-boot-web) | Web 适配 | Spring MVC、WebFlux、Javalin、Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | 数据访问 | 仓储适配、加解密、数据权限、外部服务与操作日志 |
| [ddd4j-boot-auth](ddd4j-boot-auth) | 认证与授权 | Spring Security、Shiro、Sa-Token、许可证 |
| [ddd4j-boot-cache](ddd4j-boot-cache) | 缓存配置 | 缓存属性绑定与 `CacheKit` 接入 |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | 消息通信 | 消息配置、序列化、可靠投递与消息适配器 |
| [ddd4j-boot-observability](ddd4j-boot-observability/README.md) | 可观测性 | 链路追踪与投影指标 |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | 技术扩展 | COLA、Dubbo、Jackson、PF4J、Excel、二维码等 |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | 示例工程 | 分层、交易、CQRS、鉴权、数据源与消息集成 |

<details>
<summary>展开查看 42 个框架 JAR 的完整构件名</summary>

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

## 6. 自动装配与配置

本分支使用 [AutoConfiguration.imports](ddd4j-boot-core/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports) 声明候选配置。Spring Boot 再根据类路径、应用类型、配置属性和 Bean 判断哪些配置生效。以下开关可直接写入 `application.yml`。

| 配置项 | 默认值 | 生效条件与行为 |
| :--- | :--- | :--- |
| [`ddd4j.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) | `true` | 启用核心上下文桥接、仓储和命令总线。数据与消息适配器还有各自的条件 |
| [`ddd4j.web.mvc.enabled`](ddd4j-boot-web/ddd4j-boot-web-webmvc/src/main/java/io/ddd4j/boot/web/webmvc/Ddd4jWebMvcAutoConfiguration.java) | `true` | 核心开启、Servlet 应用且包含 MVC 类 |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | 核心开启、响应式应用且包含 WebFlux 类 |
| [`ddd4j.auth.provider`](ddd4j-boot-auth) | 按类路径匹配 | 同时引入多个适配器时，显式选择 `security`、`shiro` 或 `satoken` |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope/src/main/java/io/ddd4j/boot/data/datascope/Ddd4jDataScopeAutoConfiguration.java) | `true` | 可唯一确定 `DataScopeProvider` 时提供数据权限校验器 |
| [`ddd4j.cache.enabled`](ddd4j-boot-cache/src/main/java/io/ddd4j/boot/cache/Ddd4jCacheAutoConfiguration.java) | `true` | 绑定缓存属性。业务通过 `CacheKit.register(biz, cache)` 注册缓存实例 |
| [`ddd4j.projection.durable.enabled`](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jProjectionAutoConfiguration.java) | `false` | 启用 JPA 持久化投影，需配置事件读取与检查点服务 |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | 启用消息核心配置，通过 `ddd4j.mq.broker` 选择适配器 |
| [`ddd4j.mq.reliable.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jReliableDeliveryAutoConfiguration.java) | `false` | 需同时启用核心和 MQ，并提供 JPA 相关依赖 |
| [`ddd4j.observability.tracing.enabled`](ddd4j-boot-observability/src/main/java/io/ddd4j/boot/observability/Ddd4jObservabilityAutoConfiguration.java) | `false` | 启用上下文传播，不创建远端导出器。投影指标由 `ddd4j.observability.projection.enabled` 控制 |

例如，已有 Spring MVC 服务引入了多种认证适配器，想用 Spring Security 提供当前身份，并将消息功能留到后续接入，可以这样配置。

```yaml
ddd4j:
  auth:
    provider: security
  mq:
    enabled: false
```

`provider` 选择身份来源。登录方式、接口访问规则和租户授权仍由业务应用配置。

### 6.1 选择持久化适配器

| 技术 | Maven 构件 | 默认装配条件 |
| :--- | :--- | :--- |
| MyBatis | [`ddd4j-boot-data-mybatis-native`](ddd4j-boot-data/ddd4j-boot-data-mybatis-native/src/main/java/io/ddd4j/boot/data/mybatis/nativeapi/Ddd4jNativeMybatisAutoConfiguration.java) | 存在 `DataSource`，类路径中没有 `MybatisPlusInterceptor` |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | 存在 `DataSource`，应用未声明自己的 `MybatisPlusInterceptor` |
| JPA | [`ddd4j-boot-data-jpa`](ddd4j-boot-data/ddd4j-boot-data-jpa/src/main/java/io/ddd4j/boot/data/jpa/Ddd4jJpaAutoConfiguration.java) | 根据唯一候选 `EntityManagerFactory` 创建 `JpaRepositoryScope` |
| R2DBC | [`ddd4j-boot-data-r2dbc`](ddd4j-boot-data/ddd4j-boot-data-r2dbc/src/main/java/io/ddd4j/boot/data/r2dbc/Ddd4jR2dbcAutoConfiguration.java) | 根据唯一候选 `ConnectionFactory` 创建 `R2dbcTransactions` |

[仓储装配器](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) 从实现类读取泛型信息，将符合条件的单例仓储以 Spring 代理的形式注册。事务内的仓储应复用受管资源。使用 MyBatis 时，通过 Spring 管理的 Mapper 写入，避免在同一用例内另开会话提交。

### 6.2 领域事件、投影与可靠消息

| 需求 | 实现方式 |
| :--- | :--- |
| 通知进程内订阅者 | [Spring 事件发布器](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jCoreAutoConfiguration.java) 把领域事件交给 Spring。需要提交后通知时，由应用明确指定发布时机 |
| 可恢复地更新读模型 | 提供 `ProjectionService` 和 `EventChunkReader`，按业务节奏调用 `ProjectionRunner.runOnce(view)`。视图和检查点在同一事务中提交或[一起回滚](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jProjectionTransactionTest.java) |
| 向其他服务可靠投递 | 应用在业务事务中显式写入 Outbox，提交后由派发器发送。消费端通过 Inbox [按消费者去重](ddd4j-boot-mq/ddd4j-boot-mq-core/src/test/java/io/ddd4j/boot/mq/core/config/Ddd4jReliableDeliveryTransactionTest.java) |

后两种方式需要 JPA（`javax.persistence`）和事务管理器。持久化投影使用 `io.ddd4j:ddd4j-data-event-store-jpa`，可靠消息使用 `io.ddd4j:ddd4j-data-mq-store-jpa`。派发器还需 `MQOutboxSender`。应用负责触发执行和重试。详见[投影配置与指标](ddd4j-boot-observability/README.md)。

<a id="samples"></a>

## 7. 示例工程

[示例工程](ddd4j-boot-samples/README.md) 覆盖分层开发、认证授权、消息集成和完整的商品交易。商品交易部分由 **12 个共享模块和 8 个可独立启动的应用**组成。两个 Web 技术栈使用相同的领域模型，分别演示同步事务和响应式事务。

| 场景 | Spring MVC | WebFlux |
| :--- | :--- | :--- |
| 商品与订单 | [webmvc](ddd4j-boot-samples/ddd4j-boot-sample-webmvc) `mybatis local` | [webflux](ddd4j-boot-samples/ddd4j-boot-sample-webflux) `r2dbc local` |
| CQRS | [webmvc-cqrs](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-cqrs) `mybatis cqrs` | [webflux-cqrs](ddd4j-boot-samples/ddd4j-boot-sample-webflux-cqrs) `r2dbc cqrs` |
| Shiro | [webmvc-shiro](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-shiro) `jpa shiro` | [webflux-shiro](ddd4j-boot-samples/ddd4j-boot-sample-webflux-shiro) `r2dbc shiro` |
| Sa-Token | [webmvc-satoken](ddd4j-boot-samples/ddd4j-boot-sample-webmvc-satoken) `mybatisplus satoken` | [webflux-satoken](ddd4j-boot-samples/ddd4j-boot-sample-webflux-satoken) `r2dbc satoken` |

Spring MVC 可以切换 MyBatis、MyBatis-Plus 和 JPA。WebFlux 使用 R2DBC。[Panache](ddd4j-boot-samples/ddd4j-boot-sample-infrastructure-panache) 单独验证映射和索引，不参与八个应用的启动。

### 7.1 运行示例

准备 JDK 8、Git、Bash、Docker、OpenSSL、unzip 和 curl 7.55+。在仓库根目录打包一个入口，表中标注的是[启动脚本](ddd4j-boot-samples/run-catalog.sh)的两个参数。以 Spring MVC 和 MyBatis 为例。

```bash
git clone --branch 2.7.x --single-branch https://github.com/ddd-4-java/ddd4j-boot.git
cd ddd4j-boot
./mvnw -pl :ddd4j-boot-sample-webmvc -am package -DskipTests
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

脚本启动临时 MySQL 8.4 并将应用绑定到 `127.0.0.1:8080`。在另一终端按[第一笔订单](ddd4j-boot-samples/CATALOG.md#第一笔订单)创建商品、下单并确认支付。相同支付请求重试返回 `200`，用同一幂等键修改金额返回 `409`，其他租户读取订单返回 `404`。

<details>
<summary>展开查看 HTTP 请求与预期结果</summary>

在新启动的实例上执行一次。订单 `T001` 购买两件单价 1,250 分的商品，服务端计算总价。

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

预期状态码依次为 `201 201 200 200 404`。`grossAmountCent` 为 `2500`，订单状态从 `AWAITING_PAYMENT` 变为 `CONFIRMED`。MVC 将业务字段放在 `data` 下，WebFlux 直接返回顶层字段。继续在同一终端修改金额，验证 `409`。

```bash
post_trade "$base/orders/T001/payment" \
  -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2501}'
```

</details>

按 `Ctrl+C` 退出并清理临时库。切换到响应式 CQRS 后，重新创建商品和订单，再[比较直接查询与投影查询](ddd4j-boot-samples/CATALOG.md#比较当前订单和投影)。

```bash
./mvnw -pl :ddd4j-boot-sample-webflux-cqrs -am package -DskipTests
./ddd4j-boot-samples/run-catalog.sh r2dbc cqrs
```

`local` 和 `cqrs` 仅供本地演示，未启用登录校验。鉴权示例请先[设置角色口令](ddd4j-boot-samples/CATALOG.md#shiro-与-sa-token)。

### 7.2 从示例到业务项目

沿着 [HTTP 入口](ddd4j-boot-samples/ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/CatalogController.java) → [应用服务](ddd4j-boot-samples/ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/CatalogService.java) → [订单聚合](ddd4j-boot-samples/ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/model/TradeOrder.java) 阅读一笔交易。领域层维护订单状态与金额约束，基础设施实现仓储，启动模块选择数据库和事务管理器。

- **分层与依赖方向**　[COLA 架构测试](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/CatalogArchitectureTest.java) · [四种项目目录设计](docs/guides/project-layout.md) · [分层示例](ddd4j-boot-samples/ddd4j-boot-sample-layered/README.md)
- **事务与一致性**　[Spring 事务边界](ddd4j-boot-samples/ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/SpringCatalogTransactions.java) · [支付重试](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/CatalogTradeTest.java) · [R2DBC 取消回滚](ddd4j-boot-samples/ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/R2dbcCatalogTest.java) · [订单与 Outbox 同事务](ddd4j-boot-samples/ddd4j-boot-sample-app/src/test/java/io/ddd4j/boot/sample/trade/app/integration/ReliableOrderEndToEndTest.java)
- **其他集成**　[独立订单示例](ddd4j-boot-samples/ddd4j-boot-sample-order/README.md) · [Spring Security](ddd4j-boot-samples/ddd4j-boot-sample-auth-security) · [全部示例模块](ddd4j-boot-samples/pom.xml)

<a id="build"></a>

## 8. 构建与测试

在仓库根目录执行。核心和消息模块的单元测试无需启动示例应用。完整构建需要 Docker，八组 HTTP 验收还需 Python 3.9+。

| 目标 | 命令 |
| :--- | :--- |
| 验证仓储、命令总线、投影和可靠消息 | `./mvnw -pl :ddd4j-boot-core,:ddd4j-boot-mq-core -am test` |
| 构建并验证全部模块 | `./mvnw clean verify` |
| 构建并运行八组 HTTP 场景 | `python3 scripts/verify_catalog_baseline.py` |
| 检查生产发布条件 | `bash scripts/verify-production.sh` |

- **快照无法解析**　核对 Maven 仓库权限和版本。若相邻 `../ddd4j` 的 `revision` 与本仓 `ddd4j.version` 一致，运行 `python3 scripts/verify_catalog_baseline.py --upstream` 可先将所需底座模块安装到本地 Maven 仓库，再验收示例。
- **Bean 未装配**　使用 `--debug` 启动应用，在条件评估报告中查找对应自动配置类，核对实际依赖、开关与候选 Bean。
- **示例启动失败**　确认所选应用已生成 `target/<artifactId>-exec.jar`。若端口被占用，在启动命令前加 `SERVER_PORT=18080` 并同步修改请求端口。

CVE 扫描使用单独的 JDK 17，请将 `DDD4J_CVE_JAVA_HOME` 指向该 JDK。构建继续使用 JDK 8。

[发布验收](docs/production-verification.md) 需要干净的工作区和安全注入的 `NVD_API_KEY`。检查范围包括依赖收敛、软件物料清单（SBOM）、许可证和 CVE。该命令不会发布构件。

<a id="docs"></a>

## 9. 文档与社区

- **框架与迁移**　[Ddd4j](https://github.com/ddd-4-java/ddd4j) · [JDK 8 至 17 迁移](docs/migration/jdk8-to-jdk17.md) · [数据权限迁移](ddd4j-boot-data/ddd4j-boot-data-datascope/README.md)
- **开发指南**　[MVC 请求流程](docs/guides/webmvc-flow.md) · [WebFlux 请求流程](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- **概念与图解**　[DDD 思维导图](docs/concepts/DDD%20思维导图.md) · [CQRS 思维导图](docs/concepts/CQRS%20思维导图.md) · [架构图](docs/concepts/ddd4j-boot.png) · [CQRS 图解](docs/concepts/cqrs-overview.png)

<a id="contributing"></a>

### 参与贡献

欢迎提交文档改进、复现用例和适配器修复。在 [Issues](https://github.com/ddd-4-java/ddd4j-boot/issues) 中提供分支、JDK、最小复现步骤和预期行为。请勿公开凭据或未披露的漏洞细节。

Pull Request 请提交到对应维护分支，说明行为变化和测试结果。修改自动装配时，请覆盖默认行为、自定义 Bean 和上下文关闭。参阅[贡献约定](AGENTS.md)和 [CI 工作流](.github/workflows/verify.yml)。

### 许可证

项目源码使用 [Apache License 2.0](LICENSE)。第三方依赖遵循各自的许可证。
