"""检查本次 clean 构建的覆盖率及 Redis 容器测试报告。"""
import argparse
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
SUITE = "io.ddd4j.boot.data.external.adapter.RedisTemplateRegionCacheIntegrationTest"
METHOD = "shouldRoundTripAndExpireStringValue"


def coverage(target, module):
    if (target / "jacoco.exec").stat().st_size == 0:
        raise ValueError(f"{module} 缺少 JaCoCo 执行数据")
    report = ET.parse(target / "site/jacoco/jacoco.xml").getroot()
    lines = report.findall("./counter[@type='LINE']")
    if report.tag != "report" or report.get("name") != module or len(lines) != 1:
        raise ValueError(f"{module} 缺少模块级行覆盖率")
    covered, missed = int(lines[0].get("covered", "-1")), int(lines[0].get("missed", "-1"))
    total = covered + missed
    if min(covered, missed) < 0 or total == 0 or covered * 10 < total * 9:
        raise ValueError(f"{module} 行覆盖率不满足 90% 要求，覆盖 {covered}/{total}")
    return covered, total


def redis(path):
    suite = ET.parse(path).getroot()
    cases = suite.findall(f"./testcase[@classname='{SUITE}'][@name='{METHOD}']")
    if (suite.tag != "testsuite" or suite.get("name") != SUITE or len(cases) != 1
            or any(cases[0].find(tag) is not None for tag in ("skipped", "failure", "error"))
            or any(int(suite.get(key, "0")) for key in ("failures", "errors", "skipped"))):
        raise ValueError(f"必须成功执行 {SUITE}#{METHOD}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("gate", choices=["coverage", "redis"])
    args = parser.parse_args()
    try:
        if args.gate == "coverage":
            # BOM 是纯 POM，仍执行 Maven verify，只有两个 Java 模块生成 JaCoCo 数据。
            for name in ("ddd4j-boot-core", "ddd4j-boot-cache"):
                covered, total = coverage(ROOT / name / "target", name)
                print(f"coverage verified {name} {covered}/{total} ({covered / total:.2%})")
        else:
            external = ROOT / "ddd4j-boot-data/ddd4j-boot-data-external"
            redis(external / "target/surefire-reports" / f"TEST-{SUITE}.xml")
            print(f"Redis container verified {SUITE}#{METHOD}")
    except (OSError, ET.ParseError, ValueError) as error:
        raise SystemExit(str(error))
