#!/usr/bin/env python3
"""构建 Spring Boot 2.x 商品交易示例，核查实际执行的测试、本地依赖和 JAR 行为。"""
import argparse
from collections import Counter
from hashlib import sha256
import os
from pathlib import Path
import subprocess
import sys
from xml.etree import ElementTree as ET
from zipfile import BadZipFile, ZipFile

ROOT = Path(__file__).resolve().parents[1]
SAMPLES = ROOT / "ddd4j-boot-samples"
PREFIX = "ddd4j-boot-sample-"
MVC = PREFIX + "webmvc"
FLUX = PREFIX + "webflux"
PANACHE = PREFIX + "infrastructure-panache"
TRADE = "io.ddd4j.boot.sample.trade"
# 防止底座示例、独立 Panache 运行时、未使用的旧 Starter 或重复的 OpenAPI 注解进入宿主。
CHECKED_PREFIXES = (PREFIX, "ddd4j-sample-", "ddd4j-data-panache-", "quarkus-",
                    "cola-component-", "swagger-annotations-jakarta-")
UPSTREAM = (
    "parent", "web-webmvc", "web-webflux", "runtime-spring", "auth-spring", "auth-shiro", "auth-satoken",
    "data-event-store-jpa", "data-mq-store-jpa", "mq-core", "data-jpa", "data-mybatis",
    "data-mybatisplus", "data-r2dbc", "data-panache", "ddd-rules-cola", "bom",
)
COMMON = {"bootstrap", "adapter-http", "app", "client", "domain", "infrastructure-common"}
MVC_RUNTIME = COMMON | {"infrastructure-jpa", "infrastructure-mybatis", "infrastructure-mybatisplus"}
FLUX_RUNTIME = COMMON | {"infrastructure-r2dbc"}
MVC_PACKAGE = "io.ddd4j.boot.sample.catalog."
FLUX_PACKAGE = "io.ddd4j.boot.sample.reactive."
AUTH_CASES = {"enforcesMembershipAndRevocation", "rejectsMismatchedProvider"}
SUITES = {
    MVC: (MVC_PACKAGE + "CatalogApplicationTest", {
        f"sharesStorageAndHttpContracts(String)[{index}]" for index in range(1, 4)
    }, MVC_RUNTIME),
    MVC + "-cqrs": (MVC_PACKAGE + "CatalogCqrsApplicationTest", {
        f"writesAndProjectsWithinTenant(String)[{index}]" for index in range(1, 4)
    }, MVC_RUNTIME | {"webmvc"}),
    MVC + "-shiro": (MVC_PACKAGE + "CatalogShiroApplicationTest", AUTH_CASES,
                     MVC_RUNTIME | {"webmvc", "webmvc-cqrs"}),
    MVC + "-satoken": (MVC_PACKAGE + "CatalogSaTokenApplicationTest", AUTH_CASES,
                       MVC_RUNTIME | {"webmvc", "webmvc-cqrs"}),
    FLUX: (FLUX_PACKAGE + "ReactiveCatalogTest", {
        "servesOrdersOnReactiveThreadsAndPublishesOnlyOnce",
        "cancellationRollsBackBothRowsAndReleasesConnection",
    }, FLUX_RUNTIME),
    FLUX + "-cqrs": (FLUX_PACKAGE + "ReactiveCqrsApplicationTest", {
        "writesThroughCommandsAndRefreshesTenantScopedProjection",
    }, FLUX_RUNTIME | {"webflux"}),
    FLUX + "-shiro": (FLUX_PACKAGE + "ReactiveShiroApplicationTest", AUTH_CASES,
                      FLUX_RUNTIME | {"webflux"}),
    FLUX + "-satoken": (FLUX_PACKAGE + "ReactiveSaTokenApplicationTest", AUTH_CASES,
                        FLUX_RUNTIME | {"webflux"}),
}
LAUNCHERS = {name: suite[:-len("Test")] for name, (suite, _, _) in SUITES.items()}
LAUNCHERS[FLUX] = FLUX_PACKAGE + "ReactiveCatalogApplication"
TRADE_SUITES = {
    ("app", "app.integration.ReliableOrderEndToEndTest"): {
        "orderOutboxKafkaInboxAndProjectionCommitOnceAcrossDuplicateDelivery",
        "rabbitOrderOutboxInboxAndProjectionCommitOnceAcrossRealRequeue",
        "rabbitUnroutableMessageReschedulesAndCanRecover",
        "kafkaConnectionFailureReschedulesAndRealBrokerRecoveryPublishes",
        "consumerFailureRollsBackInboxProjectionAndCheckpointBeforeRetry",
        "outboxDatabaseFailureRollsBackCommittedOrderInMySql",
        "shouldRedeliverToKafkaAfterConfirmationIsLost",
        "shouldPreserveCausalHeadersAcrossJdbcOutboxClaim",
    },
    ("bootstrap", "CatalogTradeTest"): {
        "catalogTransactionScopesAndRestoresTenant",
        "databaseTranslatesDuplicateSkuAndRollsBackItsParent",
        "startupAndRestartPreserveTenantScopedOrderSnapshots",
        "catalogCommandsWriteBeforeProjectionAndProjectionRebuildsFromTradeTables",
        "paymentUpdatesTradeFactsAndPreservesTheOriginalSnapshot",
        "paymentRetryAfterPostCommitPublicationFailureDoesNotPublishTwice",
        "cancellationAndFulfillmentUseTheSeparateTradeStates",
        "excludesRowsOutsideTheRequestedAlternatives",
        "verifiesAggregatePersistenceContract",
        "replaysOriginalPaymentAfterRestartAndSubsequentChanges",
        "distinguishesLegacyReceiptsFromAnIncompleteMigration",
    },
    ("bootstrap", "R2dbcCatalogTest"): {
        "commitsBeforePublishingAndRollsBackDuplicateSku",
        "cancellationRollsBackParentAndSkuAndKeepsQueryScope",
        "maintainsScopedGoodsAndSkuPrices",
        "reactiveAggregateWritesRejectStaleSnapshots",
        "reactivePaymentSnapshotSurvivesCancellation",
    },
    ("infrastructure-jpa", "infrastructure.jpa.CatalogMaintenanceTest"): {
        "scopedPageAndSkuChangesKeepIdentityAndAudit",
    },
}


def verify_tests(target, suite_name, required):
    suite = ET.parse(target / "surefire-reports" / ("TEST-" + suite_name + ".xml")).getroot()
    cases = suite.findall("testcase")
    if (suite.get("name") != suite_name or suite.get("tests") != str(len(cases))
            or any(suite.get(k) != "0" for k in ("failures", "errors", "skipped"))
            or any(case.find(tag) is not None for case in cases for tag in ("failure", "error", "skipped"))):
        raise ValueError(f"{suite_name} 的执行报告不完整或存在未通过的测试")
    executed = Counter(c.get("name") for c in cases if c.get("classname") == suite_name)
    invalid = sorted(case for case in required if executed[case] != 1)
    if invalid:
        raise ValueError(f"{suite_name} 缺少或重复执行必需场景 {invalid}")

    return suite, len(cases)


def verify_trade_tests(samples):
    count = 0
    for (module, suite), required in TRADE_SUITES.items():
        target = samples / (PREFIX + module) / "target"
        _, executed = verify_tests(target, TRADE + "." + suite, required)
        count += executed
    return count


def local_jar(module, version, tests=False):
    if module.name in SUITES:
        path = module / "target" / (module.name + ("-tests.jar" if tests else ".jar"))
    else:
        path = module / "target" / f"{module.name}-{version}.jar"
    if not path.is_file() or path.resolve() != path:
        raise ValueError(f"缺少本次构建的本地构件 {path}")
    descriptor = f"META-INF/maven/io.ddd4j.boot/{module.name}/pom.properties"
    expected = {"groupId=io.ddd4j.boot", "artifactId=" + module.name, "version=" + version}
    with ZipFile(path) as jar:
        if descriptor not in jar.namelist() or not expected.issubset(jar.read(descriptor).decode().splitlines()):
            raise ValueError(f"{path.name} 的 Maven 坐标与 Boot 构建不一致")
        if module.name in SUITES:
            required = SUITES[module.name][0] if tests else LAUNCHERS[module.name]
            if required.replace(".", "/") + ".class" not in jar.namelist():
                raise ValueError(f"{path.name} 缺少 {required}")
        elif not any(n.startswith(TRADE.replace(".", "/") + "/") and n.endswith(".class") for n in jar.namelist()):
            raise ValueError(f"{path.name} 缺少本地商品交易代码")
    return path


def verify_classes(path, tests=False):
    # Surefire 使用 target/classes 时，逐一核对字节码、Mapper XML、SPI 和其他资源。
    classes = path.parent / ("test-classes" if tests else "classes")
    files = {f.relative_to(classes).as_posix(): f for f in classes.rglob("*") if f.is_file()}
    with ZipFile(path) as jar:
        payload = [n for n in jar.namelist() if not n.endswith("/") and n != "META-INF/MANIFEST.MF"
                   and not n.startswith("META-INF/maven/")]
        if Counter(payload) != Counter(files.keys()):
            raise ValueError(f"{path.name} 文件清单与测试使用的 classes 目录不一致")
        for name, file in files.items():
            if sha256(file.read_bytes()).digest() != sha256(jar.read(name)).digest():
                raise ValueError(f"{path.name} 的 {name} 内容与测试不一致")


def verify_launcher(module, archive, plain):
    # JAR 清单会在长属性中插入换行及前导空格。只读取主段，避免同名分段遮蔽错误入口。
    if archive.namelist().count("META-INF/MANIFEST.MF") != 1:
        raise ValueError(f"{module.name} 的启动清单缺失或重复")
    manifest = archive.read("META-INF/MANIFEST.MF").decode().replace("\r\n", "\n")
    headers = manifest.split("\n\n", 1)[0].replace("\n ", "").splitlines()
    if [h for h in headers if h.startswith("Start-Class:")] != ["Start-Class: " + LAUNCHERS[module.name]]:
        raise ValueError(f"{module.name} 的启动类不匹配")
    prefix = "BOOT-INF/classes/"
    with ZipFile(plain) as jar:
        expected = [n for n in jar.namelist() if not n.endswith("/") and n != "META-INF/MANIFEST.MF"
                    and not n.startswith("META-INF/maven/")]
        actual = [n[len(prefix):] for n in archive.namelist() if n.startswith(prefix) and not n.endswith("/")]
        if Counter(actual) != Counter(expected):
            raise ValueError(f"{module.name} 的启动模块文件清单与普通 JAR 不一致")
        for name in expected:
            if jar.read(name) != archive.read(prefix + name):
                raise ValueError(f"{module.name} 的启动模块内容与测试不一致 {name}")


def verify_module(module, version):
    module = module.resolve()
    suite_name, required, runtime = SUITES[module.name]
    target = module / "target"
    suite, count = verify_tests(target, suite_name, required)
    prop = suite.find("./properties/property[@name='surefire.test.class.path']")
    if prop is None:
        raise ValueError(f"{suite_name} 缺少测试类路径")

    # 只接受兄弟模块本次构建的 JAR 或 classes 目录，拒绝本地仓库中的同名 SNAPSHOT。
    plain = local_jar(module, version)
    verify_classes(plain)
    stack = MVC if module.name.startswith(MVC) else FLUX
    test_only = {"testkit"} if stack == MVC else set()
    jars = {name: local_jar(module.parent / (PREFIX + name), version) for name in runtime | test_only}
    sources = {source: jar for jar in jars.values() for source in (jar, jar.parent / "classes")}
    if module.name not in (MVC, FLUX, FLUX + "-cqrs"):
        fixture = local_jar(module.parent / stack, version, tests=True)
        verify_classes(fixture, tests=True)
        jars["tests"] = fixture
        sources[fixture] = sources[fixture.parent / "test-classes"] = fixture
    host = {target / "classes", target / "test-classes"}
    directories = []
    dependencies = []
    for entry in prop.get("value", "").split(os.pathsep):
        path = Path(entry)
        if not (path.name.startswith(CHECKED_PREFIXES) or
                (path.parent.name == "target" and path.parent.parent.name.startswith(CHECKED_PREFIXES))):
            continue
        path = path.resolve()
        if path in host:
            directories.append(path)
            continue
        if path not in sources:
            raise ValueError(f"{suite_name} 使用了不应引入的依赖 {path}")
        jar = sources[path]
        if path != jar and path.name == "classes":
            verify_classes(jar)
        dependencies.append(jar)
    # 根 POM 还在 additionalClasspathElements 中声明了宿主 test-classes，Surefire 可保留两次。
    if directories.count(target / "classes") != 1 or directories.count(target / "test-classes") not in (1, 2):
        raise ValueError(f"{suite_name} 的宿主类路径缺失或重复")
    if Counter(dependencies) != Counter(jars.values()):
        raise ValueError(f"{suite_name} 的本地模块缺失或重复")

    # Boot repackage 按 Maven 坐标命名内嵌库，基础宿主的普通 JAR 在 target 下使用 finalName。
    expected = {f"BOOT-INF/lib/{PREFIX}{name}-{version}.jar": jars[name] for name in runtime}
    executable = target / (module.name + "-exec.jar")
    if not executable.is_file() or executable.resolve() != executable:
        raise ValueError(f"缺少本次构建的可执行 JAR {executable}")
    with ZipFile(executable) as archive:
        verify_launcher(module, archive, plain)
        entries = [n for n in archive.namelist() if n.startswith("BOOT-INF/lib/")
                   and Path(n).name.startswith(CHECKED_PREFIXES)]
        if Counter(entries) != Counter(expected.keys()):
            raise ValueError(f"{module.name} 嵌套依赖清单与测试不一致")
        for entry, path in expected.items():
            if sha256(path.read_bytes()).digest() != sha256(archive.read(entry)).digest():
                raise ValueError(f"{module.name} 打包了与测试不同的 {path.name}")
    return count, len(expected)


def verify_panache(module, version):
    module = module.resolve()
    package = TRADE + ".infrastructure.panache"
    _, count = verify_tests(module / "target", package + ".PanacheInfrastructureTest", {
        "discoversOnlyPanacheTradeSession", "mapsPanacheEntitiesAndRepositories",
    })
    # 本线 Java 测试反射核对四张表、仓储接口并加载 SPI，确保打包内容与测试所读目录完全一致。
    jar = local_jar(module, version)
    verify_classes(jar)
    with ZipFile(jar) as archive:
        spi = "META-INF/services/" + TRADE + ".infrastructure.CatalogDatabase$Adapter"
        required = {spi, package.replace(".", "/") + "/PanacheTradeSession.class"}
        required.update(package.replace(".", "/") + "/entity/" + entity + "Entity.class"
                        for entity in ("GoodsSpu", "GoodsSku", "TradeOrder", "TradeOrderItem"))
        required.update(package.replace(".", "/") + "/repository/" + repo + ".class"
                        for repo in ("GoodsSpuRows", "TradeOrderRows"))
        if not required.issubset(archive.namelist()):
            raise ValueError(f"{jar.name} 缺少实体、行仓储或服务声明")
        if archive.read(spi).decode().strip() != package + ".PanacheTradeSession":
            raise ValueError(f"{jar.name} 的持久化服务声明不正确")
    return count


def build(root, modules, goal, offline):
    command = [str(root / "mvnw"), "-B", "-ntp"]
    if offline:
        command.append("-o")
    command.extend(["-pl", ",".join(":" + name for name in modules), "-am", "clean", goal])
    subprocess.run(command, cwd=root, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--boot-only", action="store_true", help="只构建 Boot 本地示例（默认，兼容已有 CI）")
    mode.add_argument("--upstream", action="store_true", help="先从相邻 ddd4j 目录安装所需框架组件")
    parser.add_argument("--offline", action="store_true", help="所有 Maven 构建使用 -o")
    args = parser.parse_args()
    pom = ET.parse(ROOT / "pom.xml")
    version = pom.findtext("{*}properties/{*}revision")
    if not version:
        raise ValueError("Boot 根 POM 未指定 revision")
    if args.upstream:
        source = ROOT.parent / "ddd4j"
        framework = pom.findtext("{*}properties/{*}ddd4j.version")
        if not framework or ET.parse(source / "pom.xml").findtext("{*}properties/{*}revision") != framework:
            raise ValueError(f"相邻底座的 revision 与 Boot 要求的 {framework} 不一致")
        build(source, ["ddd4j-" + module for module in UPSTREAM], "install", args.offline)
    build(ROOT, [*SUITES, PANACHE], "package", args.offline)
    print(f"本地商品交易已验证 {verify_trade_tests(SAMPLES)} 个应用与持久化测试", flush=True)
    tests = verify_panache(SAMPLES / PANACHE, version)
    print(f"{PANACHE} 已验证 {tests} 个测试和独立 JAR", flush=True)
    for module in SUITES:
        count, libs = verify_module(SAMPLES / module, version)
        print(f"{module} 已验证 {count} 个测试和 {libs} 个本地示例依赖", flush=True)
    subprocess.run([sys.executable, str(SAMPLES / "verify-catalog.py")], check=True)


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
    except (OSError, ET.ParseError, BadZipFile, ValueError) as error:
        sys.exit(f"商品交易基线验收失败，{error}")
