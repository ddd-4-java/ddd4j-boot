"""Exercise the release CLI with the branch's four runtime dependencies."""

import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
BASELINE = ROOT / "config/license-runtime-evidence.tsv"


class RuntimeLicenseEvidenceTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.folder = Path(temp.name)
        self.declarations = dict(line.split("\t") for line in BASELINE.read_text().splitlines()
                                 if line and not line.startswith("#"))
        self.assertEqual(4, len(self.declarations))
        self.mysql = next(c for c in self.declarations if c.startswith("com.mysql:"))
        self.cola = next(c for c in self.declarations if ":cola-component-dto:" in c)
        self.exclusions = self.folder / "exclusions"
        self.selections = self.folder / "selections"
        self.edges = {}
        for coordinate in self.declarations:
            owner = ("ddd4j-boot-sample-infrastructure-common" if coordinate == self.mysql
                     else "ddd4j-boot-extension-cola")
            self.edges.setdefault("io.ddd4j.boot:" + owner + ":1", []).append(coordinate)
        self.components = set(self.edges) | set(self.declarations)

    def run_policy(self, *extra):
        inventory = self.folder / "licenses.txt"
        inventory.write_text("".join(f"    {name}:\n        * Item ({key} - example)\n"
                                     for key, name in self.declarations.items()))
        nodes = []
        for key in sorted(self.components):
            group, name, version = key.split(":")
            nodes.append({"bom-ref": key, "group": group, "name": name, "version": version})
        sbom = self.folder / "sbom.json"
        sbom.write_text(json.dumps({
            "bomFormat": "CycloneDX", "components": nodes,
            "dependencies": [{"ref": key, "dependsOn": self.edges.get(key, [])}
                             for key in sorted(self.components)],
        }))
        violations = self.folder / "violations"
        result = subprocess.run([
            sys.executable, str(ROOT / "scripts/check-license-policy.py"),
            "--report", str(inventory), "--sbom", str(sbom),
            "--selections", str(self.selections), "--build-tool-exclusions", str(self.exclusions),
            "--violations", str(violations), *extra,
        ], capture_output=True, text=True)
        self.assertEqual(1, result.returncode, result.stdout + result.stderr)
        return violations.read_text().splitlines()

    def test_changed_pom_and_missing_artifacts_add_failures_without_erasing_originals(self):
        group, artifact, version = self.mysql.split(":")
        directory = self.folder.joinpath(*group.split("."), artifact, version)
        directory.mkdir(parents=True)
        (directory / f"{artifact}-{version}.jar").write_bytes(b"jar")
        (directory / f"{artifact}-{version}.pom").write_text(
            f"<project><groupId>{group}</groupId><artifactId>{artifact}</artifactId>"
            f"<version>{version}</version><licenses><license><name>MIT</name></license></licenses></project>")
        failures = self.run_policy("--runtime-repository", str(self.folder))
        for key, value in self.declarations.items():
            self.assertIn(f"{key}: {value}", failures)
        self.assertIn(self.mysql + ": published POM license mismatch", failures)
        self.assertIn(self.cola + ": cannot verify runtime artifact (FileNotFoundError)", failures)
        proof = json.loads((self.folder / "runtime-artifacts.json").read_text())
        self.assertEqual(["MIT"], proof[self.mysql]["licenses"])

    def test_accurate_evidence_still_blocks_all_four(self):
        self.assertCountEqual([f"{k}: {v}" for k, v in self.declarations.items()], self.run_policy())

    def test_missing_inventory_row_is_reported_even_if_another_license_is_blocked(self):
        del self.declarations[self.cola]
        self.assertIn(self.cola + ": license inventory version mismatch", self.run_policy())

    def test_missing_from_both_inputs_cannot_be_excluded_as_a_tool(self):
        del self.declarations[self.mysql]
        self.components.remove(self.mysql)
        for children in self.edges.values():
            if self.mysql in children:
                children.remove(self.mysql)
        self.exclusions.write_text(f"{self.mysql}\tbuild only\n")
        failures = self.run_policy()
        self.assertIn(self.mysql + ": SBOM version mismatch", failures)
        self.assertIn(self.mysql + ": runtime dependency in build-tool exclusions", failures)

    def test_unrelated_parent_cannot_replace_required_edge(self):
        for children in self.edges.values():
            if self.cola in children:
                children.remove(self.cola)
            else:
                children.append(self.cola)
        self.assertIn(self.cola + ": missing direct dependency from ddd4j-boot-extension-cola",
                      self.run_policy())

    def test_another_version_cannot_be_silently_added(self):
        self.components.add(self.mysql.rsplit(":", 1)[0] + ":0")
        self.assertIn(self.mysql + ": SBOM version mismatch", self.run_policy())

    def test_relabeling_or_selecting_an_unverified_license_cannot_pass(self):
        for key in self.declarations:
            self.declarations[key] = "Apache-2.0"
        self.selections.write_text(f"{self.cola}\tApache-2.0\n")
        failures = self.run_policy()
        for key in self.declarations:
            self.assertIn(key + ": unexpected runtime license declaration", failures)

    def test_no_stale_runtime_exclusions(self):
        file = ROOT / "config/license-build-tool-exclusions.tsv"
        if file.exists():
            for line in file.read_text().splitlines():
                self.assertFalse(line.startswith(("com.mysql:mysql-connector-j:", "com.alibaba.cola:cola-component-")), line)

    def test_same_declaration_does_not_authorize_replaced_files(self):
        group, artifact, version = self.mysql.split(":")
        directory = self.folder.joinpath(*group.split("."), artifact, version)
        directory.mkdir(parents=True)
        (directory / f"{artifact}-{version}.jar").write_bytes(b"replacement")
        (directory / f"{artifact}-{version}.pom").write_text(
            f"<project><groupId>{group}</groupId><artifactId>{artifact}</artifactId>"
            f"<version>{version}</version><licenses><license><name>{self.declarations[self.mysql]}"
            "</name></license></licenses></project>")
        failures = self.run_policy("--runtime-repository", str(self.folder))
        for kind in ("pom", "jar"):
            self.assertIn(f"{self.mysql}: published {kind} digest mismatch", failures)
        self.assertIn(f"{self.mysql}: {self.declarations[self.mysql]}", failures)
