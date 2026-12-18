#!/usr/bin/env python3
"""核对当前宿主的项目指南和实际执行的契约，独立检出即可运行。"""
import argparse
from pathlib import Path
import re
from consistency import contract_evidence
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SUITES = (
    ("ddd4j-boot-core",
     "io.ddd4j.boot.core.Ddd4jRepositoryAutoConfigurationTest",
     ("repositoryBeanShouldBeRegisteredIntoRegistry",
      "closedContextShouldUnregisterRepositories")),
)


def verify(reports):
    guide = (ROOT / "AGENTS.md").read_text(encoding="utf-8")
    properties = ET.parse(ROOT / "pom.xml").find("{*}properties")
    version = properties.findtext("{*}ddd4j.version", "")
    jdk = properties.findtext("{*}java.version")
    if not version.startswith("1.0.") or jdk != "1.8" or f"JDK {jdk.removeprefix('1.')}、DDD4J {version}" not in guide:
        raise SystemExit("请对照实际 POM 更新宿主与 DDD4J 维护线说明")
    for prefix, count in (("DDD4J-", 8), ("R", 10)):
        for index in range(1, count + 1):
            key = f"{prefix}{index:02d}"
            rows = [row for row in guide.splitlines() if row.startswith(f"| {key} |")]
            if len(rows) != 1 or not rows[0].split("|")[2].strip():
                raise SystemExit(f"AGENTS.md 缺少或重复标准 {key}")
    for link in re.findall(r"\]\(([^)]+\.java)\)", guide):
        if not (ROOT / link).is_file():
            raise SystemExit(f"样例源码已迁移，请更新指南 {link}")
    for module, name, methods in SUITES:
        source = ROOT / module / "src/test/java" / (name.replace(".", "/") + ".java")
        body = source.read_text(encoding="utf-8")
        for method in methods:
            if method not in guide or not re.search(rf"\bvoid\s+{method}\s*\(", body):
                raise SystemExit(f"缺少宿主契约或指南引用 {name}#{method}")
        if reports:
            report = ROOT / module / "target/surefire-reports" / f"TEST-{name}.xml"
            suite = ET.parse(report).getroot()
            if suite.get("name") != name or any(suite.get(key) != "0" for key in ("failures", "errors", "skipped")):
                raise SystemExit(f"宿主用例必须完整执行 {report}")
            for method in methods:
                cases = suite.findall(f"testcase[@classname='{name}'][@name='{method}']")
                if len(cases) != 1 or any(cases[0].find(tag) is not None for tag in ("skipped", "failure", "error")):
                    raise SystemExit(f"缺少成功执行的契约 {name}#{method}")
    print("已核对宿主指南、维护线和具名用例" + ("及其报告" if reports else "，未核验报告"))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--reports", action="store_true", help="额外检查本次构建的测试报告")
    parser.add_argument("--since-ns", type=int, help="核验给定构建起点之后的全部契约测试报告")
    args = parser.parse_args()
    if args.since_ns is not None and (args.since_ns <= 0 or not args.reports):
        parser.error("--since-ns 需要正时间戳和 --reports")
    verify(args.reports)
    if args.since_ns is not None:
        contracts = contract_evidence.mapping()
        cases = contract_evidence.selected_cases(contracts)
        directories = dict(contract_evidence.modules(ROOT.resolve()))
        java = ET.parse(ROOT / "pom.xml").findtext("{*}properties/{*}java.version")
        for key, names in cases.items():
            module, suite = key.split("/")
            xml = directories[module] / "target/surefire-reports" / f"TEST-{suite}.xml"
            proof = contract_evidence.read_suite(xml, suite, names, java, args.since_ns)
            print(f"{key} {proof['sha256']} {' '.join(names)}")
        print(f"Verified {len(contracts)} contracts, {len(cases)} suites, "
              f"{sum(map(len, cases.values()))} methods on Java {java}")
