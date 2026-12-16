# Spring Boot 2.5.x 商品交易参考示例

从一份午餐套餐开始，给它建档、下单、调价，再对原订单确认两次支付。订单保留成交时的价格，第二次确认不重复发布支付事件。MVC 和 WebFlux 共用本仓库的交易模型与四张 MySQL 表。业务源码位于 `ddd4j-boot-samples` 下各模块的 `io.ddd4j.boot.sample.trade` 包，模块清单见[示例聚合 POM](pom.xml)。

| 要验证的行为 | 入口 | 自动化验收 |
| --- | --- | --- |
| MVC 同步事务和交易管理 | [CatalogApplication](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogApplication.java) | [三种仓储和两种鉴权](ddd4j-boot-sample-catalog/src/test/java/io/ddd4j/boot/sample/catalog/CatalogApplicationTest.java) |
| 命令总线和延迟投影 | [CatalogCqrsController](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogCqrsController.java) | [完整 HTTP 请求和断言](ddd4j-boot-sample-catalog/src/test/java/io/ddd4j/boot/sample/catalog/CatalogRequests.java) |
| 主体、角色和租户 | [CatalogAuthentication](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogAuthentication.java) 与 [SessionController](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/SessionController.java) | 读写分离、错误口令、越租户和登出撤销 |
| WebFlux 订阅和响应式提交 | [ReactiveCatalogApplication](ddd4j-boot-sample-catalog-webflux/src/main/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogApplication.java) | [响应、租户、支付重试及事件线程](ddd4j-boot-sample-catalog-webflux/src/test/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogTest.java) |

## 构建和运行

使用 JDK 8、Python 3.9+、Docker、Bash、OpenSSL、unzip、curl 和仓库自带的 Maven Wrapper。以下命令均从 Boot 仓库根目录执行。首次构建需要访问项目的 Maven 仓库和容器镜像仓库。

**已有同代框架构件时，直接运行默认验收。** [根 POM](../pom.xml) 用 `ddd4j.version` 选择底座框架，当前为 `1.0.x.20260630-SNAPSHOT`。商品交易各层使用 Boot 的 `revision`，由同一次 Maven 构建生成，无需下载或安装底座的 `ddd4j-sample-*` 示例。

```bash
python3 scripts/verify_catalog_baseline.py
```

**需要从源码准备框架时**，把对应版本的底座放在相邻的 `../ddd4j`，确认其根 POM 的 `revision` 与上述 `ddd4j.version` 一致，再运行以下命令。

```bash
python3 scripts/verify_catalog_baseline.py --upstream
```

`--upstream` 会先对所需框架模块及依赖执行 `clean install`，写入本地 Maven 仓库。默认模式与兼容参数 `--boot-only` 都跳过这一步。Maven 插件和依赖全部缓存时可追加 `--offline`，Docker 仍需可用的镜像。

### 完整验收覆盖哪些环节

[验收脚本](../scripts/verify_catalog_baseline.py) 对 MVC、WebFlux、Panache 及其依赖执行 `clean package`。这会清理相应模块的 `target`。只想在排错时重做 Maven 阶段，可以单独运行以下命令。

```bash
./mvnw -pl :ddd4j-boot-sample-catalog,:ddd4j-boot-sample-catalog-webflux,:ddd4j-boot-sample-infrastructure-panache -am clean package
```

完整脚本还会核对 Surefire 报告中的 **7 组、34 个必跑场景**，要求每项执行一次且无跳过、失败或错误。模块里的其他测试也随构建运行。

| 测试范围 | 必跑数 | 如何判断 |
| --- | ---: | --- |
| [可靠订单](ddd4j-boot-sample-app/src/test/java/io/ddd4j/boot/sample/trade/app/integration/ReliableOrderEndToEndTest.java) | 8 | 订单与 Outbox 同事务回滚，重复投递只推进一次投影，消费回滚、消息重投、路由失败和恢复 |
| [同步交易](ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/CatalogTradeTest.java)、[JPA 维护](ddd4j-boot-sample-infrastructure-jpa/src/test/java/io/ddd4j/boot/sample/trade/infrastructure/jpa/CatalogMaintenanceTest.java)、[R2DBC 交易](ddd4j-boot-sample-bootstrap/src/test/java/io/ddd4j/boot/sample/trade/R2dbcCatalogTest.java) | 11 + 1 + 5 | 重启后恢复成交快照，跨租户隔离，支付重放、维护查询、过期快照和取消回滚 |
| MVC、WebFlux 宿主 | 5 + 2 | 三种同步持久化、两种鉴权、响应式事件发布和连接归还 |
| [独立 Panache 模块](ddd4j-boot-sample-infrastructure-panache/src/test/java/io/ddd4j/boot/sample/trade/infrastructure/panache/PanacheInfrastructureTest.java) | 2 | SPI 仅发现一个适配器，反射校验四个 JPA 实体、对应表名和两个行仓储 |

应用层的 `ReliableOrderEndToEndTest` 使用 Testcontainers 启动 `mysql:8.4`、`apache/kafka:3.9.1` 和 `rabbitmq:4.1.8-management`。若 Docker 不可用，单独执行 Maven 时测试可能被跳过。排查时先看 `ddd4j-boot-samples/ddd4j-boot-sample-app/target/surefire-reports/` 下该类的 XML。手动启动商品应用只需要临时 MySQL。

脚本会比对测试类路径、本地模块和两个可执行 JAR 内的依赖清单与 SHA-256，防止同名旧快照、底座示例或 Quarkus 依赖混入。Panache 单独打包并核对服务声明和索引。这里不启动 Quarkus，Arc 注入和 JTA 提交仍需 Quarkus 宿主验收。

最后，脚本在独立临时 MySQL 上逐个启动应用，终端应依次显示 `PASS mybatis/local`、`PASS jpa/shiro`、`PASS mybatisplus/satoken` 和 `PASS r2dbc/local`。任一脚本检查失败都会返回非零退出码。

本线沿用旧版 Testcontainers。两个宿主的测试使用 MySQL 初始化目录执行两份迁移。MySQL 8.4 的测试配置见[测试专用参数](src/test/resources/catalog-mysql84/my.cnf)。

### 手动启动

已打包时，仅重复四组 HTTP 验收用 `python3 ddd4j-boot-samples/verify-catalog.py`。需要在另一个终端手动发送请求时，先单独启动一个宿主。

```bash
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

[运行脚本](run-catalog.sh) 需要 Bash、OpenSSL、unzip 和 Docker CLI。它从可执行 JAR 读取同版本 SQL，为本次演示启动一个临时 MySQL 8.4（数据目录用 512 MiB 上限的 tmpfs，退出后清空），随机分配仅本机可访问的端口和数据库口令。在另一个终端执行下面的请求。Ctrl+C 关闭应用并删除该临时容器及匿名卷。每次启动都是空库。端口占用时可设 `SERVER_PORT=18080` 并相应修改请求地址。

| 启动参数 | 工作方式 |
| --- | --- |
| `mybatis local` | 原生 MyBatis，在一笔事务中为商品、订单仓储绑定租户 |
| `mybatisplus local` | MyBatis-Plus 持久化，同一份 HTTP 脚本可复用 |
| `jpa local` | Hibernate 与 JPA，应用关闭时释放工厂 |
| `jpa shiro`、`mybatis satoken` | 任选同步仓储搭配原生鉴权，先按下文设置环境变量 |
| `r2dbc local` | WebFlux，使用 R2DBC 与 Reactor Context，支持下文的商品建档、查询、下单、支付、取消和履约 |

直接运行 JAR 时，同步宿主读取 `CATALOG_JDBC_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`，另需显式选择 `--catalog.auth=local|shiro|satoken`。响应式宿主把地址换成 `CATALOG_R2DBC_URL`。只指向预置了样例表的独立演示库。两个宿主都不自动建表。运行脚本从本地 `ddd4j-boot-sample-infrastructure-common` 构件中依次加载[四表建表脚本](ddd4j-boot-sample-infrastructure-common/src/main/resources/db/catalog-trade/V1_0_0__catalog_trade.sql)和[首次支付凭据迁移](ddd4j-boot-sample-infrastructure-common/src/main/resources/db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql)。只执行第一份会缺少支付凭据列。默认监听 127.0.0.1，local 无身份校验，切勿对外开放。

## 事务由谁提交

`bootstrap` 中的 [Spring XML 示例](ddd4j-boot-sample-bootstrap/src/main/resources/ddd4j-boot-sample/spring-trade.xml) 供只装入单个同步仓储的 XML 应用参考。Boot MVC 同时打包了三个同步实现，由配置选择其中一个。不要在 MVC 入口导入该 XML，否则 `CatalogDatabase.open` 会发现多个提供者并拒绝启动。

[SpringCatalogTransactions](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/SpringCatalogTransactions.java) 在租户作用域内用 `TransactionTemplate` 完成一次应用调用。异常时由 Spring 回滚，结束后恢复调用线程原有租户。本地 `CatalogService` 在事务回调返回后发布事件，因此本示例拒绝在已有 Spring 事务内再次调用交易端口。请在外层事务之外调用示例应用服务。

- [MyBatis](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/MybatisCatalogTransactions.java) 与 [MyBatis-Plus](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/MybatisPlusCatalogTransactions.java) 分别配置自己的插件和 Mapper，通过 `SqlSessionTemplate` 获取当前事务中的代理。同一个进程只启用所选适配器。
- [JPA](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/JpaCatalogTransactions.java) 用 `JpaTransactionManager` 管理事务，`JpaRepositoryScope` 为商品和订单仓储绑定同一个事务中的实体管理器。
- [WebFlux](ddd4j-boot-sample-catalog-webflux/src/main/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogApplication.java) 使用 Boot 提供的连接工厂和独立的 `R2dbcTransactions`。测试把连接池容量设为 1，在商品和 SKU 都已写入但尚未提交时取消订阅，随后通过 HTTP 用相同的两个唯一键重新建档，校验回滚及连接归还。

## 第一笔订单

```bash
base=http://127.0.0.1:8080
tenant=shop-a
auth=()
trade() {
  curl -sS -w '\nHTTP %{http_code}\n' -H "X-Tenant-Id: $tenant" \
    -H 'Content-Type: application/json' "${auth[@]}" "$@"
}
goods='{"spuName":"Lunch","skuCode":"S1","skuName":"Weekday","salePriceCent":1250,"shopId":7}'
order='{"shopId":7,"items":[{"skuCode":"S1","quantity":2}]}'
trade -d "$goods" "$base/api/goods/LUNCH"
trade "$base/api/goods/LUNCH"
trade -d "$order" "$base/api/orders/T001"
trade "$base/api/orders/T001"
tenant=shop-b trade "$base/api/orders/T001"
```

两次创建返回 201，订单总额 `grossAmountCent` 为 2500，初始状态为 `AWAITING_PAYMENT`。重复创建同租户业务编号得到 409，local 模式切换租户读取原单得到 404。MVC 返回 `R`，视图在 `data` 中。WebFlux 保留共享响应式端点的顶层 JSON，HTTP 状态码与同步宿主一致。

下列商品管理路径只在 MVC 提供。先调价再查看原订单，订单项的 `unitPriceCent` 仍为 1250。一次提交含缺失 SKU 的调价请求应整体回滚。

```bash
trade -X PUT -d '{"prices":{"S1":1600}}' "$base/api/goods/LUNCH/skus/prices"
trade -X PUT -d '{"prices":{"S1":20,"missing":50}}' "$base/api/goods/LUNCH/skus/prices"
trade "$base/api/goods/LUNCH"
trade "$base/api/orders/T001"
trade -d '["LUNCH","missing"]' "$base/api/goods/query/batch"
trade "$base/api/goods?page=1&size=10&name=Lun"
trade "$base/api/orders?page=1&size=10&state=AWAITING_PAYMENT"
```

支付金额以分计。两个宿主都支持以下请求。缺键返回 400，同一租户同一订单使用相同键和相同金额重试成功，换键或更改金额返回 409，已支付订单可以履约。另一笔未支付订单可以取消。

```bash
payment="$base/api/orders/T001/payment"
trade -d '{"paidAmountCent":2500}' "$payment"
for attempt in 1 2; do
  trade -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}' "$payment"
done
trade -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2501}' "$payment"
trade -H 'Idempotency-Key: another-checkout' -d '{"paidAmountCent":2500}' "$payment"
trade -d '{}' "$base/api/orders/T001/fulfill"
trade -H 'Idempotency-Key: checkout-T001' -d '{"paidAmountCent":2500}' "$payment"
trade "$base/api/orders/T001"
trade -d "$order" "$base/api/orders/T002"
trade -d '{}' "$base/api/orders/T002/cancel"
trade -d '{}' "$base/api/orders/T002/fulfill"
```

T001 履约后重放支付，响应里的 `fulfillmentState` 仍为首次支付时的 `PENDING`，再次查询订单为 `FULFILLED`。T002 取消后再履约返回 409。订单事务持锁保存首次请求键的 SHA-256 摘要、支付金额和确认审计字段。重放读取首次确认快照，不会回退订单状态或再次发送支付事件。示例没有连接真实支付渠道。

## MVC 管理和 CQRS

| 操作 | 请求 | 请求体示例 |
| --- | --- | --- |
| 改名 | PUT /api/goods/LUNCH | `{"spuName":"New lunch"}` |
| 上下架 | PUT /api/goods/LUNCH/sale | `{"onSale":false}` |
| 增加规格 | POST /api/goods/LUNCH/skus | `{"skus":[{"skuCode":"S2","skuName":"Tuesday","salePriceCent":900}]}` |
| 移除规格 | DELETE /api/goods/LUNCH/skus/S2 | 无 |
| 删除商品 | DELETE /api/goods/LUNCH | 业务编号仍保留，最后执行 |

以下流程使用仍在售的 LUNCH。Boot 从 `CatalogCommands` 生成命令总线。订单写入成功后，先读取投影得到 404，再推进读模型。跨租户推进不会暴露原订单。支付、取消和履约同样支持 `/orders/catalog/orders/{code}` 前缀，写入后再次推进读取新状态。

```bash
cqrs="$base/orders/catalog"
trade -d "$order" "$cqrs/orders/P001"
trade "$cqrs/orders/P001"
trade -d '{}' "$cqrs/projections/orders/P001"
trade "$cqrs/orders/P001"
```

```mermaid
sequenceDiagram
  participant H as HTTP
  participant A as 共享应用服务
  participant D as 商品与订单仓储
  participant V as 订单投影
  H->>A: 租户、商品、规格和数量
  A->>D: 读取报价并在同一事务保存订单快照
  alt 规格不可售或提交失败
    D-->>A: 回滚
    A-->>H: 失败响应
  else 提交成功
    D-->>A: 已提交聚合
    A-->>H: 发布事件并返回 201
    H->>V: 查询未推进的投影
    V-->>H: 404
    H->>V: 推进指定租户的订单
    V->>D: 读取已提交订单
    V-->>H: 返回订单视图
  end
```

读模型保存在进程内，重启后需要重建。持久检查点、同事务投影和可靠投递分别参阅[投影与指标](../ddd4j-boot-observability/README.md)和[消息模块](../ddd4j-boot-mq/README.md)。示例不承诺分布式恰好一次投递。

## Shiro 与 Sa-Token

先停止占用演示端口的应用，再在新终端中选择一个引擎。两个账号需要不同的临时口令。下例使用 Bash 和 Python 3，用环境变量传入临时值，登录信息不会出现在 URL 中。

```bash
export CATALOG_READER_PASSWORD="$(openssl rand -hex 20)"
export CATALOG_WRITER_PASSWORD="$(openssl rand -hex 20)"
engine=shiro
./ddd4j-boot-samples/run-catalog.sh jpa "$engine" &
demo=$!
```

等控制台显示启动完成，在同一终端重新定义上面的 `base`、`tenant`、`goods`、`trade`，然后执行以下命令。换用 Sa-Token 时把 `engine` 设为 `satoken` 后重新启动。

```bash
login() {
  local token
  token=$(python3 - "$1" <<'PY' | curl -fsS --data-binary @- \
    -H 'Content-Type: application/x-www-form-urlencoded' "$base/auth/login" | \
    python3 -c 'import json,sys; print(json.load(sys.stdin)["data"]["token"])'
import os,sys,urllib.parse
user = sys.argv[1]
key = "CATALOG_WRITER_PASSWORD" if user == "writer" else "CATALOG_READER_PASSWORD"
sys.stdout.write(urllib.parse.urlencode(dict(username=user, password=os.environ[key])))
PY
  ) || return 1
  if [[ $engine == shiro ]]; then auth=(-H "Authorization: Bearer $token")
  else auth=(-H "satoken: $token"); fi
}
login alice
trade "$base/auth/me"
trade -d "$goods" "$base/api/goods/SECURE"
login writer
trade -d "$goods" "$base/api/goods/SECURE"
tenant=shop-b trade "$base/api/goods/SECURE"
trade -d '{}' "$base/auth/logout"
trade "$base/api/goods/SECURE"
kill "$demo"
unset auth CATALOG_READER_PASSWORD CATALOG_WRITER_PASSWORD
```

alice 只能查询，写入得到 403。writer 可写入，未授予取消权限。租户默认为 shop-a，可通过 `CATALOG_TENANT` 设定。跨租户请求返回 403，登出后用旧令牌读取得到 401。成员、权限和会话是演示用途。正式应用需要接入自己的身份源、凭据存储和会话撤销机制。

## 跟着一笔订单读本地源码

在 `POST /api/orders/T001` 打断点。请求体只有门店、SKU 和数量。沿下表追踪请求，可以看到单价如何从数据库进入订单，以及调价后原订单为何仍然是 2500 分。

| 想改什么 | 先打开哪些文件 | 调试时看什么 |
| --- | --- | --- |
| HTTP 和入参 | [CatalogController](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogController.java) → [SpringCatalogController](ddd4j-boot-sample-adapter-http/src/main/java/io/ddd4j/boot/sample/trade/adapter/http/spring/SpringCatalogController.java) → [PlaceTradeOrderCmd](ddd4j-boot-sample-client/src/main/java/io/ddd4j/boot/sample/trade/client/command/PlaceTradeOrderCmd.java) | MVC 的 `placeOrder` 从请求头和路径设置租户、订单号。返回字段看 [TradeOrderVO](ddd4j-boot-sample-client/src/main/java/io/ddd4j/boot/sample/trade/client/vo/TradeOrderVO.java) |
| 下单和提交 | [CatalogService](ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/CatalogService.java) → [TradeSession](ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/repository/TradeSession.java) | `place` 在同一事务按门店和 SKU 调用 `findOffer`，保存整单。事务返回后再发布领域事件 |
| 成交和支付规则 | [TradeOrderItem](ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/model/TradeOrderItem.java) → [TradeOrder](ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/model/TradeOrder.java) | `fromOffer` 固化名称和单价，`place` 汇总明细。支付时先锁单，再由 `confirmPayment` 判断首次确认、同键重放或冲突 |
| 同步仓储 | [TradeOrderRepository](ddd4j-boot-sample-domain/src/main/java/io/ddd4j/boot/sample/trade/domain/trade/repository/TradeOrderRepository.java) → [JPA](ddd4j-boot-sample-infrastructure-jpa/src/main/java/io/ddd4j/boot/sample/trade/infrastructure/jpa/repository/impl/JpaTradeOrderRepositoryImpl.java)、[MyBatis](ddd4j-boot-sample-infrastructure-mybatis/src/main/java/io/ddd4j/boot/sample/trade/infrastructure/mybatis/repository/impl/MybatisTradeOrderRepositoryImpl.java)、[MyBatis-Plus](ddd4j-boot-sample-infrastructure-mybatisplus/src/main/java/io/ddd4j/boot/sample/trade/infrastructure/mybatisplus/repository/impl/MybatisPlusTradeOrderRepositoryImpl.java) | 按启动参数只选一个实现，跟踪 `lockByOrderNo` 和明细保存。三种实现共用 [CatalogPersistenceAssertions](ddd4j-boot-sample-testkit/src/main/java/io/ddd4j/boot/sample/trade/testkit/CatalogPersistenceAssertions.java) 验证事务与租户隔离 |
| 响应式交易 | [ReactiveCatalogTradeController](ddd4j-boot-sample-catalog-webflux/src/main/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogTradeController.java) → [ReactiveCatalogApi](ddd4j-boot-sample-adapter-http/src/main/java/io/ddd4j/boot/sample/trade/adapter/http/endpoint/ReactiveCatalogApi.java) → [ReactiveCatalogService](ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/ReactiveCatalogService.java) → [R2dbcTradeSession](ddd4j-boot-sample-infrastructure-r2dbc/src/main/java/io/ddd4j/boot/sample/trade/infrastructure/r2dbc/R2dbcTradeSession.java) | `place` 在订阅后按明细顺序读取报价，复用同一个订单聚合。事务由 `managed` 接入，处理请求时不要调用 `block()` |
| 命令和投影 | [CatalogRuntime](ddd4j-boot-sample-bootstrap/src/main/java/io/ddd4j/boot/sample/trade/bootstrap/CatalogRuntime.java) → [CatalogCommands](ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/executor/CatalogCommands.java) → [CatalogOrderView](ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/projection/CatalogOrderView.java) | 用上文的 P001 比较普通查单和投影查单。跟踪投影的 `rebuild`，观察何时读取已提交数据 |

**订单事件的两条路径。** 默认 MVC 示例在 `CatalogApplication` 中创建三参数的 `CatalogService`，提交后通知本地订阅者。可靠订单测试还会注入事件写入器，通过 [TradeOrderIntegrationEventMapper](ddd4j-boot-sample-app/src/main/java/io/ddd4j/boot/sample/trade/app/integration/TradeOrderIntegrationEventMapper.java) 转换下单事件，在订单事务内写入 Outbox。验证消息重复投递、消费者重试或数据库故障时，运行上文的可靠订单测试。只调用演示 HTTP 接口无法覆盖这些故障。

## 练习：每条新订单明细最多购买 10 件

这是一个可选的业务改造。当前示例检查数量必须为正。练习只限制新建明细，历史订单仍按原快照读取，多行购买同一 SKU 也分别计算。

1. 先在 [AggregateInvariantTest](ddd4j-boot-sample-app/src/test/java/io/ddd4j/boot/sample/trade/app/AggregateInvariantTest.java) 参照 `line()` 写边界用例。相同有效报价下，10 件应成功，11 件应抛出 `IllegalArgumentException`。执行 `./mvnw -pl :ddd4j-boot-sample-app -am test`，先观察 11 件用例失败。
2. 在 `TradeOrderItem.fromOffer` 的数量判空和正数校验之后增加 `quantity > 10` 的拒绝条件。保留原有 `restore` 与读取逻辑。同步、响应式服务都经过这个工厂，无需各改一次控制器。
3. 运行 `python3 scripts/verify_catalog_baseline.py` 重新构建。分别以 `mybatis local` 和 `r2dbc local` 启动空库，每次用上文的 `base`、`tenant=shop-a`、`auth=()`、`trade` 和 `goods` 完成下面四个请求。

```bash
trade -d "$goods" "$base/api/goods/LUNCH"
trade -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":10}]}' "$base/api/orders/LIMIT10"
trade -d '{"shopId":7,"items":[{"skuCode":"S1","quantity":11}]}' "$base/api/orders/LIMIT11"
trade "$base/api/orders/LIMIT11"
```

两种宿主均应依次返回 201、201、400、404。LIMIT10 的商品总额为 12500 分，LIMIT11 没有留下订单。若第二个宿主仍能下单，先确认已重新打包，再检查限制是否只写在 MVC 控制器里。
