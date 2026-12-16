# Spring Boot 商品交易集成验收

沿用跨 JDK 逻辑一致性和自动装配设计。框架接入由 Starter 负责，宿主只选择业务端口、身份来源和持久化实现。已有业务团队的自定义 Bean 优先，未引入的可选实现不能阻止启动。

## 验收场景

- 以 Boot 仓库内的 client、domain、app、adapter-http、bootstrap 与 infrastructure-common 为唯一商品、订单和支付模型。MVC 使用同一组请求验证 JPA、MyBatis、MyBatis-Plus，覆盖规格改价、快照、跨租户隔离、事务回滚、重试和冲突。仅测试使用临时 MySQL 建表。
- WebFlux 使用 R2DBC 验证同一交易流程。Panache 依赖 Quarkus 容器，沿用其仓储契约，在 Boot 中用 JPA 对照。
- MVC 的可选 CQRS 路径通过 Boot 收集的命令执行器写入。投影推进前查不到读模型，推进后只允许同一租户读取。
- 分别验证 Shiro、Sa-Token 的登录、身份、读写授权、越租户拒绝和登出。示例默认只监听本机，未声明权限的业务接口拒绝访问。普通演示与原生鉴权模式必须显式区分。
- 对齐 Boot BOM、自动配置注册入口及各维护线的底座坐标。可选能力需验证开关、用户覆盖及资源释放。逐线报告代码差异与实际构建结果。底座框架尚未发布时，明确本地构建前置条件。

```mermaid
flowchart LR
  H[HTTP] --> G{身份与租户}
  G -->|拒绝| F[401 / 403]
  G -->|允许| C[命令与查询]
  C --> A[共享应用服务]
  A --> T{交易事务}
  T -->|失败| R[回滚]
  T -->|提交| E[领域事件]
  E --> V[按租户推进投影]
  C -->|读模型| V
```

## Boot 3.x 可直接修改的交易示例

- 在 ddd4j-boot-samples 中提供 ddd4j-boot-sample-client、domain、app、bootstrap、infrastructure-common、infrastructure-jpa、infrastructure-mybatis、infrastructure-mybatisplus、infrastructure-r2dbc、infrastructure-panache 十个同前缀的源码模块。合并到已存在的三个分层模块时保留原有订单 API 和调用方。
- HTTP 适配与测试工具分别落在本地 adapter-http、testkit。使用独立的 io.ddd4j.boot.sample.trade 包，包含 Mapper XML、SPI、校验和测试。禁止两个宿主直接或间接依赖外部 ddd4j-sample-* 构件。框架能力继续来自 DDD4J 和 Boot Starter。
- 从只有框架依赖的 Maven 仓库构建两种宿主和独立的 Panache 模块，校验测试与最终 JAR 的代码来源。验证 Panache 的实体索引和 SPI，避免将 Quarkus 运行时带到 Spring 应用。测试工具只用于测试。
- 通过本地示例说明从请求、命令、聚合、事务、SQL 到响应的修改入口和失败路径。可在没有相邻示例源码的环境完成打包和四组 HTTP 验收。

## 3.2.x 与 3.4.x 参考基线对齐

以 JDK 17、Boot 3.2.x 和 DDD4J 2.0.x 为示例参考组合。原有订单、分层示例独立保留。仓库首页和示例目录都应能定位到同一条本地验收命令。

- 使用对应版本的 DDD4J 框架构件。交易业务代码完全由本次 Boot reactor 构建。MVC 由 Spring 管理同步事务、Mapper 代理和实体管理器，失败回滚，不得让事件早于事务提交。WebFlux 的订阅取消必须回滚主表及子表写入并释放连接。
- 验证 MVC 三种仓储、两种鉴权和响应式交易的实际执行报告，缺少、失败、跳过或重复的必需场景均不能算作通过。比较测试类路径、本地模块产物和可执行 JAR 内嵌构件的 SHA-256，拒绝同版本旧内容。
- 直接从最终 JAR 启动 MyBatis、JPA 配 Shiro、MyBatis-Plus 配 Sa-Token、R2DBC 四组演示，校验租户、支付冲突、重放、履约及 MVC 投影读写。只使用脚本本次创建的临时 MySQL，完成、异常或中断后回收资源。

## 共享构件与许可验收

构建时保留当前维护线的依赖版本。对缺少许可证名称的 Jakarta Regexp 1.4 和 ORO 2.0.8，使用底座已核对的精确版本元数据。ORO 的 Apache-1.1 仍需评审，不能因为补齐了名称就自动通过。JNA 5.19.1 使用底座确认的 Apache 2.0 选择，必须在同一坐标实际声明该选项。版本或声明变化时不得沿用。构建范围和成品范围分别核验，示例许可报告不替代全仓发布门禁。

## 生产发布验收（2026-12-16）

- 全仓按维护线使用对应 JDK 验证，保留各线 Boot 主次版本与示例边界。依赖收敛、有效 Spring 版本、许可证及 CVE 门禁独立报告。任何一项失败、输入缺失或只完成局部验证均不得标为生产可发布。
- 以实际解析的 Spring Framework 组件为准，检查已知安全补丁下限及混用版本。企业补丁必须由已授权的 Maven 仓库提供，禁止用本地重命名构件或跨代替换通过验收。
- Javalin 的直接和传递依赖必须收敛，真实本地 HTTP 请求应能通过自动装配的路由并正常关闭。日志实现调整须验证启动和许可证双选声明，不能仅依据版本号变更放行。
- 同时保留全量第三方依赖清单和各成品的分发证据。禁止删除实际运行时依赖、放宽许可规则或把未知许可当作许可通过。
