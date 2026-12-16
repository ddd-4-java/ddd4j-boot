"""全仓验收不能用缺少示例的清单判断示例依赖不在成品中。"""
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest

SPEC = importlib.util.spec_from_file_location("sbom", Path(__file__).with_name("convert-dependency-tree-sbom.py"))
SBOM = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(SBOM)


class FullReactorTests(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.output = self.root / "full.json"
        for module in ["", "library", "ddd4j-boot-samples"]:
            directory = self.root / module
            name = module or "ddd4j-boot"
            children = "" if module else ("<modules><module>library</module>"
                                           "<module>ddd4j-boot-samples</module></modules>")
            (directory / "target").mkdir(parents=True)
            (directory / "pom.xml").write_text(
                f"<project><artifactId>{name}</artifactId>{children}</project>", encoding="utf-8")
            self.tree = directory / "target/ddd4j-dependency-tree.json"
            self.tree.write_text(json.dumps({"groupId": "io.ddd4j.boot", "artifactId": name, "version": "1",
                                             "children": [{"groupId": "demo", "artifactId": name + "-dep",
                                                           "version": "2", "scope": "compile"}]}), encoding="utf-8")

    def test_complete_inventory_retains_sample_dependencies(self):
        self.assertEqual(["library"], SBOM.reactor_modules(self.root))
        SBOM.convert(self.root, self.output, full_reactor=True)
        bom = json.loads(self.output.read_text(encoding="utf-8"))
        self.assertIn("ddd4j-boot-samples-dep", {c["name"] for c in bom["components"]})
        SBOM.validate(self.output)

    def test_missing_tree_blocks_release(self):
        self.tree.unlink()
        with self.assertRaises(SystemExit):
            SBOM.convert(self.root, self.output, full_reactor=True)

    def test_wrong_tree_blocks_release(self):
        self.tree.write_bytes((self.root / "library/target/ddd4j-dependency-tree.json").read_bytes())
        with self.assertRaises(SystemExit):
            SBOM.convert(self.root, self.output, full_reactor=True)

    def test_metadata_root_has_one_identity_and_a_dependency_node(self):
        SBOM.convert(self.root, self.output, full_reactor=True)
        bom = json.loads(self.output.read_text(encoding="utf-8"))
        root = bom["metadata"]["component"]
        self.assertNotIn(root["bom-ref"], {c["bom-ref"] for c in bom["components"]})
        self.assertIn(root["bom-ref"], {d["ref"] for d in bom["dependencies"]})
        bom["components"].append(root)
        self.output.write_text(json.dumps(bom), encoding="utf-8")
        with self.assertRaises(SystemExit):
            SBOM.validate(self.output)

    def test_license_policy_reads_the_metadata_root_and_rejects_dangling_edges(self):
        spec = importlib.util.spec_from_file_location("policy", Path(__file__).with_name("check-license-policy.py"))
        policy = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(policy)
        SBOM.convert(self.root, self.output, full_reactor=True)
        coordinates = policy.sbom_components(self.output)
        self.assertIn("io.ddd4j.boot:ddd4j-boot:1", coordinates)
        self.assertIn("demo:ddd4j-boot-samples-dep:2", coordinates)
        bom = json.loads(self.output.read_text(encoding="utf-8"))
        bom["dependencies"][0]["dependsOn"].append("unknown")
        self.output.write_text(json.dumps(bom), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "disconnected"):
            policy.sbom_components(self.output)
