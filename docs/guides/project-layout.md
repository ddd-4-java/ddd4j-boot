# DDD 项目目录设计参考

[中文首页](../../README.md) · [English](../../README.en.md) · [可运行的示例](../../ddd4j-boot-samples/README.md)

这四份目录展示从单个 Java 包到多模块 Maven 工程的设计选择。目录名和类名用于说明职责。查找本仓库的真实模块时，请以[示例聚合 POM](../../ddd4j-boot-samples/pom.xml) 为准。

**Choosing a layout** — Start with packages when one service owns a use case. Split modules when you need to enforce dependency boundaries or swap adapters. The four trees below are illustrative. See the [sample POM](../../ddd4j-boot-samples/pom.xml) for the actual module list.

## 核心领域的四层结构 · Domain layers

依赖方向为 `interfaces → application → domain ← infrastructure`。接口层转换协议，应用层组织用例和事务。领域层维护业务规则并定义仓储接口，基础设施层实现这些接口。例如，订单聚合可以判断金额是否正确，无需知道数据保存在 MySQL 还是内存中。

```text
ddd4j/
├── src/main/java/io/ddd4j/boot/core
│   │
│   ├── domain/                # 领域层（核心，无外部依赖）
│   │   ├── model/             # 领域模型
│   │   │   ├── entity/        # 实体（Entity）- 有唯一标识的业务对象
│   │   │   ├── vo/            # 值对象（Value Object）- 不可变的描述性对象
│   │   │   └── aggregate/     # 聚合根（Aggregate Root）- 一致性边界
│   │   ├── event/             # 领域事件（Domain Event）- 业务事实的表达
│   │   ├── repository/        # 仓储接口（Repository）- 持久化抽象
│   │   └── service/           # 领域服务（Domain Service）- 跨聚合的业务逻辑
│   │
│   ├── application/           # 应用层（用例编排层）
│   │   ├── command/           # 命令对象（Command）- CQRS 写操作输入
│   │   ├── query/             # 查询对象（Query）- CQRS 读操作输入
│   │   ├── dto/               # 数据传输对象（DTO）- 跨层数据传输
│   │   ├── service/           # 应用服务（Application Service）- 用例编排、事务边界
│   │   └── mapper/            # 对象映射器 - DTO 与领域对象转换
│   │
│   ├── interfaces/            # 接口层（用户接口层/适配器层）
│   │   ├── web/               # Web 接口适配器（REST API、GraphQL 等）
│   │   └── facade/            # 外部服务接口（RPC、消息监听等）
│   │
│   └── infrastructure/        # 基础设施层（技术实现层）
│       ├── persistence/       # 持久化实现（MyBatis、JPA 等）
│       ├── messaging/         # 消息中间件实现（Kafka、RabbitMQ 等）
│       ├── acl/               # 防腐层实现（Anti-Corruption Layer）- 外部系统适配
│       └── config/            # 技术配置类
│
└── src/main/resources/
```

## 可复用组件 · Reusable component

只有组件本身包含业务规则时，才需要为它划分领域层和应用层。单纯的 Spring 适配器可以直接提供配置属性、自动装配类及对应测试。可对照 [Boot 核心模块](../../ddd4j-boot-core) 理解自动装配的职责。

```text
ddd4j-boot-example/
├── src/main/java/io/ddd4j/boot/example
│   ├── application/           # 应用层
│   │   ├── command/           # 命令对象
│   │   ├── dto/               # 数据传输对象
│   │   ├── service/           # 应用服务
│   │   └── mapper/            # DTO与领域对象映射
│   ├── domain/                # 领域层
│   │   ├── model/             # 领域模型
│   │   │   ├── entity/        # 实体
│   │   │   ├── vo/            # 值对象
│   │   │   └── aggregate/     # 聚合根
│   │   ├── event/             # 领域事件
│   │   ├── repository/        # 仓储接口
│   │   └── service/           # 领域服务
│   ├── infrastructure/        # 基础设施层
│   │   ├── persistence/       # 持久化实现
│   │   ├── messaging/         # 消息组件
│   │   ├── acl/               # 防腐层
│   │   └── config/            # 配置类
│   └── interfaces/            # 用户接口层
│       ├── web/               # REST接口
│       └── facade/            # 外部服务接口
└── src/main/resources/
```

## 单个订单服务 · Package layout

一个团队维护、一起发布的服务可以先按包分层。按 COLA 的职责划分，依赖方向为 `adapter → app → domain ← infrastructure`。例如，订单聚合维护订单明细的一致性，应用服务协调保存，消息适配器负责向外传递事件。

```text
order-service/  (Maven项目根目录)
├─ src/
│   └─ main/
│       ├─ java/
│       │   └─ com/
│       │       └─ example/
│       │           └─ order/
│       │               ├─ adapter/                     # 适配层
│       │               │   ├─ web/
│       │               │   │   ├─ OrderController.java  # REST API控制器
│       │               │   │   └─ OrderDetailController.java
│       │               │   └─ mq/                      # 消息监听器
│       │               │       └─ OrderEventListener.java
│       │               │
│       │               ├─ client/                      # 接口层（对外API）
│       │               │   ├─ api/                     # 服务接口定义
│       │               │   │   ├─ OrderServiceI.java    # 接口声明
│       │               │   │   └─ OrderQueryServiceI.java
│       │               │   └─ dto/                     # 数据传输对象
│       │               │       ├─ command/
│       │               │       │   ├─ CreateOrderCmd.java
│       │               │       │   └─ CancelOrderCmd.java
│       │               │       ├─ query/
│       │               │       │   └─ OrderQry.java
│       │               │       └─ data/
│       │               │           ├─ OrderDTO.java     # 返回给前端的数据
│       │               │           └─ OrderDetailDTO.java
│       │               │
│       │               ├─ app/                         # 应用层（用例编排）
│       │               │   ├─ executor/                # 用例执行器（事务边界）
│       │               │   │   ├─ CreateOrderCmdExe.java
│       │               │   │   ├─ CancelOrderCmdExe.java
│       │               │   │   └─ OrderQryExe.java
│       │               │   └─ service/                 # 服务实现（非必须）
│       │               │       └─ OrderServiceImpl.java # 实现Client层的接口
│       │               │
│       │               ├─ domain/                      # 领域层（核心业务）
│       │               │   ├─ model/                   # 领域模型（充血模型）
│       │               │   │   ├─ entity/
│       │               │   │   │   ├─ Order.java       # 订单实体（含业务逻辑）
│       │               │   │   │   ├─ OrderItem.java   # 订单项值对象
│       │               │   │   │   └─ OrderStatus.java # 枚举
│       │               │   │   └─ aggregate/           # 聚合根（若复杂领域）
│       │               │   │       └─ OrderAggregate.java
│       │               │   ├─ service/                 # 领域服务
│       │               │   │   └─ OrderDomainService.java # 跨实体的业务逻辑
│       │               │   ├─ gateway/                 # 领域网关接口
│       │               │   │   ├─ OrderGateway.java    # 仓储接口
│       │               │   │   └─ InventoryGateway.java # 防腐层接口
│       │               │   └─ event/                   # 领域事件定义
│       │               │       └─ OrderCreatedEvent.java
│       │               │
│       │               └─ infrastructure/              # 基础设施层
│       │                   ├─ config/                  # 配置类
│       │                   │   ├─ WebConfig.java
│       │                   │   └─ MybatisConfig.java
│       │                   ├─ persistence/             # 持久化实现
│       │                   │   ├─ mapper/              # MyBatis Mapper
│       │                   │   │   └─ OrderMapper.java
│       │                   │   ├─ dataobject/          # 数据库实体DO
│       │                   │   │   └─ OrderDO.java
│       │                   │   └─ converter/           # 转换器
│       │                   │       └─ OrderConverter.java # DO<->Entity转换
│       │                   ├─ gatewayimpl/             # 网关实现
│       │                   │   ├─ OrderGatewayImpl.java
│       │                   │   └─ InventoryGatewayImpl.java
│       │                   ├─ mq/                      # 消息中间件实现
│       │                   │   └─ RocketMQProducer.java
│       │                   └─ external/                # 外部服务调用
│       │                       └─ InventoryClient.java # 调用库存服务
│       │
│       └─ resources/
│           ├─ mapper/                                  # MyBatis XML
│           │   └─ OrderMapper.xml
│           ├─ application.yml
│           └─ logback-spring.xml
│
├─ pom.xml
├─ README.md
└─ .gitignore
```

## 多模块业务系统 · Maven modules

当多个入口复用领域规则、同一仓储有多种实现，或需要通过 Maven 约束依赖方向时，可以拆出独立模块。将契约放在 `client` 中，在启动模块选择适配器并完成装配。多个模块仍可以打包成一个应用。

对照本仓库的 [Spring MVC 启动模块](../../ddd4j-boot-samples/ddd4j-boot-sample-webmvc/pom.xml) 和 [WebFlux 启动模块](../../ddd4j-boot-samples/ddd4j-boot-sample-webflux/pom.xml)，两者复用了相同的[交易模型](../../ddd4j-boot-samples/ddd4j-boot-sample-domain)。仓库内部构建沿用 [ddd4j-boot-parent](../../ddd4j-boot-parent/pom.xml)，已有应用可以[直接导入 BOM](../../README.md#quickstart)。

```text
cola-platform/  (Maven父工程)
├─ start/                          # 启动模块（Spring Boot入口）
│   ├─ src/main/java/
│   │   └─ com/example/platform/
│   │       └─ PlatformApplication.java  # 主启动类
│   ├─ src/main/resources/
│   │   └─ application.yml         # 主配置文件
│   └─ pom.xml                     # 依赖其他所有模块
│
├─ adapter/                        # 适配层模块
│   ├─ src/main/java/
│   │   └─ com/example/platform/adapter/
│   │       ├─ web/                # Web适配器
│   │       ├─ mq/                 # 消息适配器
│   │       └─ rpc/                # RPC适配器
│   └─ pom.xml                     # 依赖client、app模块
│
├─ client/                         # 接口层模块（独立JAR）
│   ├─ src/main/java/
│   │   └─ com/example/platform/client/
│   │       ├─ api/                # 服务接口
│   │       └─ dto/                # 数据传输对象
│   └─ pom.xml                     # 纯接口，无外部依赖
│
├─ app/                            # 应用层模块
│   ├─ src/main/java/
│   │   └─ com/example/platform/app/
│   │       ├─ executor/           # 用例执行器
│   │       └─ service/            # 服务实现
│   └─ pom.xml                     # 依赖domain模块
│
├─ domain/                         # 领域层模块（核心）
│   ├─ src/main/java/
│   │   └─ com/example/platform/domain/
│   │       ├─ model/              # 领域模型
│   │       ├─ service/            # 领域服务
│   │       └─ gateway/            # 网关接口
│   └─ pom.xml                     # 纯业务，无外部依赖
│
├─ infrastructure/                 # 基础设施层模块
│   ├─ src/main/java/
│   │   └─ com/example/platform/infrastructure/
│   │       ├─ persistence/        # 持久化
│   │       ├─ gatewayimpl/        # 网关实现
│   │       ├─ external/           # 外部调用
│   │       └─ config/             # 配置
│   └─ pom.xml                     # 依赖domain，可依赖外部SDK
│
├─ common/                         # 通用工具模块（可选）
│   ├─ src/main/java/
│   │   └─ com/example/platform/common/
│   │       ├─ util/               # 工具类
│   │       ├─ constant/           # 常量
│   │       └─ exception/          # 异常定义
│   └─ pom.xml
│
└─ pom.xml                         # 父POM，管理所有子模块
```
