#!/usr/bin/env python3
"""Check component licenses against the resolved, nonempty release SBOM."""

from collections import deque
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
    "com.mysql:mysql-connector-j": "ddd4j-boot-sample-webmvc",
}


COLA_API = {
    "cola-component-catchlog-starter": "com/alibaba/cola/catchlog/ResponseHandlerI.class",
    "cola-component-dto": "com/alibaba/cola/dto/Response.class",
    "cola-component-exception": "com/alibaba/cola/exception/BaseException.class",
}


def coordinate_path(repository, coordinate, suffix):
    parts = coordinate.split(":")
    if len(parts) != 3 or not all(re.fullmatch(r"[a-zA-Z0-9_][a-zA-Z0-9_.+-]*", part) for part in parts):
        raise ValueError("Invalid Maven coordinate")
    group, artifact, version = parts
    path = repository.joinpath(*group.split("."), artifact, version, f"{artifact}-{version}.{suffix}")
    if repository.resolve() not in path.resolve().parents:
        raise ValueError("Published file is outside the Maven repository")
    return path


def project_pom(repository, coordinate):
    pom = coordinate_path(repository, coordinate, "pom").read_bytes()
    project = ET.fromstring(pom)
    actual = (project.findtext("{*}groupId") or project.findtext("{*}parent/{*}groupId"),
              project.findtext("{*}artifactId"),
              project.findtext("{*}version") or project.findtext("{*}parent/{*}version"))
    if actual != tuple(coordinate.split(":")):
        raise ValueError("Resolved POM has different coordinates")
    names = [(node.text or "").strip() for node in project.findall("{*}licenses/{*}license/{*}name")]
    return pom, project, names


def declared_license(repository, coordinate):
    """Follow only explicit Maven parent coordinates. Never infer approval from a parent."""
    visited = set()
    while coordinate not in visited:
        visited.add(coordinate)
        pom, project, names = project_pom(repository, coordinate)
        if names and all(names):
            return {"coordinate": coordinate, "names": names, "sha256": hashlib.sha256(pom).hexdigest()}
        parent = project.find("{*}parent")
        if parent is None or project.find("{*}licenses") is not None:
            raise ValueError("Missing license declaration")
        coordinate = ":".join(parent.findtext("{*}" + field, "") for field in ("groupId", "artifactId", "version"))
    raise ValueError("Circular Maven license inheritance")


CONNECTOR_LICENSE_SHA256 = "0e9d31307fe04e2b7683cca011c54c06989f185cb665d6e8945f17f86a0fb58c"


def connector_evidence(jar):
    """Check the actual Connector/J distribution, including JDBC discovery and its notice."""
    provider = "META-INF/services/java.sql.Driver"
    driver = "com/mysql/cj/jdbc/Driver.class"
    source = "com/mysql/cj/jdbc/MysqlDataSource.class"
    with zipfile.ZipFile(io.BytesIO(jar)) as archive:
        names = archive.namelist()
        for entry in ("LICENSE", provider, driver, source):
            if names.count(entry) != 1 or not 0 < archive.getinfo(entry).file_size <= 1024 * 1024:
                raise ValueError("Missing or ambiguous Connector/J entry")
        provider_name = archive.read(provider).decode("utf-8").strip()
        if provider_name != "com.mysql.cj.jdbc.Driver":
            raise ValueError("Unexpected Connector/J driver provider")
        return {"license_sha256": hashlib.sha256(archive.read("LICENSE")).hexdigest(),
                "driver": driver, "data_source": source, "provider": provider_name}


def conflict_record(coordinate, names, chosen, edges):
    """Keep every reported option and a shortest path from a reactor module."""
    owners = {}
    for parent, child in sorted(edges):
        owners.setdefault(child, []).append(parent)
    owner = RUNTIME_OWNERS.get(coordinate.rsplit(":", 1)[0])
    paths = deque([[coordinate]])
    seen = {coordinate}
    route = []
    while paths:
        path = paths.popleft()
        if path[0].startswith("io.ddd4j.boot:") and (not owner or path[0].split(":")[1] == owner):
            route = path
            break
        for parent in owners.get(path[0], []):
            if parent not in seen:
                paths.append([parent] + path)
                seen.add(parent)
    return {"inventory": sorted(names), "blocked": sorted(s for s in names if FORBIDDEN.search(s)),
            "selection": chosen.get(coordinate), "path": route}


def runtime_artifact(repository, coordinate):
    """Verify the four pinned releases against their own published POMs."""
    pom, _, names = project_pom(repository, coordinate)
    group, artifact, _ = coordinate.split(":")
    jar = coordinate_path(repository, coordinate, "jar").read_bytes()
    proof = {}
    if group == "com.mysql" and artifact == "mysql-connector-j":
        # Retain the observed digests and POM even if the JAR is invalid.
        try:
            proof.update(connector_evidence(jar))
            if (coordinate != "com.mysql:mysql-connector-j:26.10.0"
                    or proof["license_sha256"] != CONNECTOR_LICENSE_SHA256):
                proof["connector_error"] = "unverified Connector/J license digest"
        except (ValueError, zipfile.BadZipFile):
            proof["connector_error"] = "cannot verify Connector/J license and JDBC entries"
    if group == "com.alibaba.cola" and artifact in COLA_API:
        entry = f"META-INF/maven/{group}/{artifact}/pom.xml"
        api = COLA_API[artifact]
        with zipfile.ZipFile(io.BytesIO(jar)) as archive:
            contents = archive.namelist()
            if contents.count(entry) != 1 or contents.count(api) != 1:
                raise ValueError("Missing or ambiguous COLA POM or API")
            if archive.getinfo(entry).file_size != len(pom) or archive.read(entry) != pom:
                raise ValueError("COLA embedded POM differs from its published declaration")
            proof = {"embedded_pom_sha256": hashlib.sha256(pom).hexdigest(), "api": api}
    return {**proof, "pom_sha256": hashlib.sha256(pom).hexdigest(),
            "jar_sha256": hashlib.sha256(jar).hexdigest(), "licenses": names}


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
        if sum(key.startswith(f"io.ddd4j.boot:{owner}:") for key in included) > 1:
            yield f"{coordinate}: ambiguous versions of {owner}"
        if not any(parent.startswith(f"io.ddd4j.boot:{owner}:") and child == coordinate
                   for parent, child in edges):
            yield f"{coordinate}: missing direct dependency from {owner}"


def check(report, sbom, selections, exclusions, *, runtime_baseline=None, conflicts=None, violations=None):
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
        if selection in names and ALLOWED.fullmatch(selection) and not FORBIDDEN.search(selection):
            passes.append(f"Selected {selection} for {coordinate}")
            continue
        if selection is None and coordinate in build_only and coordinate not in included:
            passes.append(f"Excluded build-tool component absent from SBOM: {coordinate}")
            continue
        if conflicts is not None:
            conflicts[coordinate] = conflict_record(coordinate, names, chosen, edges)
        if selection is not None:
            errors.append(f"{coordinate}: selected license is absent or not allowed: {selection}")
        else:
            target = errors if violations is None else violations
            target.append(f"{coordinate}: {', '.join(blocked)}")
    return passes, errors


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--report", required=True, type=Path)
    parser.add_argument("--sbom", required=True, type=Path)
    parser.add_argument("--selections", required=True, type=Path)
    parser.add_argument("--build-tool-exclusions", required=True, type=Path)
    parser.add_argument("--violations", required=True, type=Path)
    parser.add_argument("--runtime-repository", type=Path)
    parser.add_argument("--distribution-root", type=Path)
    args = parser.parse_args()
    manifest = args.violations.with_name("distribution-manifest.json")
    if args.distribution_root:
        manifest.unlink(missing_ok=True)
    baseline = Path(__file__).resolve().parents[1] / "config/license-runtime-evidence.tsv"
    conflicts = {}
    violations = []
    passes, errors = check(args.report, args.sbom, args.selections, args.build_tool_exclusions,
                           runtime_baseline=baseline, conflicts=conflicts, violations=violations)
    if args.runtime_repository:
        for coordinate, detail in conflicts.items():
            try:
                detail["declared"] = declared_license(args.runtime_repository, coordinate)
            except (ValueError, OSError, ET.ParseError) as exc:
                # A missing source cannot replace or clear the original violation.
                detail["declaration_error"] = type(exc).__name__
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
            if "connector_error" in record:
                errors.append(f"{coordinate}: {record['connector_error']}")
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
    args.violations.with_name("license-conflicts.json").write_text(
        json.dumps(conflicts, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    for line in passes:
        print("[PASS] " + line)
    # The inventory is immutable audit evidence, including non-distributable uses.
    args.violations.write_text("".join(line + "\n" for line in violations + errors), encoding="utf-8")
    if args.distribution_root:
        from distribution_license import audit
        if not args.runtime_repository:
            raise ValueError("distribution audit requires original artifacts")
        inventory = read_table(baseline)
        if not errors:
            data = audit(args.distribution_root, inventory, *sbom_graph(args.sbom))
            isolated = {row["coordinate"] for row in data["blockedUses"]}
            # A single forbidden production edge already fails audit(). Unclassified
            # conflicts, missing originals and any new violation remain fatal.
            if isolated != set(conflicts) or len(violations) != len(isolated):
                errors.append("Unclassified conflict or missing non-distributable inventory")
            else:
                for line in violations:
                    print("[BLOCKED FROM DISTRIBUTION] " + line)
                manifest.write_text(json.dumps(data, sort_keys=True, indent=2) + "\n", encoding="utf-8")
                print(f"[PASS] Verified {len(data['artifacts'])} framework artifacts, "
                      f"{len(data['blockedUses'])} non-distributed uses remain prohibited")
                return
    errors.extend(violations)
    if errors:
        for line in errors:
            print("[FAIL] " + line)
        raise SystemExit(1)
    print("[PASS] No blocked component license is present in the release SBOM")


if __name__ == "__main__":
    main()
