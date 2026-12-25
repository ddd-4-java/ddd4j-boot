# Spring Boot 生产发布验收

在干净的候选代码和对应 JDK 下执行 `bash scripts/verify-production.sh`。项目的 [维护矩阵](../config/consistency/ddd4j-boot-build-matrix.tsv) 指定每条线的 Java、Maven 和 Boot 版本。先准备同线 DDD4J 构件、Docker 测试环境和受控的 NVD 密钥。密钥由 CI 或凭据管理器通过环境变量 `NVD_API_KEY` 提供。

## 验收顺序

1. 工作树检查失败即停止。通过后执行 reactor、禁止 record 和脚本测试，再对整个仓库运行 `clean verify`。未跳过测试或 Enforcer。
2. 运行 `-Prelease validate` 检查发布模型。该命令不签名。单独运行全仓依赖收敛检查，确保直接和传递依赖使用同一版本。
3. 生成并验证 CycloneDX 清单，检查实际解析的 Spring 版本。此处强制使用全仓依赖树。缺少任一模块、路径与模块名不符或根坐标重复均阻断。普通清单脚本的默认回退仅覆盖待发布模块，不能代替此项。示例包还需核对实际归档和运行证据。
4. 用本次生成的同仓许可证报告和 SBOM 执行许可策略。只对实际声明了可接受选项的精确 Maven 坐标作选择。补录许可证名称后，Apache-1.1、仅有 GPL/LGPL 或缺失声明的阻断仍然有效。
5. 强制执行 CVE 扫描，CVSS 达到 7.0 即阻断。未提供凭据、缺失证据、任一命令失败或工作树出现改动时返回非零。查看 `target/release-quality` 及 Maven 测试报告。此脚本不安装、签名、发布或部署。

## Spring 补丁范围

以 [Framework 公告](https://spring.io/security/cve-2026-59374/) 和 [Boot 公告](https://spring.io/security/cve-2026-59414/) 的已核实修复版本为最低条件。见 [版本校验程序](../scripts/verify_spring_release.py)。程序拒绝版本混用、预发布版本、缺少关键组件以及无已核实同线修复的旧分支。通过这两项版本检查仍需通过完整 CVE 扫描。

企业支持版本必须由授权仓库真实提供。在引入已获得的修复版本时，同步根 POM、Boot 依赖管理及维护矩阵，重新构建并检查实际 SBOM。仅在命令行临时覆盖版本不能证明下游会解析到相同构件。保留原有维护线边界，旧分支的迁移需单独评估。

正式 release 工作流在安装和发布前执行上述检查。快照构建、通过模块级测试或生成报告均不能代替正式验收。

## 扫描运行环境

Dependency-Check 13.1.0 需要 Java 11 及以上。JDK 8 维护线须在 `DDD4J_CVE_JAVA_HOME` 指向可用的 JDK 17，托管运行器也可使用 `JAVA_HOME_17_X64`。仅扫描子进程切换 Java，构建和测试继续使用分支规定的 JDK。专用的 `ddd4j-release-cve` 配置显式启用扫描，使用环境变量名称传递凭据，避免继承旧父 POM 的跳过设置。未提供密钥时发布验收失败。

清单中的根组件只在元数据中声明一次。Spring 必需组件只能由实际依赖或可选依赖满足。仅用于测试的组件仍参与混版和补丁检查。

发布验收、Verify 和周度依赖检查均使用 Dependency-Check 13.1.0。发布验收和 Verify 支持[精确复核产品归属](dependency-triage.md#精确复核产品归属)，原始报告保留在本次验收产物中。发生复核时以下成功条件适用于完成对账的第二次扫描，周度检查继续按原始报告判定。必须同时满足 Maven 成功、报告引擎版本正确、NVD 数据时间存在、扫描条目非空，且所有已报告的 CVSS 评分低于阈值。缺少分值或已知受影响实现的预期命中时也阻断。可用 `python3 -B scripts/dependencies/check_dependencies.py --root . --validate-scan target/release-quality/cve/dependency-check-report.json` 复核报告。该命令不替代 Maven 检查。
