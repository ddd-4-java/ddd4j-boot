<p align="center">
  <a href="https://github.com/ddd-4-java/ddd4j"><img src="assets/ddd4j-logo-v2.png" alt="Ddd4j" width="104"></a>
</p>

<h1 align="center">Ddd4j Boot</h1>

<p align="center">
  <strong>面向 Spring Boot 的领域驱动设计（DDD）与 CQRS 开发框架</strong>
</p>

<p align="center">
  <a href="pom.xml"><img src="https://img.shields.io/badge/Java-17-ED8B00" alt="Java 17"></a>
  <a href="pom.xml"><img src="https://img.shields.io/badge/Spring%20Boot-3.4.13-6DB33F" alt="Spring Boot 3.4.13"></a>
  <a href="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml?query=branch%3Amaster"><img src="https://github.com/ddd-4-java/ddd4j-boot/actions/workflows/verify.yml/badge.svg?branch=master" alt="Verify master"></a>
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

**Ddd4j Boot** 将 [Ddd4j](https://github.com/ddd-4-java/ddd4j) 的仓储、命令和领域事件接入 Spring Boot。现有应用可保留自己的父 POM、数据源和事务管理器，按需引入 Web、MyBatis-Plus、鉴权和消息适配器。

<p align="center">
  <img src="assets/ddd4j-boot-layers.svg" width="100%" alt="业务应用定义用例和事务，Ddd4j Boot 装配适配器，Ddd4j 提供领域契约">
</p>

> `master` 使用 JDK 17 和 Spring Boot 3.4.13。[快速开始](#quickstart)和[订单示例](#samples)对应本分支。新项目请按 [Spring Boot 版本](#versions) 选择维护线。[3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) 另有八个商品交易应用、持久化投影与可观测性模块。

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
| [Ddd4j](https://github.com/ddd-4-java/ddd4j/tree/feature/2.0.x) | 定义 Java 领域契约，提供持久化实现和 Spring 运行时支持 | `AggregateRoot`、`Repository`、`CommandBus`、`DomainEventPublisher` |

### 按业务复杂度选择

- **领域模型与仓储**　应用服务直接调用聚合。Spring 管理事务，仓储负责恢复和保存聚合。适合读写共用一套业务表的服务。
- **命令查询职责分离（CQRS）**　当写入流程和查询视图各自演进时，用 `CommandBus` 按类型分派命令。查询可以读取业务表，也可以读取独立投影。
- **事件溯源（ES）**　需要从历史事件重建聚合时，选用 Ddd4j 的 `EventStore` 和 `EventSourcingRepository`。普通仓储和 CQRS 均可独立使用。

<a id="features"></a>

## 2. 核心特性

- **仓储自动注册**　按 `Repository<M, ID>` 识别聚合类型。使用代理或间接继承时，请验证泛型能否被识别。
- **命令路由**　收集 `CommandExecutor` Bean，按命令类型构建默认总线。已有 `CommandBus` 实现可以直接接管路由。
- **Web 集成**　Spring MVC 与 WebFlux 模块可以共存。Spring 根据应用类型选择请求上下文、异常处理和拦截器。另有 Javalin 和 Vert.x 适配器。
- **数据访问**　为已有数据源装配 MyBatis-Plus 拦截器，支持分页、乐观锁和全表操作保护。
- **身份与数据权限**　Spring Security、Shiro 和 Sa-Token 可提供当前用户身份。数据权限模块通过 `DataScopeProvider` 获取业务授权范围。
- **事件与消息**　Spring 负责进程内事件，跨服务通信可选择 13 个消息适配器。订单示例单独实现 Outbox 派发。

<a id="versions"></a>

## 3. 版本兼容矩阵

下表链接到各维护线。请按应用的 Spring Boot 主次版本选取分支，精确版本见[维护线构建矩阵](https://github.com/ddd-4-java/ddd4j-boot/blob/3.4.x/config/consistency/ddd4j-boot-build-matrix.tsv)。

| Spring Boot 分支 | JDK | DDD4J | Maven |
| :--- | :---: | :---: | :---: |
| [2.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.3.x) · [2.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.4.x) · [2.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.5.x) · [2.6.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.6.x) · [2.7.x](https://github.com/ddd-4-java/ddd4j-boot/tree/2.7.x) | 8 | 1.0.x | 3 |
| [3.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.0.x) · [3.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.1.x) · [3.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.2.x) · [3.3.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.3.x) · [3.4.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.4.x) · [3.5.x](https://github.com/ddd-4-java/ddd4j-boot/tree/3.5.x) | 17 | 2.0.x | 3 |
| [4.0.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.0.x) · [4.1.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.1.x) · [4.2.x](https://github.com/ddd-4-java/ddd4j-boot/tree/4.2.x) | 21 | 3.0.x | 4 |

[根 POM](pom.xml) 使用 Ddd4j `2.0.x.20260630-SNAPSHOT`。`master` 与 `3.4.x` 共用 `3.4.x.20260630-SNAPSHOT` 坐标，源码和模块集合存在差异。从源码验证本分支时，请使用独立的 Maven 本地仓库。

<a id="quickstart"></a>

## 4. 快速开始

### 4.1 引入 BOM 和核心模块

在已有的 Spring Boot 3.4 项目中，保留原来的父 POM 和 Starter，把以下两部分合并到 `pom.xml`。Maven 需要能解析 `io.ddd4j.boot`、`io.ddd4j` 和 `io.github.easy4j` 的匹配快照。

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

[BOM](ddd4j-boot-bom/pom.xml) 管理部分集成模块的版本。`master` 的 BOM 未列入 `ddd4j-boot-core`，请像上面一样显式指定核心版本。核心模块引入 `ddd4j-core` 和 `ddd4j-runtime-spring`。

如果已能解析 Ddd4j 和 Easy4J，但缺少本分支的 Boot 快照，可以从本仓库根目录构建 BOM 和核心模块，安装到本地 Maven 仓库。

```bash
mvn -pl :ddd4j-boot-bom,:ddd4j-boot-core -am install
```

### 4.2 注册第一个命令

将以下类型放在应用服务所在的包中，并确保 Spring 能扫描到它。`supportedCommands()` 声明执行器可以处理的命令，`execute` 返回 `R<T>`。应用无需手动构建注册表。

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

在应用服务中通过构造函数注入 `CommandBus`，即可调用 `R<String> reply = bus.execute(new Ping());`。用 `reply.getData()` 读取结果，业务失败时通过 `getCode()` 和 `getMsg()` 获取详情。

<details>
<summary><strong>完整示例</strong> · 用两个文件跑通命令总线，无需数据库或 Docker</summary>

在空目录中创建以下两个文件。使用 JDK 17 和 Maven 3.9.16，确保 Maven 已能解析上述快照。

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

日志中出现 `Ping -> pong` 后，示例关闭 Spring 上下文并退出。

</details>

[仓储与命令总线配置](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) 负责收集执行器。

<a id="modules"></a>

## 5. Maven 模块

[根工程](pom.xml) 包含 11 个一级模块。下表按用途列出它们。引入依赖时，选择提供目标能力的 JAR。例如，接入 Kafka 使用 `ddd4j-boot-mq-kafka`，`ddd4j-boot-mq` 是聚合工程。

| 模块 | 用途 | 主要内容 |
| :--- | :--- | :--- |
| [ddd4j-boot-bom](ddd4j-boot-bom/pom.xml) | 应用依赖管理 | 统一 Boot 集成模块的版本 |
| [ddd4j-boot-dependencies](ddd4j-boot-dependencies/pom.xml) | 依赖基线 | Ddd4j 与第三方依赖管理 |
| [ddd4j-boot-parent](ddd4j-boot-parent/pom.xml) | 父工程 | 示例构建、插件和 BOM 导入 |
| [ddd4j-boot-core](ddd4j-boot-core) | 核心装配 | Spring 上下文、仓储、命令、领域事件 |
| [ddd4j-boot-web](ddd4j-boot-web) | Web 适配 | Spring MVC、WebFlux、Javalin、Vert.x |
| [ddd4j-boot-data](ddd4j-boot-data) | 数据访问 | 仓储适配、加解密、数据权限、外部服务与操作日志 |
| [ddd4j-boot-auth](ddd4j-boot-auth) | 认证与授权 | Spring Security、Shiro、Sa-Token、许可证 |
| [ddd4j-boot-cache](ddd4j-boot-cache) | 缓存配置 | 缓存属性绑定与 `CacheKit` 接入 |
| [ddd4j-boot-mq](ddd4j-boot-mq/pom.xml) | 消息通信 | 消息配置、序列化与消息适配器 |
| [ddd4j-boot-extensions](ddd4j-boot-extensions) | 技术扩展 | COLA、Dubbo、Jackson、PF4J、Excel、二维码等 |
| [ddd4j-boot-samples](ddd4j-boot-samples/README.md) | 示例工程 | 分层、交易、CQRS、鉴权、数据源与消息集成 |

<details>
<summary>展开查看 37 个框架 JAR 和 1 个 PF4J 依赖 POM</summary>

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

## 6. 自动装配与配置

本分支使用 [AutoConfiguration.imports](ddd4j-boot-core/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports) 声明候选配置。Spring Boot 再根据类路径、应用类型、配置属性和 Bean 判断哪些配置生效。以下开关可直接写入 `application.yml`。

| 配置项 | 默认值 | 生效条件与行为 |
| :--- | :--- | :--- |
| [`ddd4j.web.webflux.enabled`](ddd4j-boot-web/ddd4j-boot-web-webflux/src/main/java/io/ddd4j/boot/web/webflux/Ddd4jWebFluxAutoConfiguration.java) | `true` | 响应式应用且包含 WebFlux 类 |
| [`ddd4j.datascope.enabled`](ddd4j-boot-data/ddd4j-boot-data-datascope) | `true` | 使用 `DataScopeProvider` 提供校验，应用应配置自己的授权范围 |
| [`ddd4j.mq.enabled`](ddd4j-boot-mq/ddd4j-boot-mq-core/src/main/java/io/ddd4j/boot/mq/core/config/Ddd4jMQAutoConfiguration.java) | `false` | 启用消息核心配置，通过 `ddd4j.mq.broker` 选择适配器 |

Spring MVC 和 WebFlux 由应用类型选择。鉴权适配器按类路径生效，建议只引入一种，或显式提供 `SubjectProvider`。

### 6.1 选择持久化适配器

| 技术 | Maven 构件 | 默认装配条件 |
| :--- | :--- | :--- |
| MyBatis-Plus | [`ddd4j-boot-data-mybatis`](ddd4j-boot-data/ddd4j-boot-data-mybatis/src/main/java/io/ddd4j/boot/data/mybatis/Ddd4jMybatisAutoConfiguration.java) | 存在 `DataSource`，应用未声明自己的 `MybatisPlusInterceptor` |

[仓储装配器](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) 解析具体实现的泛型接口。事务内应复用 Spring 管理的 Mapper。

<a id="samples"></a>

## 7. 示例工程

本分支的[示例工程](ddd4j-boot-samples/README.md) 包含 25 个模块。使用 [订单示例](ddd4j-boot-samples/ddd4j-boot-sample-order/pom.xml) 前，Maven 需要能解析同代的 `ddd4j-sample-order-application`、`ddd4j-sample-order-jdbc`、`ddd4j-sample-order-kafka` 和 `ddd4j-sample-order-redis`。默认使用内存实现，`postgres` 配置使用 PostgreSQL、Redis 和 Kafka。

- [订单接口](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) · [创建与读取订单测试](ddd4j-boot-samples/ddd4j-boot-sample-order/src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java)
- [分层示例](ddd4j-boot-samples/ddd4j-boot-sample-layered) · [项目布局](docs/guides/project-layout.md) · [全部示例模块](ddd4j-boot-samples/pom.xml)
- [Spring Security](ddd4j-boot-samples/ddd4j-boot-sample-auth-security) · [Shiro](ddd4j-boot-samples/ddd4j-boot-sample-auth-shiro) · [Sa-Token](ddd4j-boot-samples/ddd4j-boot-sample-auth-satoken)

需要对照 Spring MVC 与 WebFlux 的交易、投影与鉴权实现时，使用 [3.4.x 商品交易指南](https://github.com/ddd-4-java/ddd4j-boot/blob/3.4.x/ddd4j-boot-samples/CATALOG.md)。

<a id="build"></a>

## 8. 构建与测试

本分支自带 [Maven 3.8.1 Wrapper](.mvn/wrapper/maven-wrapper.properties)。以下命令使用 Maven 3.9.16 和 JDK 17，在仓库根目录执行。

| 目标 | 命令 |
| :--- | :--- |
| 核心与消息测试 | `mvn -pl :ddd4j-boot-core,:ddd4j-boot-mq-core -am test` |
| 订单测试 | `mvn -pl :ddd4j-boot-sample-order -am test` |

- **Bean 未装配**　使用 `--debug` 启动应用，在条件评估报告中查找对应自动配置类，核对实际依赖、开关与候选 Bean。
- **快照无法解析**　核对 Maven 仓库权限、快照版本和订单示例依赖。

<a id="docs"></a>

## 9. 文档与社区

- **框架与迁移**　[Ddd4j](https://github.com/ddd-4-java/ddd4j) · [3.4.x 迁移指南](docs/migration-3.4x-2.0x.md)
- **开发指南**　[MVC 请求流程](docs/guides/webmvc-flow.md) · [WebFlux 请求流程](docs/guides/webflux-flow.md) · [Sa-Token](docs/guides/auth-satoken.md)
- **概念与图解**　[DDD 思维导图](docs/concepts/DDD%20思维导图.md) · [CQRS 思维导图](docs/concepts/CQRS%20思维导图.md) · [架构图](docs/concepts/ddd4j-boot.png) · [CQRS 图解](docs/concepts/cqrs-overview.png)

<a id="contributing"></a>

### 参与贡献

欢迎提交文档改进、复现用例和适配器修复。在 [Issues](https://github.com/ddd-4-java/ddd4j-boot/issues) 中提供分支、JDK、最小复现步骤和预期行为。请勿公开凭据或未披露的漏洞细节。

Pull Request 请提交到对应维护分支，说明行为变化和测试结果。修改自动装配时，请覆盖默认行为、自定义 Bean 和上下文关闭。参阅[贡献约定](AGENTS.md)和 [CI 工作流](.github/workflows/verify.yml)。

### 许可证

项目源码使用 [Apache License 2.0](LICENSE)。第三方依赖遵循各自的许可证。
