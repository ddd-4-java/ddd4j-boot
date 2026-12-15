# Spring Boot 3.4.x 商品交易参考示例

从一份午餐套餐开始，给它建档、下单、调价，再对原订单确认两次支付。订单保留成交时的价格，第二次确认不重复发布支付事件。两个宿主共用 DDD4J 交易应用和四张 MySQL 表。

| 要验证的行为 | 入口 | 自动化验收 |
| --- | --- | --- |
| MVC 同步事务和交易管理 | [CatalogApplication](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogApplication.java) | [三种仓储和两种鉴权](ddd4j-boot-sample-catalog/src/test/java/io/ddd4j/boot/sample/catalog/CatalogApplicationTest.java) |
| 命令总线和延迟投影 | [CatalogCqrsController](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogCqrsController.java) | [完整 HTTP 请求和断言](ddd4j-boot-sample-catalog/src/test/java/io/ddd4j/boot/sample/catalog/CatalogRequests.java) |
| 主体、角色和租户 | [CatalogAuthentication](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/CatalogAuthentication.java) 与 [SessionController](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/SessionController.java) | 读写分离、错误口令、越租户和登出撤销 |
| WebFlux 订阅和响应式提交 | [ReactiveCatalogApplication](ddd4j-boot-sample-catalog-webflux/src/main/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogApplication.java) | [响应、租户、支付重试及事件线程](ddd4j-boot-sample-catalog-webflux/src/test/java/io/ddd4j/boot/sample/reactive/ReactiveCatalogTest.java) |

## 构建和运行

使用 JDK 17、Python 3.9+、Docker、Bash、OpenSSL、unzip 和仓库自带的 Maven Wrapper。以下命令从 Boot 仓库根目录执行。首次构建需要访问项目的 Maven 仓库和容器镜像。准备相邻的 `../ddd4j`，其 `revision` 要与 Boot POM 的 `ddd4j.version` 一致，当前为 `2.0.x.20260630-SNAPSHOT`。核对底座确有本页末尾列出的共享商品模块、两份 SQL 及 `R2dbcTradeSession.managed`。旧订单快照即使版本号相同也可能缺少这些内容。

```bash
python3 scripts/verify_catalog_baseline.py
```

[验收脚本](../scripts/verify_catalog_baseline.py)先对所需底座模块及上游依赖执行 `clean install`，再对两个 Boot 示例及依赖执行 `clean package`。这会清理选中模块的 target 并将共享构件安装到本地 Maven 仓库。已经准备好共享构件时用 `--boot-only` 跳过底座构建。所有 Maven 插件和依赖都已缓存时可以追加 `--offline`，Docker 仍需要本机镜像或镜像仓库。

验收覆盖 MVC 的三种持久化与两种认证，以及响应式交易和取消回滚。脚本核对 Surefire 具名场景，比较测试类路径与两个可执行 JAR 内的共享构件 SHA-256，最后用独立临时 MySQL 逐个启动应用。终端应依次显示 `PASS mybatis/local`、`PASS jpa/shiro`、`PASS mybatisplus/satoken` 和 `PASS r2dbc/local`。任一阶段失败都会返回非零退出码。

已打包时，仅重复四组 HTTP 验收用 `python3 ddd4j-boot-samples/verify-catalog.py`。需要在另一个终端手动发送请求时，先单独启动一个宿主。

```bash
./ddd4j-boot-samples/run-catalog.sh mybatis local
```

[运行脚本](run-catalog.sh) 需要 Bash、OpenSSL、unzip 和 Docker CLI。它从可执行 JAR 读取同版本 SQL，为本次演示启动一个临时 MySQL 8.4，随机分配仅本机可访问的端口和数据库口令。在另一个终端执行下面的请求。Ctrl+C 关闭应用并删除该临时容器及匿名卷。每次启动都是空库。端口占用时可设 `SERVER_PORT=18080` 并相应修改请求地址。

| 启动参数 | 工作方式 |
| --- | --- |
| `mybatis local` | 原生 MyBatis，在一笔事务中为商品、订单仓储绑定租户 |
| `mybatisplus local` | MyBatis-Plus 持久化，同一份 HTTP 脚本可复用 |
| `jpa local` | Hibernate 与 JPA，应用关闭时释放工厂 |
| `jpa shiro`、`mybatis satoken` | 任选同步仓储搭配原生鉴权，先按下文设置环境变量 |
| `r2dbc local` | WebFlux，使用 R2DBC 与 Reactor Context，支持下表核心路径 |

直接运行 JAR 时，同步宿主读取 `CATALOG_JDBC_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`，另需显式选择 `--catalog.auth=local|shiro|satoken`。响应式宿主把地址换成 `CATALOG_R2DBC_URL`。只指向预置了样例表的独立演示库。两个宿主都不自动建表。测试和运行脚本从共享基础设施构件的 `db/catalog-trade/` 目录依次加载 `V1_0_0__catalog_trade.sql` 和 `V1_0_1__trade_order_payment_receipt.sql`。只执行第一份会缺少支付凭据列。默认监听 127.0.0.1，local 无身份校验，切勿对外开放。

## 事务由谁提交

[SpringCatalogTransactions](ddd4j-boot-sample-catalog/src/main/java/io/ddd4j/boot/sample/catalog/SpringCatalogTransactions.java) 在租户作用域内用 `TransactionTemplate` 完成一次应用调用。异常时由 Spring 回滚，结束后恢复调用线程原有租户。共享 `CatalogService` 在事务回调返回后发布事件，因此本示例拒绝在已有 Spring 事务内再次调用交易端口。请在外层事务之外调用示例应用服务。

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

在新终端中选择一个引擎。两个账号需要不同的临时口令。下例使用 Bash 和 Python 3，用环境变量传入临时值，登录信息不会出现在 URL 中。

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

## 对照底座源码

| 底座示例 | Boot 使用方式 |
| --- | --- |
| `ddd4j-sample-client`、`domain`、`app` | 使用相同的命令和视图、聚合不变量、租户仓储端口、订单状态转换和提交后事件 |
| `adapter-http`、`bootstrap` | 复用 Spring 控制器、管理 API、异常映射、交易权限、缓存、会话成员和命令装配 |
| `infrastructure-common`、`jpa`、`mybatis`、`mybatisplus` | 四表脚本与事务契约一致，明确选择单个实现，不触发多实现 ServiceLoader 的歧义 |
| `infrastructure-r2dbc` | Boot 提供 `R2dbcTransactions`，`managed` 入口只执行业务语句，HTTP 链路不调用 block |
| `infrastructure-panache` | 对照其 JTA 提交边界和仓储契约。Panache 依赖 Quarkus Arc 与构建增强，Boot 通过 JPA 验证相同聚合语义 |
| `spring`、`spring-cqrs`、`spring-shiro`、`spring-satoken` | 对照原 Spring 宿主的路径、读写模型和权限，改用 Boot 自动装配及原生请求上下文 |
| `testkit` | 每个同步适配器执行 `CatalogPersistenceAssertions.verify`，覆盖原子写入、并发支付、维护查询与隔离 |
