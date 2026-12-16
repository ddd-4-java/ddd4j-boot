#!/usr/bin/env python3
"""构建 Spring Boot 3.x 商品交易示例，核查实际执行的测试、共享依赖和 JAR 行为。"""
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
MVC = "ddd4j-boot-sample-catalog"
FLUX = MVC + "-webflux"
UPSTREAM = (
    "sample-bootstrap", "sample-testkit", "sample-infrastructure-jpa",
    "sample-infrastructure-mybatis", "sample-infrastructure-mybatisplus",
    "sample-infrastructure-r2dbc", "web-webmvc", "web-webflux", "runtime-spring",
    "auth-spring", "auth-shiro", "auth-satoken", "data-event-store-jpa", "bom",
)
COMMON = {"bootstrap", "adapter-http", "app", "client", "domain", "infrastructure-common"}
SUITES = {
    MVC: ("io.ddd4j.boot.sample.catalog.CatalogApplicationTest", {
        "sharesStorageAndHttpContracts(String)[1]", "sharesStorageAndHttpContracts(String)[2]",
        "sharesStorageAndHttpContracts(String)[3]", "enforcesMembershipAndRevocation(String)[1]",
        "enforcesMembershipAndRevocation(String)[2]",
    }, COMMON | {"infrastructure-jpa", "infrastructure-mybatis", "infrastructure-mybatisplus"}),
    FLUX: ("io.ddd4j.boot.sample.reactive.ReactiveCatalogTest", {
        "servesOrdersOnReactiveThreadsAndPublishesOnlyOnce",
        "cancellationRollsBackBothRowsAndReleasesConnection",
    }, COMMON | {"infrastructure-r2dbc"}),
}


def verify_module(module, version):
    suite_name, required, runtime = SUITES[module.name]
    target = module / "target"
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

    # 同一 SNAPSHOT 坐标可能对应不同字节，必须与 Surefire 实际解析的文件逐个比较。
    prop = suite.find("./properties/property[@name='surefire.test.class.path']")
    if prop is None:
        raise ValueError(f"{suite_name} 缺少测试类路径")
    dependencies = [Path(p) for p in prop.get("value", "").split(os.pathsep)
                    if Path(p).name.startswith("ddd4j-sample-") and p.endswith(".jar")]
    expected = {f"ddd4j-sample-{name}-{version}.jar" for name in runtime}
    test_only = {f"ddd4j-sample-testkit-{version}.jar"} if module.name == MVC else set()
    if Counter(p.name for p in dependencies) != Counter(expected | test_only):
        raise ValueError(f"{suite_name} 共享模块缺失、重复或与底座版本不一致")
    with ZipFile(target / (module.name + ".jar")) as archive:
        entries = [name for name in archive.namelist() if name.startswith("BOOT-INF/lib/ddd4j-sample-")]
        if Counter(Path(name).name for name in entries) != Counter(expected):
            raise ValueError(f"{module.name} 嵌套共享依赖清单与测试不一致")
        for path in dependencies:
            if path.name in expected and sha256(path.read_bytes()).digest() != sha256(
                    archive.read("BOOT-INF/lib/" + path.name)).digest():
                raise ValueError(f"{module.name} 打包了与测试不同的 {path.name}")
    return len(cases), len(expected)


def build(root, modules, goal, offline):
    command = [str(root / "mvnw"), "-B", "-ntp"]
    if offline:
        command.append("-o")
    command.extend(["-pl", ",".join(":" + name for name in modules), "-am", "clean", goal])
    subprocess.run(command, cwd=root, check=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--boot-only", action="store_true", help="从 Maven 解析已准备好的共享构件，不构建相邻底座")
    parser.add_argument("--offline", action="store_true", help="两个 Maven 构建都使用 -o")
    args = parser.parse_args()
    version = ET.parse(ROOT / "pom.xml").findtext("{*}properties/{*}ddd4j.version")
    if not args.boot_only:
        source = ROOT.parent / "ddd4j"
        if not (source / "ddd4j-samples/ddd4j-sample-bootstrap/pom.xml").is_file():
            raise ValueError("需要相邻的 ddd4j 商品示例源码，已准备共享构件时可使用 --boot-only")
        if ET.parse(source / "pom.xml").findtext("{*}properties/{*}revision") != version:
            raise ValueError(f"相邻底座的 revision 与 Boot 要求的 {version} 不一致")
        build(source, ["ddd4j-" + module for module in UPSTREAM], "install", args.offline)
    build(ROOT, [MVC, FLUX], "package", args.offline)
    for module in SUITES:
        count, libs = verify_module(SAMPLES / module, version)
        print(f"{module} 已验证 {count} 个测试和 {libs} 个共享依赖", flush=True)
    subprocess.run([sys.executable, str(SAMPLES / "verify-catalog.py")], check=True)


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.returncode)
    except (OSError, ET.ParseError, BadZipFile, ValueError) as error:
        sys.exit(f"商品交易基线验收失败，{error}")
