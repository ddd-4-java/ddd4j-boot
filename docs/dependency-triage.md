# 发布前如何复核依赖扫描

发布门禁分别检查许可证和 CVSS。发现产品误识别时保留扫描原文和失败状态，向上游提交修正所需的组件证据。这里的排查结论不授予许可，也不用于过滤扫描结果。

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

## COLA 与 MySQL

`scripts/verify-license-policy.sh` 将四个运行依赖的 POM 声明与 `config/license-runtime-evidence.tsv` 比对，并生成 `licenses/runtime-artifacts.json`。本地使用非默认 Maven 仓库时，设置 `DDD4J_RUNTIME_REPOSITORY` 为解析这些依赖的仓库根目录。完整 SBOM 与 `licenses/THIRD-PARTY.txt` 仍须通过原有检查。

CatchLog、DTO 和异常组件的发布 POM 声明 LGPL 2.1。Connector/J 声明 GPL v2 附 Universal FOSS Exception。现行策略对四者均阻断。若取得新授权，先核实适用版本、再分发条件及批准范围，保留原 POM 和许可证清单。不得将运行依赖标作构建工具。

## RocketMQ 日志迁移

本线的 RocketMQ 适配器和四个使用 RocketMQ Starter 的示例保留客户端自带的重定位 SLF4J API，通过 `io.github.aliyunmq:rocketmq-slf4j-api-bridge:1.0.0` 转发给应用的 SLF4J 2 提供者。原先依赖 RocketMQ 内嵌 Logback 的日志级别、文件与滚动策略，请在宿主日志配置中设置。不要同时加载反向桥接包或再次引入 `rocketmq-logback-classic`。

执行 `./mvnw -pl :ddd4j-boot-mq-rocketmq -am clean test` 核对日志级别、参数和异常。使用 Docker 执行 `RocketMQClientIntegrationTest`，确认实际收发成功且测试未跳过。Boot 2.x 的 SLF4J 1.7 不支持此提供者，不能直接移植这项修改。

## 复现产品误匹配

`binary-evidence.json` 中的 `packages` 是报告识别的包，`candidate_products` 是该包的候选产品。每个 CVE 的 `matched_ranges` 只记录扫描器明确标记命中的版本条件。空列表表示证据不足，不表示安全。对于内嵌包，同时核对外层 JAR 和内部条目的摘要。

推送提交说明含 `[odc-compare]` 时，Verify 在原报告通过非空校验后复制漏洞库，在独立目录运行 Dependency-Check 13.1.0。对照扫描不更新该副本，不读取 NVD 密钥。两次扫描均按 CVSS 7.0 阻断，结果分别保存在 `cve/` 与 `comparison-13.1.0/`。核实两份报告的引擎版本、同一组件的 SHA-256 和实际匹配条件，再按 [OWASP 模板](https://github.com/dependency-check/DependencyCheck/blob/main/.github/ISSUE_TEMPLATE/false-positive-report.yml)为一个包与一个产品准备一份反馈。特定漏洞的组件范围问题应只列该 CVE，避免排除整个产品。

`config/license-runtime-sha256.tsv` 逐坐标固定 Maven Central 发布的 POM、JAR 摘要。变更时从 [Maven Central](https://repo.maven.apache.org/maven2/) 独立取得两个原件，核对版本、许可声明、实际依赖边与 SHA-256。不要将本机缓存的值直接写回。摘要一致仅证明原件一致，不能解除许可阻断。
