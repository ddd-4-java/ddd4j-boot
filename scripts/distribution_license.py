"""Audit Maven 4's consumer artifacts, not a shared ~/.m2 cache or an aggregate scope."""
import hashlib
import json
from pathlib import Path
import shutil
import subprocess
import sys
import zipfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
LEGACY = "ddd4j-boot-extension-cola"
NATIVE = "ddd4j-boot-extension-catchlog"
MYSQL = "com.mysql:mysql-connector-j"
SAMPLE = "ddd4j-boot-sample-"
GROUP = "io.ddd4j.boot"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def modules(root):
    def walk(directory):
        pom = ET.parse(directory / "pom.xml").getroot()
        yield directory, pom
        for sub in pom.findall("{*}subprojects/{*}subproject") + pom.findall("{*}modules/{*}module"):
            child = (directory / sub.text).resolve()
            require(root in child.parents, "module outside reactor")
            yield from walk(child)
    yield from walk(root.resolve())


def verify_owners(root):
    seen = set()
    for directory, pom in modules(root):
        name = pom.findtext("{*}artifactId")
        require(name and name not in seen, "invalid or duplicate module")
        seen.add(name)
        sample = (root.resolve() / "ddd4j-boot-samples") in directory.parents
        require(sample == name.startswith(SAMPLE), f"unexpected sample identity: {name}")
        if sample or name in {LEGACY, "ddd4j-boot-samples"}:
            require(pom.findtext("{*}properties/{*}maven.deploy.skip") == "true", f"deployment not disabled: {name}")
        for dep in pom.findall("{*}dependencies/{*}dependency"):
            group = dep.findtext("{*}groupId")
            artifact = dep.findtext("{*}artifactId")
            if group == "com.alibaba.cola":
                require(name == LEGACY, f"COLA outside compatibility module: {name}")
            if group == "com.mysql" and artifact == "mysql-connector-j":
                classify(name, MYSQL, dep.findtext("{*}scope", "compile"))
        if name == SAMPLE + "infrastructure-common":
            for java in (directory / "src/main").rglob("*.java"):
                require("com.mysql." not in java.read_text(), f"vendor coupling: {java}")
    require({LEGACY, NATIVE, SAMPLE + "webmvc", SAMPLE + "infrastructure-common"} <= seen,
            "missing mandatory reactor owner")


def classify(owner, ga, scope):
    if ga == MYSQL:
        if owner == "ddd4j-boot-data-mybatis" and scope == "test":
            return "test"
        if owner.startswith(SAMPLE) and owner != SAMPLE + "infrastructure-common" and scope in {
                "compile", "runtime", "test"}:
            return "sample"
    if ga.startswith("com.alibaba.cola:") and owner == LEGACY and scope in {"compile", "runtime"}:
        return "legacy"
    raise ValueError(f"forbidden distribution edge: {owner} -> {ga} ({scope})")


def inspect_archive(path):
    with zipfile.ZipFile(path) as archive:
        require(archive.namelist() and archive.testzip() is None, f"invalid archive: {path}")
        for item in archive.infolist():
            name = item.filename.lower().replace('\\', '/')
            require(not any(token in name for token in (
                "com/alibaba/cola/", "com/mysql/cj/", "com/mysql/jdbc/", "com.alibaba.cola/",
                "mysql-connector-j", "cola-component-")), f"blocked entry: {path}:{name}")
            if item.is_dir():
                continue
            with archive.open(item) as content:
                require(not name.endswith((".jar", ".war", ".zip")) and content.read(4) != b"PK\x03\x04",
                        f"unverified nested archive: {path}:{name}")
            if name.endswith(".class"):
                raw = archive.read(item)
                require(not any(marker in raw for marker in (b"com/alibaba/cola/", b"com/mysql/cj/",
                                                            b"com/mysql/jdbc/")), f"vendor class: {path}:{name}")


def digest(path):
    require(path.is_file() and not path.is_symlink(), f"missing or linked artifact: {path}")
    return hashlib.sha256(path.read_bytes()).hexdigest()


def children(tree):
    for child in tree.get("children", []):
        yield child
        yield from children(child)


def candidate(root, name, version, packaging):
    base = root / "target/project-local-repo" / GROUP / name / version
    prefix = f"{name}-{version}"
    pom = base / (prefix + "-consumer.pom")
    model = ET.parse(pom).getroot()
    require(model.findtext("{*}artifactId") == name and
            (model.findtext("{*}version") or model.findtext("{*}parent/{*}version")) == version and
            (model.findtext("{*}groupId") or model.findtext("{*}parent/{*}groupId")) == GROUP,
            f"consumer coordinate mismatch: {name}")
    for dep in model.findall(".//{*}dependencies/{*}dependency"):
        ga = dep.findtext("{*}groupId", "") + ":" + dep.findtext("{*}artifactId", "")
        if ga == MYSQL or ga.startswith("com.alibaba.cola:"):
            classify(name, ga, dep.findtext("{*}scope", "compile"))
    files = {"pom": pom}
    if packaging == "jar":
        files["jar"] = base / (prefix + ".jar")
        sources = base / (prefix + "-sources.jar")
        if sources.exists():
            files["sources.jar"] = sources
    else:
        require(packaging == "pom", f"unknown packaging: {name}")
    for file in files.values():
        if file.suffix == ".jar":
            inspect_archive(file)
    return {suffix: [str(path.relative_to(root)), digest(path)] for suffix, path in files.items()}


def audit(root, baseline, included, edges):
    root = root.resolve()
    verify_owners(root)
    by_ga = {gav.rsplit(":", 1)[0]: gav for gav in baseline}
    uses, artifacts, matched, production = [], {}, set(), set()
    version = ET.parse(root / "pom.xml").findtext("{*}properties/{*}revision")
    require(version, "missing root revision")
    for directory, pom in modules(root):
        owner = pom.findtext("{*}artifactId")
        tree = json.loads((directory / "target/ddd4j-dependency-tree.json").read_text())
        owner_gav = f"{GROUP}:{owner}:{version}"
        require((tree["groupId"], tree["artifactId"], tree["version"]) == (GROUP, owner, version)
                and owner_gav in included, f"tree identity mismatch: {owner}")
        publish = not owner.startswith(SAMPLE) and owner not in {LEGACY, "ddd4j-boot-samples"}
        for dep in children(tree):
            ga = dep["groupId"] + ":" + dep["artifactId"]
            if publish and dep["groupId"] == GROUP:
                require(dep["artifactId"] != LEGACY and not dep["artifactId"].startswith(SAMPLE),
                        f"non-distributable dependency in {owner}")
            if publish and dep["scope"] != "test":
                production.add(ga + ":" + dep["version"])
            if ga not in by_ga:
                require(not ga.startswith("com.alibaba.cola:"), f"unregistered COLA: {ga}")
                continue
            gav = ga + ":" + dep["version"]
            require(by_ga[ga] == gav, f"unverified version: {gav}")
            scope = dep["scope"]
            bucket = classify(owner, ga, scope)
            uses.append(dict(owner=owner, coordinate=gav, scope=scope, distribution=bucket))
            if dep in tree["children"]:
                matched.add((owner_gav, gav))
        if publish:
            artifacts[owner] = candidate(root, owner, version, pom.findtext("{*}packaging", "jar"))
    require(production and not production.intersection(baseline), "forbidden production dependency")
    require(production <= included, "missing production nodes in full SBOM")
    require(matched == {(src, dst) for src, dst in edges if dst in baseline},
            "SBOM and classified direct edges differ")
    require({v["coordinate"] for v in uses} == set(baseline), "incomplete usage inventory")
    return {"commit": subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=root, text=True).strip(),
            "version": version, "blockedUses": uses, "artifacts": artifacts,
            "productionDependencies": sorted(production)}


def stage(manifest, folder, version):
    data = json.loads(manifest.read_text())
    require(data["version"] == version and data["commit"] == subprocess.check_output(
        ["git", "rev-parse", "HEAD"], cwd=ROOT, text=True).strip(), "stale distribution audit")
    verify_owners(ROOT)
    names = []
    for directory, model in modules(ROOT):
        name = model.findtext("{*}artifactId")
        if name.startswith(SAMPLE) or name in {LEGACY, "ddd4j-boot-samples"}:
            continue
        files = candidate(ROOT, name, version, model.findtext("{*}packaging", "jar"))
        require(files == data["artifacts"][name], f"artifact changed after audit: {name}")
        for suffix, (source, sha) in files.items():
            target = folder / f"{name}.{suffix}"
            shutil.copyfile(ROOT / source, target)
            require(digest(target) == sha, f"staging digest mismatch: {name}")
        names.append(name)
    require(set(names) == set(data["artifacts"]), "manifest does not match reactor")
    print("\n".join(names))


if __name__ == "__main__":
    stage(Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3])
