# 投影执行与指标

持久投影由 `ddd4j-boot-core` 装配。指标由 `ddd4j-boot-observability` 装配。两个开关独立，默认关闭，`ddd4j.enabled=false` 会禁止这里的默认装配。追踪开关不影响投影指标。

```yaml
ddd4j:
  projection:
    durable:
      enabled: true
  observability:
    projection:
      enabled: true
      provider: micrometer
```

## 运行一批投影

1. 引入 `io.ddd4j:ddd4j-data-event-store-jpa` 和 Spring Data JPA，使用同一个业务持久化单元提供 `EntityManagerFactory` 与 `PlatformTransactionManager`。在应用的实体扫描中包含 `io.ddd4j.data.event.store.jpa.entity.ProjectionPositionEntity` 和自己的业务实体，先按该版本适配器的映射完成数据库迁移。
2. 注册 `ProjectionService` 和 `EventChunkReader<E>`。前者应从相同的检查点表读取下一批起点，后者返回事件和下次读取位置。读取位置可能因过滤事件而前进多步。
3. 按业务调度调用 `ProjectionRunner<E>.runOnce(view)`。Boot 不创建定时任务。视图写入使用同一事务，异常时检查点和写入一起回滚。另一个执行器已推进位置时，提交器跳过本次视图写入。缺少 JPA 事务条件时，Boot 不提供非事务执行器。

## 选择指标后端

| provider | 需要的应用 Bean | 行为 |
| --- | --- | --- |
| `micrometer`（默认） | `MeterRegistry` | 使用 Spring Runtime 的 `MicrometerProjectionMetrics`，记录 `projection.events.total`、`projection.run.duration` 和 `projection.errors.total` |
| `otel` | `OpenTelemetry` | 使用 `io.ddd4j:ddd4j-metrics` 的 `OpenTelemetryProjectionMetrics`，记录 `ddd4j.projection.run.count`、`ddd4j.projection.event.count`、`ddd4j.projection.run.duration` 和 `ddd4j.projection.run.error` |

Micrometer 需要 `io.micrometer:micrometer-core` 与 `io.ddd4j:ddd4j-runtime-spring`。Boot 2.x 的 OTel 适配需显式引入 `io.ddd4j:ddd4j-metrics`。应用提供多个同类后端时用 `@Primary` 指定唯一候选。未匹配后端时不注册指标适配器，执行器回退到空指标。应用自定义的 `ProjectionMetrics`、`ProjectionCommitter` 和 `ProjectionRunner` 分别优先。

事件计数按读取批次中的事件数记录，检查点竞争失败时也可能计入读取量。核对提交结果应读取持久位置。流标识会成为指标标签，应采用稳定、有限的名称，避免包含订单号、用户信息或令牌。

## 验证

仓库根目录执行 `./mvnw -pl :ddd4j-boot-core,:ddd4j-boot-observability -am test`。重点查看 `Ddd4jProjectionTransactionTest` 的回滚与过期重放，以及 `Ddd4jProjectionMetricsAutoConfigurationTest` 的单后端选择和计数断言。
