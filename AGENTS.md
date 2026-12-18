# 项目级智能体约束

本文件适用于 `ddd4j-boot` 仓库及其全部子目录。

## Maven POM 内嵌 Shell 命令

- `ddd4j-boot-parent/pom.xml` 中 `exec-maven-plugin` 的 `<argument>` 会被原样传给 `sh -c`。格式化 XML 时，不得把一条 Shell
  命令的参数拆到没有续行符的下一行。
- 尤其禁止把 `--format`、`--driver-opt`、`--password-stdin` 等选项单独放在新行；`sh` 会把它们当成独立命令并报
  `command not found`。
- 修改 Maven 内嵌 Shell 前后，必须运行 `python3 -m unittest scripts/test_embedded_shell_commands.py`。
- 涉及 Docker 构建流程时，不能只用 `-Ddocker.skip=true` 的构建作为完成证据；还必须验证 `docker.skip=false`
  时对应脚本被执行，并确认日志中不存在 `command not found`。
- 格式化、重排或“仅文档/注释”提交也必须保留 Shell 命令语义。不得因为提交主题不是构建修复而跳过上述回归测试。
- `*-SNAPSHOT` 是可变坐标。重新发布父 POM 后，必须使用全新的 Maven 本地仓库验证下游实际解析到的新时间戳构件，不能只凭当前
  `~/.m2` 缓存判定修复已生效。

## Spring Boot 新项目与业务变更

当前 2.7.x 使用 JDK 8、DDD4J 1.0.x.20260630-SNAPSHOT。先核对 [POM](pom.xml) 和[宿主样例](ddd4j-boot-samples/README.md)。可用时读取 `ddd4j-development`。接入 Spring 时将示例的手动会话改为受管事务与 Mapper 代理。

从 [订单入口](ddd4j-boot-samples/ddd4j-boot-sample-order/src/main/java/io/ddd4j/boot/sample/order/OrderController.java) 理解 HTTP 契约。[UserRepositoryImpl](ddd4j-boot-samples/ddd4j-boot-sample-layered/src/main/java/io/ddd4j/boot/sample/layered/infrastructure/persistence/UserRepositoryImpl.java) 仅说明通用仓储的继承形状，全仓单测会编译并检查 layered。使用方应按解析到的 DDD4J 版本确认 Mapper 和基础仓储包名。

对照 [Ddd4jRepositoryAutoConfiguration](ddd4j-boot-core/src/main/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfiguration.java) 与 [注册契约](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfigurationTest.java)。启动发现业务 Bean，关闭 Spring 上下文应解除绑定。由 Spring 事务代理统一提交，同一事务中的仓储使用受管 Mapper。不要在事务内再创建并提交独立会话。MVC 与 WebFlux 分别验证，切换响应式路径时确保取消也会回滚。

### 八条核心设计原则

| 编号 | 开发要求 |
|---|---|
| DDD4J-01 | **聚合根表达业务行为。** 聚合继承 `AggregateRoot<ID>` 并实现 `id()`。把状态转换和不变量放回聚合，值对象、明细和 DTO 按各自职责建模。 |
| DDD4J-02 | **声明业务查询。** 具体 Query 继承 `Query<M>`，用有值的同名属性表达普通条件。区分取首条、严格唯一、分页与投影查询。 |
| DDD4J-03 | **按表结构复用基础实体。** 先核对主键生成、租户、审计和逻辑删除，再选择技术基类。ORM 注解留在持久化行。 |
| DDD4J-04 | **复用对应的聚合仓储。** 领域端口只表达业务需求。技术接口按需继承该端口与本技术的 `*AggregateRepository`，实现类继承对应 `BaseRepositoryImpl` 并实现技术接口。 |
| DDD4J-05 | **由框架接通充血模型和充血查询。** 资源就绪后由适配器注册。同步模型按类型、查询按具体 Query 反查实例。事务局部实例只在回调内可见，响应式实例跟随订阅。 |
| DDD4J-06 | **普通 CRUD 从空实现起步。** 先用默认映射和父类方法。只补当前数据访问技术需要的资源、SQL 或特殊转换。 |
| DDD4J-07 | **按业务需要加载关联并界定事务。** 可选关联按页批量 `fill`，决定业务是否合法的明细在返回聚合前完整恢复。事务覆盖同一租户下的读、锁、主从写入和失败回滚。 |
| DDD4J-08 | **同一领域模型接入不同技术。** 宿主负责资源、上下文、事务和生命周期，适配器负责映射及调用形式。保持规则、参数含义、错误和可观察结果一致。 |

### 十条审查标准

| 编号 | 合并前核对 |
|---|---|
| R01 | 普通仓储能否留空？ |
| R02 | 声明查询字段能否得到正确结果？ |
| R03 | 业务变化能否用聚合方法表达？ |
| R04 | 是否选对了实体和仓储基类？ |
| R05 | 泛型、映射与注册是否重复实现？ |
| R06 | 关联读取是否按需且成批？ |
| R07 | 事务、租户和失败行为是否一致？ |
| R08 | 换 ORM 或 Runtime 是否要重写业务？ |
| R09 | **新增抽象减少了下游哪些工作？** |
| R10 | 新开发者能否只照样例完成业务？ |

### 交付证据

- [Ddd4jRepositoryAutoConfigurationTest](ddd4j-boot-core/src/test/java/io/ddd4j/boot/core/Ddd4jRepositoryAutoConfigurationTest.java) 检查 `repositoryBeanShouldBeRegisteredIntoRegistry`、`closedContextShouldUnregisterRepositories`。

核对容器实际注册和关闭清理。新增装配层要说明减少了哪些 Bean 或配置。新开发者还应能从订单接口找到应用入口、事务代理和失败断言。 在合并请求中给出变更前后的调用、首次接入命令和未验证的场景。将本项目的实际装配点与失败用例保留到下游指南，不能把宿主测试视为所有业务都已验收。

`python3 scripts/verify-project-standards.py` 检查版本、文档与用例来源。按[本线 CI](.github/workflows/verify.yml) 用 `./mvnw` 运行构建后，再执行 `python3 scripts/verify-project-standards.py --reports`。替换样例时先补齐等价行为与断言，再同步指南和具名门禁。

## Java 类型统一规范（所有分支）

- 本框架所有版本分支严禁声明 Java `record` 类型，范围包含生产源码、测试、示例、局部类型与嵌套类型。
- 值对象和 DTO 使用普通类；需要不可变语义时使用 `final` 类与 `private final` 字段，保持各 JDK 分支的类型布局一致。
- 从 record 迁移时保留构造器校验、组件访问方法、值相等性、哈希值、字符串表示、泛型、接口及序列化契约；嵌套类型显式保留 `static` 语义。
- JSON 类型显式声明属性及构造器映射；字段校验和接口文档注解按适用位置保留。禁止依赖 Record 反射或 record pattern。
- 提交前扫描当前分支所有受 Git 管理的 Java 文件并验证不存在 record 声明，执行受影响类型及 JSON/校验链路测试；报告构建和测试的实际限制。

执行门禁：`python3 scripts/check_no_records.py`；扫描器自测：`python3 -m unittest discover -s scripts -p test_check_no_records.py`。

## 日志统一规范（所有分支）

- 使用 Lombok `@Slf4j` 和生成的 `log` 字段，禁止重复声明 `Logger` 或在业务方法中逐次调用 `LoggerFactory.getLogger(...)`。
- 静态内部类需要独立日志类别时，在该内部类声明 `@Slf4j`；非静态内部类复用外部类日志，不在其上声明 Lombok 不支持的 `@Slf4j`。
- 生产代码的诊断输出使用日志 API，不使用 `System.out/err`；测试中用于展示结果的标准输出不作为生产日志处理。
- 优先使用 `{}` 参数化日志；记录异常时传入 Throwable，保留堆栈。日志级别、消息与 Logger 所属类别的调整须符合实际语义。
