# ddd4j-boot 示例工程

商品、下单、支付和履约全流程的业务源码、建表脚本和测试都在这里。打开 `io.ddd4j.boot.sample.trade` 包可以从命令一路跟到数据库。原分层示例的 `order` 包和接口独立保留。

## 4.0.x 示例参考基线

先按[商品交易示例与请求指南](CATALOG.md)在本机创建商品和订单。WebMVC 用 Spring 事务管理 JPA、MyBatis 或 MyBatis-Plus。WebFlux 使用 R2DBC，覆盖订阅、取消回滚和提交后事件。下表的八个入口各有独立的启动类和可执行 JAR。链接指向模块目录，参数传给 [run-catalog.sh](run-catalog.sh)。

| 场景 | WebMVC | WebFlux |
| --- | --- | --- |
| 商品与订单 | [webmvc](ddd4j-boot-sample-webmvc) `mybatis local` | [webflux](ddd4j-boot-sample-webflux) `r2dbc local` |
| CQRS 投影 | [webmvc-cqrs](ddd4j-boot-sample-webmvc-cqrs) `mybatis cqrs` | [webflux-cqrs](ddd4j-boot-sample-webflux-cqrs) `r2dbc cqrs` |
| Shiro 鉴权 | [webmvc-shiro](ddd4j-boot-sample-webmvc-shiro) `jpa shiro` | [webflux-shiro](ddd4j-boot-sample-webflux-shiro) `r2dbc shiro` |
| Sa-Token 鉴权 | [webmvc-satoken](ddd4j-boot-sample-webmvc-satoken) `mybatisplus satoken` | [webflux-satoken](ddd4j-boot-sample-webflux-satoken) `r2dbc satoken` |

先选基础交易熟悉接口，再选 CQRS 观察投影推进前后的查询差异。鉴权示例需先设置[两个角色的口令](CATALOG.md#shiro-与-sa-token)。WebMVC 的鉴权示例也保护投影路径。

在 Boot 根目录使用 JDK 21、Python 3.9+ 和 Docker 运行以下命令。需要 Maven 可以解析 DDD4J 3.0.x 框架组件。若只有相邻的底座源码，加 `--upstream` 构建框架组件。

```bash
python3 scripts/verify_catalog_baseline.py
```

脚本会重新构建选中的模块、核验测试与打包结果并实跑八组 HTTP 场景。只想手工操作时，打包后执行 `./ddd4j-boot-samples/run-catalog.sh mybatis local`。

## 在哪里改业务

| 开发任务 | 可直接修改的模块 |
| --- | --- |
| 增加下单字段，维护支付约束和状态转换 | [client](ddd4j-boot-sample-client) → [app](ddd4j-boot-sample-app) → [domain](ddd4j-boot-sample-domain) |
| 追踪 HTTP、命令处理与权限装配 | [adapter-http](ddd4j-boot-sample-adapter-http) 和 [bootstrap](ddd4j-boot-sample-bootstrap) |
| 对照四张业务表和同步仓储 | [common 与两份 SQL](ddd4j-boot-sample-infrastructure-common/src/main/resources/db/catalog-trade)、[JPA](ddd4j-boot-sample-infrastructure-jpa)、[MyBatis](ddd4j-boot-sample-infrastructure-mybatis)、[MyBatis-Plus](ddd4j-boot-sample-infrastructure-mybatisplus) |
| 对照响应式和 Quarkus 持久化边界 | [R2DBC](ddd4j-boot-sample-infrastructure-r2dbc) 供 WebFlux 使用，[Panache](ddd4j-boot-sample-infrastructure-panache) 单独校验 SPI 和 Jandex，不进入八个 Spring 可执行包 |
| 复用存储断言和 HTTP 测试工具 | [testkit](ddd4j-boot-sample-testkit) 只供测试使用 |

## 其他示例

| 示例                        | 方向           | 说明                                                                                                        |
|-----------------------------|----------------|-------------------------------------------------------------------------------------------------------------|
| `ddd4j-boot-sample-order`   | DDD / CQRS     | 模块自带订单源码和迁移脚本，默认在内存中运行。`postgres` profile 演示 PostgreSQL、Redis、Kafka 与事务 Outbox |
| `ddd4j-boot-sample-layered` | 兼容 CRUD 轨道 | [MyBatis-Plus 用户仓储与本地数据库配置](ddd4j-boot-sample-layered/README.md)                           |
| `ddd4j-boot-sample-auth-*`  | Auth           | 三种鉴权实现接入示例                                                                                        |

旧订单示例已加入默认构建。领域、应用、JDBC、Redis 和 Kafka 代码及三份迁移脚本位于同一模块，无需另行安装底座示例。可从 Boot 根目录执行下面的测试。

```bash
./mvnw -pl ddd4j-boot-samples/ddd4j-boot-sample-order -am test
```

`ddd4j-boot-sample-order` 默认使用 `in-memory` profile，便于先验证显式用例路由、Bearer Subject 与业务不变量。切换到
`postgres` profile 后，示例会使用 PostgreSQL 写侧/读模型、Redis 支付幂等和 Kafka Outbox 发布；Redis 不可用时降级到本地
`CacheKit`，Kafka 关闭时 Outbox 消息保持待发布状态，等待后续重试。

## 原生调用与 MySQL 驱动边界

[CatalogNameLookup](ddd4j-boot-sample-webmvc/src/main/java/io/ddd4j/boot/sample/catalog/CatalogNameLookup.java) 展示批量导入预览时如何通过受管服务查询商品名。租户看不到商品和商品不存在都返回 41001。运行与迁移步骤见 [原生 CatchLog](../ddd4j-boot-extensions/ddd4j-boot-extension-catchlog/README.md)。

同步宿主优先注入现有连接池 DataSource。独立样例的 CatalogDatabase.open(url, username, password) 使用 DriverManager 发现宿主注册的驱动，仍要求专用 MySQL 地址。公共模块不携带 Connector/J。MVC 宿主负责运行驱动，WebFlux 使用 R2DBC，测试保留真实 MySQL。样例会初始化专用表结构，请使用隔离的样例库。

全量许可证报告仍记录示例、兼容模块和测试中禁止分发的依赖。框架分发清单在 target/release-quality/licenses/distribution-manifest.json，包含候选制品摘要和不分发依赖的归属。不要将示例 JAR、WAR、驱动或兼容扩展随框架上传。分发应用或镜像时必须对该应用或镜像另行审计。
