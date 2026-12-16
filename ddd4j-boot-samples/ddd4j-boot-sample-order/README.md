# 独立订单示例

本模块保留旧的 `/api/orders`、Bearer 身份和事务 Outbox 约定。默认使用内存适配器。它与相邻的商品交易示例独立运行，不能把两个启动类一起扫描到一个上下文中。

## 从仓库根目录验证

```bash
./mvnw -pl :ddd4j-boot-sample-order -am test
```

- [OrderControllerTest](src/test/java/io/ddd4j/boot/sample/order/OrderControllerTest.java) 在默认配置下通过 MockMvc 创建订单、增加明细、支付并回查。
- [OrderSampleContractTest](src/test/java/io/ddd4j/boot/sample/order/OrderSampleContractTest.java) 验证本地内核来源、迁移文件唯一性、Flyway 在本地解析 PostgreSQL 驱动并调用迁移策略，以及空订单支付失败后同键重试和成功重放的消息数量。
- [OrderPostgresInfrastructureConfigurationTest](src/test/java/io/ddd4j/boot/sample/order/OrderPostgresInfrastructureConfigurationTest.java) 使用模拟数据源验证 PostgreSQL 装配和关闭 Redis、Kafka 后的行为。测试不访问外部 PostgreSQL、Redis 或 Kafka。

## 代码和数据来源

[启动类](src/main/java/io/ddd4j/boot/sample/order/OrderBootApplication.java) 只装配本示例。本模块 `io.ddd4j.sample.order` 包内的 [领域、应用和三个适配器](src/main/java/io/ddd4j/sample/order) 取自 DDD4J 仓库的 `feature/1.0.x`，对应 `9976334c5fb00f0eb22617c21ce57a11176b0f4e`。源目录位于 `ddd4j-samples/ddd4j-sample-order-{domain,application,jdbc,kafka,redis}/src/main`。保留所需的 33 个 Java 源文件及其 Apache 2.0 版权声明，整理导入或注释，依赖版本沿用本线。无需安装已移除的订单示例构件，也不要再把同名历史类引入应用类路径。

[应用配置](src/main/resources/application-postgres.properties) 的 `postgres` 配置使用 `classpath:db/migration`。原 JDBC 模块的 [三份迁移脚本](src/main/resources/db/migration) 按原文件名和内容保留，涵盖 V1 订单、明细、读模型与 Outbox，V2 消息投递租约和 V3 消息头。如需演示该配置，仅连接独立临时 PostgreSQL，并准备对应 Redis 和 Kafka。运行前确认数据库隔离、Flyway 驱动和服务配置。内存模式及模拟数据源测试不验证外部基础设施可用性。
