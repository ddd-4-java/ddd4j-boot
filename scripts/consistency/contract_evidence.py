#!/usr/bin/env python3
"""执行原发布门禁并从本次 Maven 报告采集契约。不改变发布失败的退出码。"""
import csv
import hashlib
import json
import os
import re
import subprocess
import sys
import time
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
CONFIG = ROOT / "config/consistency"
COMMAND = "bash scripts/verify-production.sh"
IDENTITY = ("branch", "commit", "java_version", "revision", "spring_boot_version", "ddd4j_version")
GATES = ("reactor", "records", "regression", "build", "release-model", "convergence", "worktree")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def mapping():
    result = {}
    path = CONFIG / "ddd4j-boot-contract-tests.tsv"
    with path.open(encoding="utf-8") as stream:
        for row in csv.DictReader(stream, delimiter="\t"):
            cases = row["tests"].split()
            key = row["module"] + "/" + row["suite"]
            group = result.setdefault(row["contract_id"], {})
            require(cases and len(set(cases)) == len(cases) and key not in group, key)
            group[key] = cases
    with (CONFIG / "ddd4j-boot-logical-contracts.tsv").open(encoding="utf-8") as stream:
        require(set(result) == {r["contract_id"] for r in csv.DictReader(stream, delimiter="\t")},
                "契约测试映射不完整")
    return result


def selected_cases(groups):
    result = {}
    for group in groups.values():
        for key, names in group.items():
            require(result.setdefault(key, names) == names, key)
    return result


def fresh(path, start):
    require(path.resolve() == path and path.is_file() and path.stat().st_mtime_ns >= start,
            f"缺失、链接或过期报告 {path.name}")
    return path.read_bytes()


def read_suite(path, suite, names, java, start):
    raw = fresh(path, start)
    root = ET.fromstring(raw)
    cases = root.findall("testcase")
    require(root.tag == "testsuite" and root.get("name") == suite and
            len(cases) == int(root.get("tests")) and
            all(root.get(k, "0") == "0" for k in ("errors", "failures", "skipped")), suite)
    versions = root.findall("./properties/property[@name='java.specification.version']")
    require([v.get("value") for v in versions] == [java], f"{suite} JDK 不符合基线")
    executed = set()
    for case in cases:
        name = case.get("name")
        require(name and name not in executed and case.get("classname") == suite and
                all(child.tag in ("system-out", "system-err", "properties") for child in case),
                f"未成功执行或重复用例 {suite}.{name}")
        executed.add(name)
    require(set(names) <= executed, f"{suite} 缺少 {sorted(set(names) - executed)}")
    return {"tests": names, "sha256": digest(raw)}


def validate(proof, baseline, expected):
    """渲染时再检验版本、命令、门禁与预定用例，拒绝单独声明的 PASS。"""
    require(all(baseline[k] and proof[k] == baseline[k] for k in IDENTITY) and
            re.fullmatch("[0-9a-f]{40}", proof["commit"]), "候选版本不一致")
    require(proof["command"] == COMMAND and proof["gates"] == list(GATES)
            and 0 < proof["started_ns"] < proof["finished_ns"], "执行信息不完整")
    require(proof["contracts"] == expected, "契约与用例映射不一致")
    selected = selected_cases(expected)
    require(proof["trees"] and set(proof["suites"]) == set(selected), "模块或测试缺失")
    for key, names in selected.items():
        require(key.split("/")[0] in proof["trees"] and proof["suites"][key]["tests"] == names, key)
    hashes = [proof["sbom_sha256"], *proof["trees"].values(),
              *(r["sha256"] for r in proof["suites"].values())]
    require(all(re.fullmatch("[0-9a-f]{64}", item) for item in hashes), "报告摘要无效")


def modules(directory):
    pom = ET.parse(directory / "pom.xml")
    yield pom.findtext("{*}artifactId"), directory
    for entry in pom.findall("{*}modules/{*}module") + pom.findall("{*}subprojects/{*}subproject"):
        yield from modules((directory / entry.text).resolve())


def candidate():
    def git(*args):
        return subprocess.check_output(["git", *args], cwd=ROOT, text=True).strip()
    require(not git("status", "--porcelain"), "工作区不干净")
    props = ET.parse(ROOT / "pom.xml").find("{*}properties")
    return dict(branch=git("branch", "--show-current"), commit=git("rev-parse", "HEAD"),
                java_version=props.findtext("{*}java.version"), revision=props.findtext("{*}revision"),
                spring_boot_version=props.findtext("{*}spring-boot.version"),
                ddd4j_version=props.findtext("{*}ddd4j.version"))


def collect(report, baseline, start, results):
    require(candidate() == baseline, "验收期间候选发生变化")
    for gate in GATES:
        require(results.get(gate) == ["PASS"], f"门禁未通过或重复 {gate}")
    trees, directories, suites = {}, {}, {}
    for name, directory in modules(ROOT):
        data = fresh(directory / "target/ddd4j-dependency-tree.json", start)
        tree = json.loads(data)
        require(name not in trees and tree["artifactId"] == name and
                tree["version"] == baseline["revision"], f"依赖树不一致 {name}")
        directories[name], trees[name] = directory, digest(data)
    require("ddd4j-boot-bom" in trees, "缺少 BOM")
    sbom = fresh(report / "sbom/ddd4j-sbom.json", start)
    require(json.loads(sbom)["components"], "缺少 SBOM 组件")
    expected = mapping()
    for key, names in selected_cases(expected).items():
        module, suite = key.split("/")
        xml = directories[module] / "target/surefire-reports" / f"TEST-{suite}.xml"
        suites[key] = read_suite(xml, suite, names, baseline["java_version"], start)
    proof = dict(baseline, started_ns=start, finished_ns=time.time_ns(), command=COMMAND,
                 gates=list(GATES), suites=suites, trees=trees, sbom_sha256=digest(sbom), contracts=expected)
    validate(proof, baseline, expected)
    return proof


def main():
    report = Path(os.environ.get("DDD4J_REPORT_DIR", ROOT / "target/release-quality")).resolve()
    output = report / "contracts.json"
    require(not output.exists(), "请使用新的 DDD4J_REPORT_DIR，避免沿用旧证据")
    baseline, start, results = candidate(), time.time_ns(), {}
    with subprocess.Popen(COMMAND.split(), cwd=ROOT, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                          env=dict(os.environ, DDD4J_REPORT_DIR=str(report))) as proc:
        for line in proc.stdout:
            sys.stdout.buffer.write(line)
            sys.stdout.buffer.flush()
            marker = re.fullmatch(rb"\[(PASS|FAIL)\] ([a-z-]+)", line.rstrip())
            if marker:
                results.setdefault(marker[2].decode(), []).append(marker[1].decode())
        status = proc.wait()
    try:
        proof = collect(report, baseline, start, results)
        output.write_text(json.dumps(proof, indent=2, sort_keys=True) + "\n", encoding="utf-8")
    except (ValueError, TypeError, KeyError, OSError, ET.ParseError) as error:
        print(f"[FAIL] contract evidence {error}", file=sys.stderr)
        return status or 1
    print("Contract evidence collected. Release checks retain their own status.")
    return status


if __name__ == "__main__":
    raise SystemExit(main())
