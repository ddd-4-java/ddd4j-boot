#!/usr/bin/env python3
"""Check component licenses against the resolved, nonempty release SBOM."""

import argparse
import hashlib
import json
import io
import zipfile
import re
import xml.etree.ElementTree as ET
from pathlib import Path


COMPONENT = re.compile(r"^\s*\* .*\(([A-Za-z0-9_.-]+:[A-Za-z0-9_.-]+:[^\s()]+) - ")
HEADING = re.compile(r"^    (\S.*):\s*$")
FORBIDDEN = re.compile(
    r"Apache-1\.1\b|AFFERO|AGPL|GENERAL PUBLIC LICENSE|\bGPL(?=\b|v?\d)|LGPL|LESSER GENERAL|CDDL|Commercial License|Unknown [Ll]icense",
    re.IGNORECASE,
)
ALLOWED = re.compile(
    r"(?:The )?Apache(?:[- ]2\.0| (?:Software )?License,? Version 2\.0)|"
    r"\bApache License v?2\.0\b|\bAL 2\.0\b|"
    r"Eclipse Public License(?: v\.?| - Version)? ?2\.0|"
    r"\bMIT\b|\bBSD\b|\bEPL[- ]2\.0\b|\bISC\b",
    re.IGNORECASE,
)


def read_table(path):
    if not path.is_file():
        return {}
    result = {}
    for number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.lstrip().startswith("#"):
            continue
        fields = line.split("\t", 1)
        if len(fields) != 2 or fields[0] in result:
            raise ValueError(f"Invalid or duplicate policy row {path}:{number}")
        result[fields[0]] = fields[1].strip()
    return result


def report_licenses(path):
    current = None
    result = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        heading = HEADING.match(line)
        if heading:
            current = heading.group(1)
            continue
        component = COMPONENT.match(line)
        if component:
            if current is None:
                raise ValueError(f"License report component lacks heading: {line}")
            result.setdefault(component.group(1), set()).add(current)
    if not result:
        raise ValueError("License report has no components")
    return result


def sbom_graph(path):
    bom = json.loads(path.read_text(encoding="utf-8"))
    components = bom.get("components") or []
    graph = bom.get("dependencies") or []
    if bom.get("bomFormat") != "CycloneDX" or not components or not graph:
        raise ValueError("Release SBOM is empty or lacks a dependency graph")
    root = (bom.get("metadata") or {}).get("component") or {}
    if root.get("bom-ref"):
        components = [root] + components
    result = set()
    refs = {}
    for component in components:
        fields = [component.get(key) for key in ("group", "name", "version")]
        ref = component.get("bom-ref")
        if not all(fields) or not ref or ref in refs:
            raise ValueError("Release SBOM component is incomplete or duplicated")
        refs[ref] = ":".join(fields)
        result.add(refs[ref])
    if any(item.get("ref") not in refs or
           any(child not in refs for child in item.get("dependsOn", []))
           for item in graph):
        raise ValueError("Release SBOM has disconnected dependency references")
    edges = {(refs[item["ref"]], refs[child]) for item in graph
             for child in item.get("dependsOn", [])}
    return result, edges


def sbom_components(path):
    return sbom_graph(path)[0]


# These are runtime dependencies, never build-tool exclusions. The evidence
# table records observed declarations and cannot approve a forbidden license.
RUNTIME_OWNERS = {
    "com.alibaba.cola:cola-component-catchlog-starter": "ddd4j-boot-extension-cola",
    "com.alibaba.cola:cola-component-dto": "ddd4j-boot-extension-cola",
    "com.alibaba.cola:cola-component-exception": "ddd4j-boot-extension-cola",
    "com.mysql:mysql-connector-j": "ddd4j-boot-sample-infrastructure-common",
}


COLA_API = {
    "cola-component-catchlog-starter": "com/alibaba/cola/catchlog/ResponseHandlerI.class",
    "cola-component-dto": "com/alibaba/cola/dto/Response.class",
    "cola-component-exception": "com/alibaba/cola/exception/BaseException.class",
}


def runtime_artifact(repository, coordinate):
    """Verify the four pinned releases against their own published POMs."""
    group, artifact, version = coordinate.split(":")
    directory = repository.joinpath(*group.split("."), artifact, version)
    if repository.resolve() not in directory.resolve().parents:
        raise ValueError("Runtime dependency is outside the Maven repository")
    for suffix in ("pom", "jar"):
        path = directory / f"{artifact}-{version}.{suffix}"
        if repository.resolve() not in path.resolve().parents:
            raise ValueError("Published file is outside the Maven repository")
    pom = (directory / f"{artifact}-{version}.pom").read_bytes()
    project = ET.fromstring(pom)
    actual = (project.findtext("{*}groupId") or project.findtext("{*}parent/{*}groupId"),
              project.findtext("{*}artifactId"),
              project.findtext("{*}version") or project.findtext("{*}parent/{*}version"))
    if actual != (group, artifact, version):
        raise ValueError("Resolved POM has different coordinates")
    jar = (directory / f"{artifact}-{version}.jar").read_bytes()
    proof = {}
    if group == "com.alibaba.cola" and artifact in COLA_API:
        entry = f"META-INF/maven/{group}/{artifact}/pom.xml"
        api = COLA_API[artifact]
        with zipfile.ZipFile(io.BytesIO(jar)) as archive:
            names = archive.namelist()
            if names.count(entry) != 1 or names.count(api) != 1:
                raise ValueError("Missing or ambiguous COLA POM or API")
            if archive.getinfo(entry).file_size != len(pom) or archive.read(entry) != pom:
                raise ValueError("COLA embedded POM differs from its published declaration")
            proof = {"embedded_pom_sha256": hashlib.sha256(pom).hexdigest(), "api": api}
    return {**proof, "pom_sha256": hashlib.sha256(pom).hexdigest(),
            "jar_sha256": hashlib.sha256(jar).hexdigest(),
            "licenses": [(node.text or "").strip() for node in
                         project.findall("{*}licenses/{*}license/{*}name")]}


def runtime_errors(licenses, included, edges, build_only, baseline):
    expected = read_table(baseline)
    if (len(expected) != len(RUNTIME_OWNERS) or
            {key.rsplit(":", 1)[0] for key in expected} != set(RUNTIME_OWNERS)):
        raise ValueError(f"Missing or invalid runtime license evidence: {baseline}")
    for coordinate, declaration in sorted(expected.items()):
        ga, version = coordinate.rsplit(":", 1)
        if not version or not declaration:
            raise ValueError(f"Incomplete runtime license evidence: {coordinate}")
        owner = RUNTIME_OWNERS[ga]
        if any(key.startswith(ga + ":") for key in build_only):
            yield f"{coordinate}: runtime dependency in build-tool exclusions"
        for source, entries in (("SBOM", included), ("license inventory", licenses)):
            if {key for key in entries if key.startswith(ga + ":")} != {coordinate}:
                yield f"{coordinate}: {source} version mismatch"
        if coordinate in licenses and licenses[coordinate] != {declaration}:
            yield f"{coordinate}: unexpected runtime license declaration"
        if not any(parent.startswith(f"io.ddd4j.boot:{owner}:") and child == coordinate
                   for parent, child in edges):
            yield f"{coordinate}: missing direct dependency from {owner}"


def check(report, sbom, selections, exclusions, *, runtime_baseline=None):
    licenses = report_licenses(report)
    included, edges = sbom_graph(sbom)
    chosen = read_table(selections)
    build_only = read_table(exclusions)
    errors = []
    if runtime_baseline is not None:
        errors.extend(runtime_errors(licenses, included, edges, build_only, runtime_baseline))
    passes = []
    for coordinate, names in sorted(licenses.items()):
        blocked = sorted(name for name in names if FORBIDDEN.search(name))
        if not blocked:
            continue
        selection = chosen.get(coordinate)
        if selection is not None:
            if selection in names and ALLOWED.fullmatch(selection) and not FORBIDDEN.search(selection):
                passes.append(f"Selected {selection} for {coordinate}")
                continue
            errors.append(f"{coordinate}: selected license is absent or not allowed: {selection}")
            continue
        if coordinate in build_only and coordinate not in included:
            passes.append(f"Excluded build-tool component absent from SBOM: {coordinate}")
            continue
        errors.append(f"{coordinate}: {', '.join(blocked)}")
    return passes, errors


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", required=True, type=Path)
    parser.add_argument("--sbom", required=True, type=Path)
    parser.add_argument("--selections", required=True, type=Path)
    parser.add_argument("--build-tool-exclusions", required=True, type=Path)
    parser.add_argument("--violations", required=True, type=Path)
    parser.add_argument("--runtime-repository", type=Path)
    args = parser.parse_args()
    baseline = Path(__file__).resolve().parents[1] / "config/license-runtime-evidence.tsv"
    passes, errors = check(args.report, args.sbom, args.selections, args.build_tool_exclusions,
                           runtime_baseline=baseline)
    if args.runtime_repository:
        evidence = {}
        declarations = read_table(baseline)
        pins = read_table(baseline.with_name("license-runtime-sha256.tsv"))
        if pins.keys() != declarations.keys():
            errors.append("Runtime digest coordinates do not match license baseline")
        for coordinate, expected in declarations.items():
            try:
                record = runtime_artifact(args.runtime_repository, coordinate)
            except (OSError, ValueError, ET.ParseError, zipfile.BadZipFile) as exc:
                errors.append(f"{coordinate}: cannot verify runtime artifact ({type(exc).__name__})")
                continue
            evidence[coordinate] = record
            hashes = pins.get(coordinate, "").split("\t")
            if len(hashes) != 2:
                errors.append(f"{coordinate}: missing or invalid runtime digests")
            else:
                for kind, pinned in zip(("pom", "jar"), hashes):
                    if record[kind + "_sha256"] != pinned:
                        errors.append(f"{coordinate}: published {kind} digest mismatch")
            if record["licenses"] != [expected]:
                errors.append(f"{coordinate}: published POM license mismatch")
        args.violations.with_name("runtime-artifacts.json").write_text(
            json.dumps(evidence, indent=2) + "\n", encoding="utf-8")
    for line in passes:
        print("[PASS] " + line)
    args.violations.write_text("\n".join(errors) + ("\n" if errors else ""), encoding="utf-8")
    if errors:
        for line in errors:
            print("[FAIL] " + line)
        raise SystemExit(1)
    print("[PASS] No blocked component license is present in the release SBOM")


if __name__ == "__main__":
    main()
