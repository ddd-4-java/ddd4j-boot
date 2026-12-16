# Spring Boot 维护线发布约束

## 生产发布验收（2026-12-16）

- 全仓按维护线使用对应 JDK 验证，保留各线 Boot 主次版本与示例边界。依赖收敛、有效 Spring 版本、许可证及 CVE 门禁独立报告。任何一项失败、输入缺失或只完成局部验证均不得标为生产可发布。
- 以实际解析的 Spring Framework 组件为准，检查已知安全补丁下限及混用版本。企业补丁必须由已授权的 Maven 仓库提供，禁止用本地重命名构件或跨代替换通过验收。
- Javalin 的直接和传递依赖必须收敛，真实本地 HTTP 请求应能通过自动装配的路由并正常关闭。日志实现调整须验证启动和许可证双选声明，不能仅依据版本号变更放行。
- 同时保留全量第三方依赖清单和各成品的分发证据。禁止删除实际运行时依赖、放宽许可规则或把未知许可当作许可通过。

## Boot 4.0.x 本地交易示例验证

- 在现有 client、domain、app 保留原订单 API 和调用方，增量接入 trade 包。以本地 bootstrap、infrastructure-common、infrastructure-jpa、infrastructure-mybatis、infrastructure-mybatisplus、infrastructure-r2dbc 和 infrastructure-panache 组成十个业务模块。
- HTTP 适配和测试工具由本地 adapter-http、testkit 提供。两种宿主仅引用本地示例与既有框架依赖，Panache 仅独立编译，避免 Quarkus 运行时传入 Spring 应用。
- 以 JDK 21 和现有依赖版本离线执行八个入口及 Panache 的 test-compile。此范围只验证编译兼容，运行时、容器、最终 JAR 和各发布门禁须分别验收。
- 在编译通过后，对同一目标执行离线 clean package，不跳过测试。执行共用验收脚本，检查本地构件来源、Panache 索引、SPI 与 MVC / WebFlux 四组最终 JAR 的真实 HTTP 交易。仅用临时容器，MySQL 与 RabbitMQ 使用 tmpfs，退出时释放资源。

## 八个 Spring Boot 入口（2026-12-16）

- 复用本地十二个共享模块。webmvc 和 webflux 各提供基础交易、cqrs、shiro、satoken 四个独立可执行模块。基础模块的普通 JAR 复用同栈装配，测试辅助类仅进入测试类路径。用户只需选择示例和存储实现。
- 两个 CQRS 入口都要验证命令写入、投影推进前不可见、更新后可读和跨租户隔离。响应式操作不得在事件循环上等待同步结果，原有取消回滚测试保留。
- 四个鉴权入口必须实际验证身份、读写权限、租户、退出和撤销，配置与入口不符时拒绝启动。MVC 原有鉴权场景保留对 CQRS 的权限校验。
- 每个入口以独立启动类、具名测试、构件来源和临时 MySQL 上的最终可执行包 HTTP 请求验收。原有订单和 Starter 示例独立保留。
