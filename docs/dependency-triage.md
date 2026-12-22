# 发布前如何复核依赖扫描

发布门禁分别检查许可证和 CVSS。人工复核记录不能改变门禁结果。保留原始命中和组件证据，供复查或准备上游反馈。

## 精确复核产品归属

`scripts/scan-cve.sh` 先执行不含本地纠错规则的全仓扫描。仅当 13.1.0 因 CVSS 7.0 返回阈值错误时，才读取 [本分支的产品身份记录](../config/cve-product-identities.tsv)。每行固定一个包、一个错误 CPE、命中范围及一个 CVE。校验实际版本、JAR 和内嵌文件的 SHA-256、容器在扫描中的独立记录以及完整 SBOM 中的实际实现。服务端出现、版本漂移或缺证时保留原命中。禁止按产品、包名模式或 CVE 全局排除。

扫描器默认会把同产品的文件合并到 `relatedDependencies`。代表文件变化会让其他文件的命中在复扫中才出现。两次扫描均关闭最终报告分组，仍执行全部漏洞匹配。同组每个文件都须有独立的身份记录和实际命中，不能继承代表文件的纠错结果。比较历史报告时按文件和 CVE 对账，不能直接比较分组前后的条数。

- `cve/` 保存首次扫描和二进制证据。`cve-reviewed/review.json` 记录本次确认的文件、摘要、CVE 和输入摘要。
- `cve-reviewed/exact.xml` 只供本次复扫。Dependency-Check XML 使用 SHA-1 选择单个文件，必须先通过 SHA-256 校验和唯一性检查。复扫关闭更新，沿用同一漏洞库及阈值，未使用的规则也会导致构建失败。
- `cve-reviewed/reconciled.json` 只证明两次扫描已对账。必须进一步检查复扫退出状态和剩余分值。规则或输入变化、其他匹配消失、评分变化、扫描器错误及剩余高分命中均阻断。新版本须重新取证，不能自动沿用旧记录。

## Java 8 消息客户端的验证边界

- Pulsar 和 TDMQ 共同使用父 POM 管理的 Bouncy Castle jdk18on。检查两个模块实际运行依赖树，排除旧版 jdk15on 以及 Pulsar 私有的 bouncy-castle-bc 包。另行验证 Pulsar 的客户端初始化与收发。
- ActiveMQ Artemis 保留 javax.json。Johnzon Core 1.2.21 包含 [CVE-2023-33008 修复](https://johnzon.apache.org/vulnerabilities/)。
- 检查 Pulsar 2.10.6 时区分管理端、连接器与客户端。参见 [命名空间和主题管理接口](https://pulsar.apache.org/security/CVE-2024-29834/) 及 [Kafka 连接器](https://pulsar.apache.org/security/CVE-2025-30677/) 公告。外部 BOM 无法替换客户端 JAR 内部重新打包的 Netty、Jackson、Avro 等代码，这些发现须保留并跟踪上游修复。
- ArC 即使带有多个候选 CPE，仍要核对每条漏洞的实际命中范围。匹配到 Quarkus 时应继续检查对应扩展和最终依赖。仅凭部署未启用某个扩展，不能删除命中。

## 从一个匹配追到具体代码

1. 在同一次 GitHub Actions 的 `release-quality-reports` 中取出 `cve/dependency-check-report.json`、`cve/binary-evidence.json` 和 `sbom/ddd4j-sbom.json`。用 binary-evidence.json 中的摘要核对扫描报告和 SBOM，勿拼接不同提交的报告。
2. 用 CVE 编号、`fileName` 和 `sha256` 关联匹配。`JAR` 表示直接校验了二进制。`EMBEDDED_ENTRY` 表示校验了具体内嵌条目，`jar_sha256` 单独标识容器。若扫描器只给内部 POM 摘要，不能据此断言整个 JAR 已由扫描器校验。
3. `markers` 记录匹配到的类路径，包括重定位前缀。类存在不代表运行时已启用。空列表、`NO_JAR`、`NO_DIGEST`、`OUTSIDE_REPOSITORY` 都不能单独排除漏洞。结合完整依赖图、实际发布包、应用配置和独立部署的服务复核。
4. 在原扫描环境执行 `python3 -B scripts/cve_evidence.py` 可复核，`DDD4J_REPORT_DIR` 指向本次报告根目录。匹配摘要变化或条目丢失时先恢复原构件证据，禁止把新构件与旧报告混用。

## 4.x 首轮高分匹配的复核依据

下表对应更新前每条 4.x 维护线的 21 条匹配。升级后以新扫描为准。

| 公告 | 匹配数 | 核对内容 |
| --- | ---: | --- |
| [CVE-2023-42809](https://github.com/advisories/GHSA-4hvc-qwr2-f8rv) | 1 | `ddd4j-cache` 是适配器。核对 `org.redisson:redisson`，实际 3.52.0 已超过 3.22.0 修复下限。 |
| [CVE-2023-25330](https://github.com/advisories/GHSA-32qq-m9fh-f74w) | 2 | `ddd4j-data-mybatis`、`mybatis-enhance-core` 的版本被用于匹配 MyBatis-Plus。实际 3.5.17 已超过 3.5.3.1。 |
| [CVE-2020-26945](https://github.com/advisories/GHSA-qq48-m4jx-xqh8) | 2 | 同两个适配器。实际 MyBatis 3.5.19 已超过 3.5.6。 |
| [CVE-2026-49268](https://shiro.apache.org/blog/2026/11/apache-shiro-security-advisories.html) | 1 | 核查 `shiro-core` 及 `DefaultLdapRealm` 配置。4.x 的 Shiro 2.2.1 已修复。Boot 2.x 实际带入 1.13.0，仍须单独阻断。 |
| [CVE-2023-33246](https://nvd.nist.gov/vuln/detail/CVE-2023-33246) 和 [CVE-2023-37582](https://nvd.nist.gov/vuln/detail/CVE-2023-37582) | 12 | 两项分别匹配 ONS 内的日志扩展、OpenTelemetry、协议包以及 RocketMQ 日志扩展、RocksDB 和 SLF4J API。上述库不提供所涉 Broker、Controller 或 NameServer 服务。另查实际部署的服务端版本。 |
| [CVE-2024-23321](https://github.com/advisories/GHSA-q9w2-h4cw-8ghp) | 1 | ONS 中的 `rocketmq-proto` 是协议定义，不能据此判定服务端版本或鉴权接口是否受影响。 |
| [CVE-2026-102477](https://github.com/eclipse-vertx/vertx-grpc/security/advisories/GHSA-4wvq-75mw-q6cg) | 1 | 公告对应 `vertx-grpc-server`，全仓图中未引入。被匹配的是 `vertx-core:5.1.10`。 |
| [CVE-2023-6378](https://logback.qos.ch/news-archive.html) | 1 | `rocketmq-logback-classic:1.0.1` 内含 Logback 1.3.5 和接收器。风险取决于接收器启用和网络可达性。外层 BOM 管理的 Logback 不会替换这些类。 |

## 许可证复核

核对 `licenses/THIRD-PARTY.txt` 的完整声明、`sbom/ddd4j-sbom.json` 的依赖关系与 `config/license-selections.tsv` 中的精确版本。多许可证组件只能选择报告确实列出的独立许可。名称中含 MIT、Apache 或 EPL 的附条件条款不能按片段通过。GPL2、GPLv2 等紧凑写法也要检查。

### Java EE 8 组件

以下替代工件使用 Jakarta 坐标，仍提供 `javax.*` 类型。不要直接升级到使用 `jakarta.*` 包名的下一代。

| 入口 | 依赖处理 | 复核方式 |
| --- | --- | --- |
| Hibernate 5 | 使用 JAXB API 2.3.3、Activation API 1.2.2 和事务 API 1.3.3，保持各模块原有的测试或编译作用域 | 运行 JPA 与可靠消息事务测试，核对依赖树 |
| Pulsar、TDMQ | 使用含实现的 `com.sun.activation:jakarta.activation:1.2.2` | 检查两个适配器的运行时类路径 |
| Panache 示例 | 使用 [Connector 1.7.4](https://repo.maven.apache.org/maven2/jakarta/resource/jakarta.resource-api/1.7.4/jakarta.resource-api-1.7.4.pom) 声明的 EPL 2.0 选项 | 运行 Panache 测试，核对 `javax.resource` 类型 |
| SMS4J 示例 | 由同一条线的 GlassFish JAXB 2.3 运行时提供绑定实现 | 检查完整依赖树，确认不再同时装入旧的 jaxb-core 与 jaxb-impl 2.3.0 |

父 POM 继承的 Servlet、EL 和 WebSocket API 仍需核验。Hibernate、Narayana 及 Logback 1.2 的现有许可证命中继续阻断发布。不得用新版工件的声明批准旧版本。

## COLA 与 MySQL

`scripts/verify-license-policy.sh` 将四个运行依赖的 POM 声明与 `config/license-runtime-evidence.tsv` 比对，并生成 `licenses/runtime-artifacts.json`。本地使用非默认 Maven 仓库时，设置 `DDD4J_RUNTIME_REPOSITORY` 为解析这些依赖的仓库根目录。完整 SBOM 与 `licenses/THIRD-PARTY.txt` 仍须通过原有检查。

CatchLog、DTO 和异常组件的发布 POM 声明 LGPL 2.1。Connector/J 声明 GPL v2 附 Universal FOSS Exception。现行策略对四者均阻断。若取得新授权，先核实适用版本、再分发条件及批准范围，保留原 POM 和许可证清单。不得将运行依赖标作构建工具。

## 复现产品误匹配

`binary-evidence.json` 中的 `packages` 是报告识别的包，`candidate_products` 是该包的候选产品。每个 CVE 的 `matched_ranges` 只记录扫描器明确标记命中的版本条件。空列表表示证据不足，不表示安全。对于内嵌包，同时核对外层 JAR 和内部条目的摘要。

Verify 默认用 13.1.0 扫描。推送提交说明含 `[odc-compare]` 时，在主报告通过非空和引擎版本检查后，另用数据库副本运行 12.2.2，结果保存在 `comparison-12.2.2/`。原始 13.1.0 报告位于 `cve/`。两次均保留 CVSS 7.0 阻断。对照扫描不更新副本，不接收 NVD 密钥。比对文件及 SHA-256 多重集合、NVD 时间和匹配范围后，按 [OWASP 模板](https://github.com/dependency-check/DependencyCheck/blob/main/.github/ISSUE_TEMPLATE/false-positive-report.yml) 区分产品识别错误和单条公告适用性问题。

`config/license-runtime-sha256.tsv` 逐坐标固定 Maven Central 发布的 POM、JAR 摘要。变更时从 [Maven Central](https://repo.maven.apache.org/maven2/) 独立取得两个原件，核对版本、许可声明、实际依赖边与 SHA-256。不要将本机缓存的值直接写回。摘要一致仅证明原件一致，不能解除许可阻断。

## 扫描覆盖

发布和周度任务均启用 `ddd4j-release-cve`。Dependency-Check 的聚合目标读取各子项目的插件配置。仅修改根项目的 `skip` 会遗漏扩展和部分示例。普通构建仍跳过该插件，扫描凭据仅从 `NVD_API_KEY` 读取。

发布验收对照 `config/license-runtime-sha256.tsv`，要求原始报告与复扫报告分别列出三个 COLA 构件和 Connector/J 的 Maven 坐标、文件名与精确摘要。查看各目录的 `runtime-coverage.json`。这只证明四个运行构件参与了扫描，许可证策略仍然独立执行。

## OpenTelemetry 的实现与平台

Java 工件与其他语言 SDK 可能被映射到同一个产品名。Go SDK 的主机资源检测公告仅适用于对应的 Go 实现。判断时核对单条漏洞命中的目标平台。以下公告分别针对不同语言。

- Go 的 [CVE-2026-24051](https://github.com/open-telemetry/opentelemetry-go/security/advisories/GHSA-9h8m-3fm2-qjrq)、[CVE-2026-39883](https://github.com/open-telemetry/opentelemetry-go/security/advisories/GHSA-hfvc-g4fc-pqhx)、[CVE-2026-39882](https://github.com/open-telemetry/opentelemetry-go/security/advisories/GHSA-w8rr-5gcm-pp58) 和 [CVE-2026-41178](https://github.com/open-telemetry/opentelemetry-go/security/advisories/GHSA-5wrp-cwcj-q835)
- [C++ 的 CVE-2026-44967](https://github.com/open-telemetry/opentelemetry-cpp/security/advisories/GHSA-5qhm-4rfp-qqvj)
- [Node.js 的 CVE-2026-54285](https://github.com/open-telemetry/opentelemetry-js/security/advisories/GHSA-8988-4f7v-96qf)

只有本线表中固定的 Java JAR、文件摘要、公告、上游安全公告的完整链接和目标平台全部吻合，扫描报告及 SBOM 也确认 Java API 与 SDK 的确切版本时，才能生成逐文件复核项。新增版本先逐个检查 JAR 内的 Java 类、嵌套库及本机代码。目标平台不明、出现其他候选产品、同坐标多版本或 Java 平台公告时，保留原始结果。发布仍以实际复扫和完整对账为准。

## 扩展与示例的取证

对 `.js.gz` 保留外层 JAR、压缩成员和解压内容的 SHA-256。遇到路径歧义、解压错误、超出 64 MiB 或摘要不符时取证失败。相同脚本的明文与压缩命中均计入报告。

按各分支实际扫描结果维护 `config/cve-product-identities.tsv`。以下判断仅适用于表内精确版本、文件和公告组合。

- PF4J 扩展与 Spring 适配包不提供核心插件加载器。需在报告中确认唯一的 PF4J 3.15.0 核心包及其摘要，并排除包含核心实现的适配包。参见 [PF4J 解压路径修复](https://github.com/pf4j/pf4j/commit/20c2f80089d1ea779e22c2de5f109a0bce4e1b14)。
- RocketMQ 协议模型和 Spring 启动器不含 Broker、Controller 或 NameServer。沿用服务端存在即阻断纠错的约束。MyBatis R2DBC 适配器需同时核对 MyBatis 与 MyBatis-Plus 的真实版本。
- Pulsar 内嵌的 Apache Avro Protobuf Java 模块与 [Hamba Go 公告](https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45) 涉及的实现不同。只有内外摘要和公告链接同时符合才允许纠错。
- Easy4J 的 `dozer-extra-converters` 仅包含额外转换器，`CVE-2014-9515` 的版本范围到 Dozer 5.5.1 为止。纠错要求依赖图与扫描报告同时包含 `dozer-core` 6.5.2。

若依赖图含多个版本或仅有项目 POM，保留原命中。双候选复核只适用于下文列出的 Dubbo 适配器和 `org.apache.avro:avro-protobuf:1.11.4`。每条记录必须恰好包含已核实的两个候选，实际命中的版本范围只能指向错误产品。不能用示例范围、可达性猜测或本地复核结论放行。

### 扫描文件与示例依赖

对 WebJar 中的压缩脚本，扫描路径应为 `<文件名>.gz/<文件名>`。每条记录都要能对应到唯一的外层 JAR 和实际压缩成员。若报告单列了压缩成员，也要逐一核对摘要。压缩成员限 16 MiB，解压内容限 64 MiB。截断、尾部多余数据、重复记录和摘要不符均使取证失败。

[OpenTelemetry JavaScript 公告](https://github.com/open-telemetry/opentelemetry-js/security/advisories/GHSA-8988-4f7v-96qf)只适用于指定平台。只有公告来源、平台、Java 工件摘要、扫描报告与 SBOM 中的实际版本都能对应时，才可按身份表复核。Java 公告、跨平台歧义和同组件多版本仍按原门禁处理。

R2DBC WebFlux 示例的同步、响应式客户端、核心与 BSON 统一使用 5.13.0。`SampleMongoConfiguration` 复用 Boot 的客户端创建逻辑，改用 `TransportSettings` 配置 Netty，保留用户指定的传输。Spring Data MongoDB 的独立风险仍按实际版本检查。可从仓库根目录运行 `./mvnw -pl :ddd4j-boot-sample-starter-r2dbc-webflux -am dependency:tree -Dincludes=org.mongodb`核对实际版本。

WebFlux 示例中，旧的 Swagger Bootstrap UI 1.9.6 与 Knife4j 都提供同名的 `doc.html`。保留示例使用的 OpenAPI 3 启动器和 Knife4j 页面，移除重复的旧页面及其内嵌的 Axios 资源。保留新页面的依赖扫描及资源取证。

本线 Boot 2.3.12.RELEASE 在 JDK 8 上使用 Framework 5.3.39 和 Security 5.8.16。旧 R2DBC WebFlux 示例依赖 Reactor Core 3.4.41 的 ContextView 和 subscriberContext，HTTP 与数据库驱动使用同一套 Reactor Netty 1.0.48。只引入示例使用的 HTTP 和 TCP 能力，避免聚合包额外引入实验性 QUIC 和另一版本的 Brave 集成。

用 `SecurityConfigCompatibilityTest` 加载示例安全配置并在回环地址启动随机端口。验证监控路径可访问、未认证请求返回 401、已认证但未获授权的请求返回 403。用例使用隔离路由，不执行 DemoApplication 的集合重建逻辑。版本统一后仍须独立验证安全基线和公告。

上表的 `rocketmq-logback-classic:1.0.1` 记录来自旧版依赖图。Boot 2.x 的 RocketMQ 适配器排除该内嵌后端，通过 `rocketmq-slf4j-api` 的服务发现将日志写入应用的 SLF4J 1.7 后端。原有日志名称、级别、异常与 MDC 由应用管理，客户端的按键栈仍由客户端 API 管理。日志输出位置随应用的日志配置变化。

四个引入 RocketMQ 启动器的消息示例在运行时加载该适配器。组合其他客户端时，检查运行时依赖树，避免再次引入内嵌后端或其他 RocketMQ 日志提供者。打包时保留 `META-INF/services/org.apache.rocketmq.logging.org.slf4j.spi.SLF4JServiceProvider`。可运行 `RocketMqLoggingTest` 核对服务发现和实际输出，再运行 `RocketMQClientIntegrationTest` 核对收发消息。

RocketMQ 适配模块与四个消息示例使用配套的 OpenTelemetry SDK 和导出器。OkHttp 的发送线程需要兼容的 Okio。回归时检查本机 OTLP 接收端收到计数器，并验证 Prometheus 抓取结果。仅构造发送器无法发现发送时的链接错误。

Pulsar 与 TDMQ 引用 2.10.6 的 `pulsar-client-original`，避免继续加载旧客户端中重定位的 Netty 等实现。消息加密仍由同版 `pulsar-client-messagecrypto-bc` 提供。部署前检查实际运行类路径，确保没有其他依赖再次引入 `pulsar-client`。这项调整不消除客户端自身或独立服务端的告警。

示例已将官方 Swagger UI WebJar 5.36.0 替换为重建的静态资源。原包内嵌的 DOMPurify 3.4.17 涉及 [CVE-2026-140391](https://github.com/cure53/DOMPurify/security/advisories/GHSA-qm7q-q8h9-jg8q) 和 [CVE-2026-144292](https://github.com/cure53/DOMPurify/security/advisories/GHSA-hrxw-jjj6-2g2j)，保留扫描结果。

## Swagger UI 中的 DOMPurify

官方 WebJar `org.webjars:swagger-ui:5.36.0` 的 `swagger-ui-bundle.js` 和 `swagger-ui-es-bundle.js` 内嵌 DOMPurify 3.4.17。父 POM 单独管理 DOMPurify 不会替换已经打包到 JavaScript 的实现。升级后须直接检查这两个脚本的版本及 SHA-256，验证文档入口、静态资源和接口加载。

[上游公告一](https://github.com/cure53/DOMPurify/security/advisories/GHSA-hrxw-jjj6-2g2j)和[公告二](https://github.com/cure53/DOMPurify/security/advisories/GHSA-qm7q-q8h9-jg8q)涉及 `SAFE_FOR_TEMPLATES`。示例未显式开启这个选项不能作为全局豁免。原始及复扫目录的 `runtime-coverage.json` 用 `unscored` 单列无数值评分的告警。用文件名、摘要和编号与 `cve/binary-evidence.json` 对账。空的 `scores` 表示缺少数值评分，仍然阻断。已确认的旧包和两份旧脚本即使被扫描器漏报，也会触发独立校验。

## Dubbo 适配器双候选

`config/cve-product-identities.tsv` 逐条记录外层 Dubbo JAR 和内嵌适配器 POM 的坐标、路径、SHA-256、错误 CPE、CVE 与唯一区间。执行 `scripts/scan-cve.sh` 时保留原始报告，复扫只纠正同时满足上述条件和公告来源的非 Dubbo 命中。

- `dubbo-configcenter-apollo` 对接携程 Apollo，CVE-2015-10043 指向 [abreen/Apollo](https://github.com/abreen/Apollo/commit/6206406630780bbd074aff34f4683fb764faba71)。
- ZooKeeper 适配器的 POM 版本取自 Dubbo。[ZooKeeper 公告](https://zookeeper.apache.org/security/)涉及 ZooKeeper 本身。实际依赖图、扫描条目或外包类出现对应实现时保留阻断。
- 仅 3.3.6 的 `dubbo-mutiny` 涉及同名监控设备。另行核验 SmallRye Mutiny 的版本、扫描记录和真实 JAR。
- Dubbo 自身命中、第三个候选、新公告、其他区间和未列出的低分命中均保留。`cve-reviewed/review.json` 与 `reconciled.json` 可追踪原始扫描和复扫差异。

## Swagger UI 示例资源

11 个示例从 `ddd4j-boot-sample-swagger-ui` 读取 `META-INF/resources/webjars/swagger-ui/5.36.0/`。上游 WebJar 版本仅用于依赖管理，实际依赖树排除该包。示例资源 JAR 不安装或发布。保留文档入口、Knife4j 和 Springdoc。通过 webjars-locator.properties 提供版本映射，支持 Spring MVC 和 WebFlux 的 Lite 资源解析器。

在仓库根用 Python 3.12+、Node 24.18.0 和 npm 12.2.0 执行 `python3 scripts/rebuild_swagger_ui.py`。脚本校验 [Swagger UI v5.36.0 源码](https://github.com/swagger-api/swagger-ui/releases/tag/v5.36.0) 的 SHA-256，仅替换锁文件中 [DOMPurify 3.5.1](https://github.com/cure53/DOMPurify/releases/tag/3.5.1) 的版本、来源和完整性，固定构建元数据，重编浏览器与 ES bundle。其余静态文件取自该标签。默认逐文件比较，`--archive` 可指定已下载的源码压缩包，`--write` 用于重新生成。Maven 构建无需 Node 或联网执行前端脚本。

随包保留 Swagger UI 和 DOMPurify 的许可文本、NOTICE 和依赖声明，仅清理许可文本行尾空格。全仓 SBOM 记录两种 npm 组件及资源关系。`swagger-coverage.json` 记录 JAR、清单、脚本和扫描报告的 SHA-256。旧 WebJar、旧脚本哈希、未评分公告、缺失覆盖和非预期字节继续阻断。COLA 和 MySQL 的许可策略独立执行。

## 如何复核实际的运行时制品

核对 Dubbo JAR 的摘要和内嵌 POM 路径，再检查全部类路径。发现适配器同时携带对应实现时，不能用适配器身份纠错。

Avro Protobuf 的 Java 工件须与 [Hamba 的 Go 公告](https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45) 区分。`CVE-2023-37475` 的命中范围必须明确指向 Go。复核时同时检查 Avro 与 Protobuf 两个候选、Java 适配器的精确摘要，以及 SBOM 和扫描报告中独立的 `org.apache.avro:avro:1.11.4`。其他版本、公告或候选组合保留原命中。

MyBatis 示例的项目版本与 MyBatis 和 MyBatis-Plus 的库版本分别核验。先完整构建，再生成全量 SBOM。扫描器对本地项目只给出虚拟坐标时，核验固定源码 POM、当前打包的类及编译输出。只有经过核实的唯一示例包与具体公告才能进入复扫，两个文件的 SHA-256 记在 `cve-reviewed/review.json` 的 `sample` 字段。实际 MyBatis 依赖仍独立扫描。

查看 `licenses/runtime-artifacts.json` 中的 `embedded_pom_sha256` 和 `api`，可复核 COLA 的三个 JAR、内嵌 POM 及对应接口。发布 POM 与内嵌声明不一致时检查失败。两者一致仍须通过原有许可策略。

## 复核许可证阻断

构建后执行 `./scripts/generate-sbom.sh --full-reactor`、`./scripts/generate-license-report.sh` 和 `./scripts/verify-license-policy.sh`。在同一份发布报告的 `licenses/` 下核对三个文件。

- `THIRD-PARTY-policy-violations.txt` 保留策略阻断和证据校验错误。
- `license-conflicts.json` 按坐标保留清单的全部许可名称、触发阻断的名称、已有选择和一条模块依赖路径。`declared` 标明直接或继承声明所在的 POM 及其 SHA-256。清单可能简写许可名称。空路径或 `declaration_error` 表示证据不完整，不能据此放行。
- `runtime-artifacts.json` 保留 COLA 内嵌 POM 和 API 的核验结果。Connector/J 另查实际数据源、JDBC 驱动注册和 JAR 内的 LICENSE 摘要。POM 摘要与固定值不同时，应使用隔离仓库重新取得原始制品，不要覆盖本机缓存或替换固定值。

从模块路径确认分发范围。更换依赖或选择双许可证前，核对精确版本的原始授权。补充报告不会改变许可证选择或降低发布门槛。

### Thymeleaf 与 Connector/J 的实物核验

Verify 用 Maven Central 的 SHA-256 核对 Thymeleaf 3.1.5.RELEASE 核心及当前 Spring 适配器的 POM、JAR。只有 GitHub 托管运行器使用临时缓存修复，替换前校验两个文件，把未通过的缓存移到本次运行的临时目录。原始和复核报告分别记录 `thymeleaf-coverage.json`，绑定扫描报告哈希和实物摘要。开发机不会自动替换文件。

只有 2.3.x 至 2.7.x 及 3.0.x 已核实的空 Starter 有对应规则。完整依赖图必须能从 Starter 直接追到适配器，再到引擎。只有 Boot 和 Thymeleaf 两个候选同时出现，且 CVE-2023-38286、CVE-2026-40477 或 CVE-2026-40478 的产品、区间、公告和实物证据完全对应时，复核才可纠正该条归属。Boot 自身、引擎和适配器上的命中保留。原始报告、逐条对账及 CVSS 7.0 门槛保持不变。

`licenses/runtime-artifacts.json` 还核对 Connector/J 的 LICENSE 摘要、JDBC 服务提供者和驱动类。COLA 的三个组件和 MySQL 驱动保持在运行时依赖图中。核验结果不能替代许可批准，现有许可策略继续阻断这四项。

### Panache 与 Quarkus 发行版公告

Boot 2.x 的独立 Panache 示例只提供持久化适配，排除 `quarkus-ide-launcher:1.13.7.Final`。该包把 jsoup 1.11.3 和 Gradle 6.8.3 封装为 `.ide-launcher-res`，升级外层依赖不会改变这些字节。需要 IDE 或 JBang 启动的 Quarkus 宿主应自行提供经过安全验证的匹配工具链。普通 Boot 启动、ORM、Arc、仓储与 SPI 的验收保持不变。运行 `./mvnw -pl :ddd4j-boot-sample-infrastructure-panache -am package` 可验证独立适配器。

检查 `cve-reviewed/review.json` 中的 `quarkus` 字段。Boot 2.x 复核绑定完整依赖图、18 个 Quarkus 构件和 7 个实际实现或载体，额外核对 ONS 内 Netty 的重定位解码器和内嵌 POM。`config/cve-quarkus-advisories.tsv` 列出 10 条第三方公告及其上游依据。实际包、候选产品集合、NVD 软件范围、公告链接和二进制摘要必须一致。Gradle 与 CBOR 还须在已核验的依赖图、扫描坐标和 Quarkus 载荷中均不存在。仅对 Quarkus 文件上的精确发行版关联逐条复扫，独立库的报告和 Quarkus 自身公告不变。

其他版本线只核对实际启动器及内嵌 Gradle 版本，不套用旧线纠错。依赖升级后原证据失效，应逐项核对原始报告、全量 SBOM、发布构件和新增范围，禁止直接用新摘要替换审计基准。

### 区分产品范围与实际模块

从 `release-quality-reports` 的 `cve-reviewed/review.json` 读取 `modules`。用 `records` 中的 Maven 包标识和 CVE 对照 `config/cve-module-advisories.tsv` 中的实现类或包路径、相关模块和上游公告。`modules.modules` 列出依赖图内的相关模块，`classes` 记录逐包类数量。

| 结果 | 如何复核 |
|---|---|
| `IMPLEMENTATION` | JAR 内存在相关类或命名空间。结合公告检查使用方式，不能只凭类存在认定可利用。 |
| `RELATED_MODULE` | 命中涉及的模块，但没有找到指定的类标记。保留阻断。 |
| `OWNER_ELSEWHERE` | 本文件不含对应实现，依赖图中还有相关模块。必须追查真实实现。 |
| `NO_OWNER_IN_GRAPH` | 本文件与依赖图均未找到已知的相应模块。不得据此推断整个产品安全。 |
| `UNVERIFIED` 或 `unverified` | 证据不完整或版本、图、文件、候选、公告区间变化，回到原始报告。 |
| `no_matches` | 没有本清单中的匹配。其他公告仍按原有门禁执行。 |

例如 `PartEventHttpMessageReader` 位于 `spring-web`，不能只核对 `spring-webflux`。Actuator Starter 的空 JAR 仍可能带入运行模块。只有下述精确组合可以进入独立复扫。发布仍须独立检查 Spring 补丁下限和许可证。

复核时先确认 `modules.selected` 中的每个包和公告都出现在首次原始报告。完整图、二进制清单、逐文件判定集合、实际实现或 NVD 公告任一不吻合，均不能沿用原来的批准。

- `OWNER_ELSEWHERE` 还要求同一 Maven 组、同一版本、同一 CVE 的实现记录（Jetty 的两个例外见下文）保留在复扫中。不同版本之间不能互相作证。
- `NO_OWNER_IN_GRAPH` 限于核实过的 DevTools、spring-websocket、10 个 Quarkus 模块公告和下列独立模块公告。只对固定图、固定文件和公告组合生效。引入这些模块后须重新核验。
- `IMPLEMENTATION`、`RELATED_MODULE` 以及无法确认的匹配一律不作纠正。复扫需逐项还原批准记录，并与原始扫描的文件、NVD 时间和所有剩余匹配对账。

### Spring Security、Jetty 与 Artemis 的归属依据

在 `config/cve-module-advisories.tsv` 按 CVE 查上游公告、扫描器原始引用和实现类。每次复核须同时核验完整依赖图、同版本实现和文件摘要。即使没有 CPE，Jetty 的 `websocket-api` 也要核对实物。任一文件出现实现类或无法归类的记录时，不能再用该公告的“模块不存在”结论。

| 公告 | 复核依据 | 继续阻断的边界 |
| --- | --- | --- |
| Spring Security 2026-22732、47838、47841 | Servlet 响应头、X.509 与 WebAuthn 位于 `spring-security-web` | 保留包含相应实现的 Web 模块 |
| Spring Security 2026-40988、41707、59270 | 分别查 SAML 服务提供者、OAuth2 JOSE 的 DPoP 解码工厂、LDAP 的 UnboundIdContainer | 仅在已核实的图中未引入对应独立模块时纠正 |
| Jetty 2026-2332、10050 | `org.eclipse.jetty.websocket` 与 `org.eclipse.jetty` 的关联记录须分别保留同版本 `jetty-http`、`jetty-security` 的同一公告 | 其他组、其他版本、其他实现均不能替代。仅 2026-5795 可按独立 JASPI 模块缺失复核 |
| Artemis 2023-50780、2026-27446、49362、49363、57967、67593 | 依次检查管理端、服务端联合连接、队列及拓扑处理、会话重连与 OpenWire 协议模块 | 仅对未引入相应服务端实现的客户端依赖图纠正，外部 Broker 需独立检查 |
| Artemis 2026-49364 | `artemis-core-client` 内有 DiscoveryGroup 和 ServerLocatorImpl | 即使未打包服务端，也保留客户端发现链路的风险记录 |

原报告和独立复扫都保留 CVSS 7.0。模块复核不替代 Spring 安全基线或许可证审核。

## Spring 版本与模块归属复核

发布作业以完整 SBOM 核对 Boot、Framework 和 Integration 的版本。Integration 必须包含 Core、Stream 和 MQTT，测试范围的条目不能替代运行时依赖。即使许可证或版本检查失败，仍执行 NVD 扫描并保留失败结论。

| 公告 | 实现所在模块 | 复核边界 |
| --- | --- | --- |
| [CVE-2026-40987](https://spring.io/security/cve-2026-40987/) | Integration File 的远程文件同步器 | 核对 File、FTP、SFTP、SMB 及实现类 |
| [CVE-2026-47864](https://spring.io/security/cve-2026-47864/) | Integration HTTP 的 `SerializingHttpMessageConverter` | 核对 HTTP 模块与转换器 |
| [CVE-2026-59307](https://spring.io/security/cve-2026-59307/) | Integration JDBC 的 `JdbcMessageStore` | 核对 JDBC 模块与消息存储实现 |
| [CVE-2026-59324](https://spring.io/security/cve-2026-59324/) | Integration Core 的 `fluxTransform` | 保留 Core 的命中，6.5.10 仍低于公告下限 6.5.11 |
| [CVE-2026-49268](https://shiro.apache.org/security-reports.html) | Shiro Core 的 `DefaultLdapRealm` | 保留 Core 的命中，不能用业务未启用 LDAP 作为放行依据 |

前三项只有在已核实的完整图中缺少独立模块、受检文件均不含实现且结论一致时才允许复核。后两项要求同版本 Core 的实际命中保留。包坐标、文件摘要、候选 CPE、公告内容、影响区间、依赖图和命中集合都须匹配 `config/cve-module-*.tsv`。证据变化时保留原始阻断，两轮扫描均使用 CVSS 7.0。COLA 与 MySQL 仍按原许可证策略独立检查。

### Spring 公告涉及的实现文件

仅对下表指定的公告与文件复核。审计使用 `config/cve-module-advisories.tsv` 的公告链接及 `scripts/module_evidence.py` 的精确实现路径。每个列出的实现包都必须具有同版本、同 CVE 的实际命中并保留至复扫。整个依赖图、原始判定集合、文件摘要及公告区间仍需匹配。

| 公告编号 | 核实不含对应实现的文件 | 必须保留的实现 |
| --- | --- | --- |
| CVE-2026-22731、22733 | `spring-boot-starter-actuator` 只含 MANIFEST 和许可证、NOTICE | 直接依赖的 `spring-boot-actuator-autoconfigure` 中的 EndpointRequest。另保留 Actuator 关联项 |
| CVE-2026-41842 | `spring-web` | WebMVC 与 WebFlux 各自的 VersionResourceResolver |
| CVE-2026-47885、47889、47891 | `spring-webflux` | `spring-web` 中对应的 PartEventHttpMessageReader、JettyCoreServerHttpResponse 或 Aalto 解码器 |
| CVE-2026-47892 | `spring-web` | WebMVC 与 WebFlux 各自的 RequestPredicates 内部 HeadersPredicate |
| CVE-2026-59313 | `spring-web` | `spring-webmvc` 中的 SseServerResponse 内部 DefaultSseBuilder |

[CVE-2026-47893](https://spring.io/security/cve-2026-47893/) 中的 `HandshakeWebSocketService` 位于 `spring-webflux`。[CVE-2026-40973](https://spring.io/security/cve-2026-40973/) 中的 `ApplicationTemp` 位于 `spring-boot`。对应版本的 `spring-web` 和 `spring-boot-autoconfigure` 已逐文件核对源码与实际 JAR。仅当同版本实现包保留该公告命中、指定类路径唯一、候选包不含同名类且固定摘要和全部扫描证据一致时，才能纠正重复归属。该纠正不修复应用所使用的 Spring 版本。

其他涉及数据绑定、视图片段、Actuator 等行为的关联项仍保留。不得把某个包在一个公告下的结论用于其他公告，或以业务未启用为由排除风险。
