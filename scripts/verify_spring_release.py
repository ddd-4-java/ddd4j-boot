#!/usr/bin/env python3
"""按实际 SBOM 拦截 Spring 组件混用、旧补丁和缺失的安全基线。"""

import argparse
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

# https://spring.io/security/cve-2026-59374/ 和 https://spring.io/security/cve-2026-59414/
# 仅列已核实的同线修复下限。没有确认修复版本的维护线需单独复核。
MINIMUM = {
    "2.7": ("2.7.36", "5.3.51"),
    "3.4": ("3.4.19", "6.2.21"),
    "3.5": ("3.5.18", "6.2.21"),
    "4.0": ("4.0.10", "7.0.11"),
    "4.1": ("4.1.3", "7.0.11"),
    # 两份公告的受影响范围止于 4.1.x / 7.0.x。4.2 正式版的配套下限见
    # https://docs.spring.io/spring-boot/4.2/system-requirements.html
    "4.2": ("4.2.0", "7.1.0"),
}


def supported(version, minimum):
    if not isinstance(version, str) or not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+", version):
        return False
    return (version.rsplit(".", 1)[0] == minimum.rsplit(".", 1)[0]
            and int(version.split(".")[-1]) >= int(minimum.split(".")[-1]))


def check(bom, boot):
    if (not isinstance(bom, dict) or bom.get("bomFormat") != "CycloneDX"
            or not isinstance(bom.get("components"), list) or not bom["components"]):
        return ["缺少有效的 CycloneDX 组件清单"]
    line = ".".join(boot.split(".")[:2])
    minimum = MINIMUM.get(line)
    errors = []
    if not minimum:
        errors.append(f"Boot {line} 尚无已核实的同线安全补丁基线")
    for index, (group, required) in enumerate((
            ("org.springframework.boot", {"spring-boot"}),
            ("org.springframework", {"spring-core", "spring-beans"}))):
        components = [item for item in bom["components"]
                      if isinstance(item, dict) and item.get("group") == group]
        included = {item.get("name") for item in components
                    if item.get("scope", "required") in ("required", "optional")}
        if (group == "org.springframework.boot" and line.startswith("4.")
                and any(item.get("name") == "spring-boot-starter-aop" for item in components)):
            errors.append("Boot 4 不允许引入旧版 spring-boot-starter-aop")
        missing = required.difference(included)
        if missing:
            errors.append(f"{group} 缺少必需组件 {sorted(missing)}")
        versions = sorted({str(item.get("version")) for item in components})
        if len(versions) > 1:
            errors.append(f"{group} 存在混用版本 {versions}")
        if index == 0 and versions != [boot]:
            errors.append(f"Boot 根版本 {boot} 与实际清单 {versions} 不一致")
        if minimum and any(not supported(v, minimum[index]) for v in versions):
            errors.append(f"{group} 解析版本 {versions} 未满足同线正式版下限 {minimum[index]}")
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--sbom", required=True, type=Path)
    parser.add_argument("--pom", type=Path, default=Path("pom.xml"))
    args = parser.parse_args()
    try:
        boot = ET.parse(args.pom).findtext("{*}properties/{*}spring-boot.version", "").strip()
        errors = check(json.loads(args.sbom.read_text(encoding="utf-8")), boot)
    except (OSError, ValueError, ET.ParseError) as exc:
        errors = [str(exc)]
    for error in errors:
        print(f"[FAIL] {error}", file=sys.stderr)
    if errors:
        return 1
    print(f"[PASS] Boot {boot} 及 Framework 满足已核实的安全补丁下限")
    return 0


if __name__ == "__main__":
    sys.exit(main())
