#!/usr/bin/env python3
"""按 Maven 实际聚合关系校验公开构件和各维护线可加载的自动配置。"""
from collections import Counter
from pathlib import Path
import sys
from xml.etree import ElementTree as ET

from audit_auto_configuration_contracts import registration_entries

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = Path("config/consistency/boot-registrations.tsv")
IMPORTS = "spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"


def modules(directory):
    pom = ET.parse(directory / "pom.xml")
    yield directory, pom
    for node in pom.findall("{*}modules/{*}module") + pom.findall("{*}subprojects/{*}subproject"):
        if node.text != "ddd4j-boot-samples":
            yield from modules(directory / node.text)


def check_unaggregated_registrations(root, aggregated):
    """独立扫描生产源码，避免从 POM 移除模块后遗留可被误用的装配入口。"""
    for main in root.glob("ddd4j-boot-*/**/src/main"):
        relative = main.relative_to(root)
        if relative.parts[0] == "ddd4j-boot-samples" or "target" in relative.parts:
            continue
        if main.parent.parent in aggregated:
            continue
        for resource in ("spring.factories", IMPORTS):
            path = main / "resources/META-INF" / resource
            if path.is_file():
                entries = registration_entries(str(path), path.read_text(encoding="utf-8"))
                if entries:
                    raise ValueError(f"未聚合的自动配置 {path.relative_to(root)} {entries}")


def inventory(root):
    boot = ET.parse(root / "pom.xml").findtext("{*}properties/{*}spring-boot.version")
    version = tuple(map(int, boot.split(".")[:2]))
    resource = "spring.factories" if version < (2, 7) else IMPORTS
    public, managed, entries, names = set(), set(), [], set()
    aggregated = set()
    for directory, pom in modules(root):
        aggregated.add(directory)
        artifact = pom.findtext("{*}artifactId")
        if artifact in names:
            raise ValueError(f"重复模块 {artifact}")
        names.add(artifact)
        if artifact == "ddd4j-boot-bom":
            for dep in pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency"):
                if dep.findtext("{*}groupId") != "io.ddd4j.boot":
                    continue
                name = dep.findtext("{*}artifactId")
                if name in managed or dep.findtext("{*}version") != "${revision}":
                    raise ValueError(f"BOM 重复声明或版本漂移 {name}")
                managed.add(name)
        if pom.findtext("{*}packaging", "jar") != "pom":
            public.add(artifact)
        main = directory / "src/main"
        path = main / "resources/META-INF" / resource
        if path.is_file():
            for entry in registration_entries(str(path), path.read_text(encoding="utf-8")):
                source = main / "java" / (entry.replace(".", "/") + ".java")
                if not source.is_file():
                    raise ValueError(f"装配入口缺少实现 {source}")
                entries.append((artifact, entry))
    check_unaggregated_registrations(root, aggregated)
    if managed - names:
        raise ValueError(f"BOM 包含不在构建中的模块 {sorted(managed - names)}")
    return public, managed, entries


def expected(root):
    rows = (root / CONTRACT).read_text(encoding="utf-8").splitlines()
    if rows[0] != "artifactId\tconfiguration" or len(rows) != len(set(rows)):
        raise ValueError("注册清单格式不正确或存在重复项")
    return {tuple(row.split("\t")) for row in rows[1:]}


def compare(public, managed, entries, contract):
    errors = []
    if public - managed:
        errors.append(f"BOM 缺少 {sorted(public - managed)}")
    counts = Counter(name for _, name in entries)
    errors.extend(f"重复注册 {name}" for name, count in counts.items() if count > 1)
    errors.extend(f"缺少装配 {entry}" for entry in sorted(contract - set(entries)))
    errors.extend(f"未登记装配 {entry}" for entry in sorted(set(entries) - contract))
    return errors


def main():
    root = Path(sys.argv[1]).resolve() if len(sys.argv) == 2 else ROOT
    public, managed, entries = inventory(root)
    errors = compare(public, managed, entries, expected(root))
    if errors:
        raise SystemExit("\n".join(errors))
    print(f"{root.name} 已核对 {len(public)} 个公开 JAR、{len(entries)} 个自动配置入口")


if __name__ == "__main__":
    main()
