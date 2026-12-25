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
    # https://spring.io/security/cve-2026-59463/ 和 https://spring.io/security/cve-2026-123889/
    "4.0": ("4.0.11", "7.0.12"),
    "4.1": ("4.1.4", "7.0.12"),
    "4.2": ("4.2.1", "7.1.1"),
}


# https://spring.io/security/cve-2026-47864/ 和 https://spring.io/security/cve-2026-59324/
# 7.2 不在上述受影响区间内，仍校验本线正式版本、必需模块和版本一致性。
INTEGRATION_MINIMUM = {
    "2.5": "5.5.22", "2.6": "5.5.22", "2.7": "5.5.22",
    "3.0": "6.5.11", "3.1": "6.5.11", "3.2": "6.5.11",
    "3.3": "6.5.11", "3.4": "6.5.11", "3.5": "6.5.11",
    "4.0": "7.0.6", "4.1": "7.1.1", "4.2": "7.2.0",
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
    integration = INTEGRATION_MINIMUM.get(line)
    if not integration:
        errors.append(f"Boot {line} 缺少 Spring Integration 安全补丁基线")
    # 即使旧 Boot 没有可核实的补丁，也单独报告其实际使用的 Framework 基线。
    framework = minimum[1] if minimum else {"2": "5.3.51", "3": "6.2.21"}.get(line.partition(".")[0])
    for group, required, floor in (
            ("org.springframework.boot", {"spring-boot"}, minimum[0] if minimum else None),
            ("org.springframework", {"spring-core", "spring-beans"}, framework),
            ("org.springframework.integration", {"spring-integration-core", "spring-integration-stream",
                                                 "spring-integration-mqtt"}, integration)):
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
        if group == "org.springframework.boot" and versions != [boot]:
            errors.append(f"Boot 根版本 {boot} 与实际清单 {versions} 不一致")
        if floor and any(not supported(v, floor) for v in versions):
            errors.append(f"{group} 解析版本 {versions} 未满足同线正式版下限 {floor}")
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
    print(f"[PASS] Boot {boot}、Framework 和 Integration 满足已核实的安全补丁下限")
    return 0


if __name__ == "__main__":
    sys.exit(main())
