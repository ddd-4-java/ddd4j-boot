"""回归首发检查遗漏模块或记录了错误装配类的情形。"""
from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from verify_reactor import compare, inventory, ROOT, expected


class ReactorContract(unittest.TestCase):
    def test_legacy_line_has_no_duplicate_discovery_resources(self):
        from verify_reactor import IMPORTS
        from audit_auto_configuration_contracts import registration_entries

        for path in ROOT.glob("**/src/main/resources/META-INF/" + IMPORTS):
            factories = path.parent.parent / "spring.factories"
            if factories.is_file():
                legacy = registration_entries(str(factories), factories.read_text(encoding="utf-8"))
                imports = registration_entries(str(path), path.read_text(encoding="utf-8"))
                self.assertFalse(set(legacy).intersection(imports), str(path.relative_to(ROOT)))

    def test_registration_outside_reactor(self):
        from verify_reactor import IMPORTS

        with TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "pom.xml").write_text(
                "<project><artifactId>root</artifactId><packaging>pom</packaging>"
                "<properties><spring-boot.version>3.4.0</spring-boot.version></properties></project>",
                encoding="utf-8")
            meta = Path("src/main/resources/META-INF")
            orphan = root / "ddd4j-boot-extensions/unused" / meta
            sample = root / "ddd4j-boot-samples/demo" / meta
            orphan.mkdir(parents=True)
            sample.mkdir(parents=True)
            (sample / IMPORTS).parent.mkdir()
            (sample / IMPORTS).write_text("example.SampleConfig", encoding="utf-8")
            factories = orphan / "spring.factories"
            factories.write_text("org.springframework.context.ApplicationListener=example.Listener", encoding="utf-8")
            self.assertEqual((set(), set(), []), inventory(root))
            for name, text in (
                ("spring.factories", "org.springframework.boot.autoconfigure.EnableAutoConfiguration=example.Config"),
                (IMPORTS, "example.Config"),
            ):
                with self.subTest(resource=name):
                    path = orphan / name
                    path.parent.mkdir(exist_ok=True)
                    path.write_text(text, encoding="utf-8")
                    with self.assertRaisesRegex(ValueError, "unused.*example.Config"):
                        inventory(root)
                    path.unlink()

    def test_actual_tree(self):
        self.assertEqual([], compare(*inventory(ROOT), expected(ROOT)))

    def test_missing_module_is_not_hidden_by_bom(self):
        self.assertTrue(compare(set(), {"starter"}, set(), {("starter", "a.Config")}))

    def test_bom_omission(self):
        self.assertTrue(compare({"starter"}, set(), set(), set()))

    def test_wrong_module_or_duplicate_entry(self):
        self.assertTrue(compare({"a", "b"}, {"a", "b"}, [("b", "x.C")], {("a", "x.C")}))
        self.assertTrue(compare({"a"}, {"a"}, [("a", "x.C")] * 2, {("a", "x.C")}))


if __name__ == "__main__":
    unittest.main()
