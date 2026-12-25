"""Provenance regressions. Verified metadata never substitutes for a license grant."""
import hashlib
import importlib.util
import json
import subprocess
import sys
from pathlib import Path
import tempfile
import unittest
import zipfile


SPEC = importlib.util.spec_from_file_location("policy", Path(__file__).with_name("check-license-policy.py"))
policy = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(policy)


class ConflictEvidenceTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.repo = Path(temp.name)
        self.mysql = "com.mysql:mysql-connector-j:26.10.0"

    def write_pom(self, gav, parent=None, licenses=()):
        group, name, version = gav.split(":")
        folder = self.repo / group.replace(".", "/") / name / version
        folder.mkdir(exist_ok=True, parents=True)
        text = f"<groupId>{group}</groupId><artifactId>{name}</artifactId><version>{version}</version>"
        if parent:
            g, a, v = parent.split(":")
            text += f"<parent><groupId>{g}</groupId><artifactId>{a}</artifactId><version>{v}</version></parent>"
        if licenses:
            records = "".join(f"<license><name>{n}</name></license>" for n in licenses)
            text += f"<licenses>{records}</licenses>"
        pom = folder / f"{name}-{version}.pom"
        pom.write_text(f"<project>{text}</project>")
        return pom

    def test_inherited_license_is_preserved_alongside_short_inventory_name(self):
        gav = "example:module:1"
        parent = "example:parent:1"
        self.write_pom(gav, parent)
        pom = self.write_pom(parent, licenses=["LGPL 2.1"])
        item = policy.declared_license(self.repo, gav)
        self.assertEqual(["LGPL 2.1"], item["names"])
        self.assertEqual(parent, item["coordinate"])
        self.assertEqual(hashlib.sha256(pom.read_bytes()).hexdigest(), item["sha256"])
        self.write_pom(gav, parent, ["GNU Lesser General Public License", "Eclipse Public License - v 1.0"])
        self.assertEqual(gav, policy.declared_license(self.repo, gav)["coordinate"])
        self.assertEqual(2, len(policy.declared_license(self.repo, gav)["names"]))

    def test_parent_loop_wrong_gav_and_untrusted_path_cannot_supply_evidence(self):
        self.write_pom("example:a:1", "example:b:1")
        self.write_pom("example:b:1", "example:a:1")
        with self.assertRaises(ValueError):
            policy.declared_license(self.repo, "example:a:1")
        bad = self.write_pom("example:a:1", licenses=["MIT"])
        bad.write_text(bad.read_text().replace("<version>1", "<version>2"))
        with self.assertRaises(ValueError):
            policy.declared_license(self.repo, "example:a:1")
        with self.assertRaises(ValueError):
            policy.declared_license(self.repo, "example:../external:1")

    def test_connector_requires_unique_license_provider_and_actual_data_source(self):
        jar = self.repo / "mysql.jar"
        entries = {"LICENSE": b"community notice",
                   "META-INF/services/java.sql.Driver": b"com.mysql.cj.jdbc.Driver\n",
                   "com/mysql/cj/jdbc/MysqlDataSource.class": b"implementation",
                   "com/mysql/cj/jdbc/Driver.class": b"driver"}
        for missing in [*entries, None]:
            with zipfile.ZipFile(jar, "w") as z:
                for path, content in entries.items():
                    if path != missing:
                        z.writestr(path, content)
            if missing:
                with self.assertRaises(ValueError):
                    policy.connector_evidence(jar.read_bytes())
            else:
                proof = policy.connector_evidence(jar.read_bytes())
                self.assertEqual(hashlib.sha256(entries["LICENSE"]).hexdigest(), proof["license_sha256"])
        with zipfile.ZipFile(jar, "w") as z:
            for path, content in entries.items():
                z.writestr(path, b"other.Driver" if "services" in path else content)
        with self.assertRaises(ValueError):
            policy.connector_evidence(jar.read_bytes())

    def test_ambiguous_direct_owner_is_not_accepted(self):
        baseline = Path(__file__).resolve().parents[1] / "config/license-runtime-evidence.tsv"
        expected = policy.read_table(baseline)
        inventory = {gav: {value} for gav, value in expected.items()}
        edges = {("io.ddd4j.boot:" + policy.RUNTIME_OWNERS[gav.rsplit(":", 1)[0]] + ":1", gav)
                 for gav in expected}
        included = set(expected) | {owner for owner, _ in edges}
        self.assertEqual([], list(policy.runtime_errors(inventory, included, edges, {}, baseline)))
        included.add("io.ddd4j.boot:ddd4j-boot-sample-infrastructure-common:2")
        problems = list(policy.runtime_errors(inventory, included, edges, {}, baseline))
        self.assertTrue(any("ambiguous" in line and self.mysql in line for line in problems))

    def test_conflicts_include_unselected_declarations_and_nearest_module(self):
        gav = "example:component:1"
        owner = "io.ddd4j.boot:sample:1"
        mid = "example:transitive:1"
        names = {"LGPL", "Eclipse Public License - v 1.0"}
        edges = {(owner, mid), (mid, gav), (gav, mid)}
        entry = policy.conflict_record(gav, names, {}, edges)
        self.assertEqual(sorted(names), entry["inventory"])
        self.assertEqual(["LGPL"], entry["blocked"])
        self.assertEqual([owner, mid, gav], entry["path"])
        self.assertIsNone(entry["selection"])
        self.assertEqual([], policy.conflict_record(gav, names, {}, set())["path"])


    def test_cli_keeps_the_original_blocker_and_reports_the_parent(self):
        coordinate = "example:module:1"
        parent = "example:parent:1"
        self.write_pom(coordinate, parent)
        self.write_pom(parent, licenses=["LGPL 2.1"])
        (self.repo / "inventory").write_text("    LGPL:\n        * Item (example:module:1 - example)\n")
        (self.repo / "empty").write_text("")
        (self.repo / "sbom.json").write_text(json.dumps({
            "bomFormat": "CycloneDX",
            "components": [{"bom-ref": "item", "group": "example", "name": "module", "version": "1"}],
            "dependencies": [{"ref": "item", "dependsOn": []}],
        }))
        result = subprocess.run([
            sys.executable, str(Path(__file__).with_name("check-license-policy.py")),
            "--report", "inventory", "--sbom", "sbom.json", "--violations", "violations",
            "--selections", "empty", "--build-tool-exclusions", "empty", "--runtime-repository", "."
        ], cwd=self.repo, capture_output=True, text=True)
        self.assertEqual(1, result.returncode)
        self.assertIn(coordinate + ": LGPL", (self.repo / "violations").read_text().splitlines())
        report = json.loads((self.repo / "license-conflicts.json").read_text())
        self.assertEqual(["LGPL"], report[coordinate]["inventory"])
        self.assertEqual(["LGPL 2.1"], report[coordinate]["declared"]["names"])
        self.assertEqual(parent, report[coordinate]["declared"]["coordinate"])


if __name__ == "__main__":
    unittest.main()
