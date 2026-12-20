"""Regression tests for component-level release license checks."""

import importlib.util
import json
from pathlib import Path
import tempfile
import unittest


MODULE = Path(__file__).with_name("check-license-policy.py")
SPEC = importlib.util.spec_from_file_location("check_license_policy", MODULE)
POLICY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(POLICY)


class LicensePolicyTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        root = Path(self.temp.name)
        self.report = root / "THIRD-PARTY.txt"
        self.sbom = root / "sbom.json"
        self.selections = root / "selections.tsv"
        self.exclusions = root / "exclusions.tsv"
        self.report.write_text(
            "    LGPL:\n"
            "        * Logback (ch.qos.logback:logback-core:1.5.36 - example)\n"
            "    EPL-2.0:\n"
            "        * Logback (ch.qos.logback:logback-core:1.5.36 - example)\n"
            "    GPL:\n"
            "        * Bad (example:bad:1 - example)\n",
            encoding="utf-8",
        )
        self._write_sbom(["ch.qos.logback:logback-core:1.5.36", "example:bad:1"])

    def _write_sbom(self, coordinates):
        components = []
        for coordinate in coordinates:
            group, name, version = coordinate.split(":")
            components.append({
                "bom-ref": f"pkg:maven/{group}/{name}@{version}",
                "group": group, "name": name, "version": version,
            })
        self.sbom.write_text(json.dumps({
            "bomFormat": "CycloneDX",
            "components": components,
            "dependencies": [{"ref": item["bom-ref"], "dependsOn": []}
                             for item in components],
        }), encoding="utf-8")

    def test_observed_pom_cannot_be_substituted_by_inventory_text(self):
        root = self.report.parent
        gav = 'com.mysql:mysql-connector-j:1'
        base = root / 'com/mysql/mysql-connector-j/1'
        base.mkdir(parents=True)
        (base / 'mysql-connector-j-1.jar').write_bytes(b'jar')
        pom = base / 'mysql-connector-j-1.pom'
        pom.write_text('<project><groupId>com.mysql</groupId><artifactId>mysql-connector-j</artifactId>'
                       '<version>1</version><licenses><license><name>GPL</name></license></licenses></project>')
        result = POLICY.runtime_artifact(root, gav)
        self.assertEqual(['GPL'], result['licenses'])
        self.assertEqual(64, len(result['jar_sha256']))
        pom.write_text(pom.read_text().replace('<version>1', '<version>2'))
        with self.assertRaises(ValueError):
            POLICY.runtime_artifact(root, gav)

    def test_license_choice_must_be_a_complete_allowed_declaration(self):
        # A fragment of a conditional or compound label is not a second grant.
        for name in ("MIT AND LicenseRef-Vendor", "EPL-2.0 with additional terms", "Non-MIT"):
            with self.subTest(name=name):
                self.report.write_text(
                    "    LGPL:\n        * Library (example:library:1 - example)\n"
                    f"    {name}:\n        * Library (example:library:1 - example)\n")
                self._write_sbom(["example:library:1"])
                self.selections.write_text(f"example:library:1\t{name}\n")
                passed, errors = POLICY.check(self.report, self.sbom, self.selections, self.exclusions)
                self.assertFalse(passed)
                self.assertTrue(any("example:library:1" in line for line in errors))

    def test_compact_gpl_labels_still_require_a_real_alternative(self):
        for label in ("GPL2 w/ CPE", "GPLv2+CE", "GPL3"):
            with self.subTest(label=label):
                self.report.write_text(f"    {label}:\n        * Library (example:library:1 - example)\n")
                self._write_sbom(["example:library:1"])
                self.assertTrue(POLICY.check(self.report, self.sbom, self.selections, self.exclusions)[1])

    def test_selected_compatible_license_does_not_hide_other_component(self):
        self.selections.write_text("ch.qos.logback:logback-core:1.5.36\tEPL-2.0\n")
        passes, errors = POLICY.check(
            self.report, self.sbom, self.selections, self.exclusions)
        self.assertEqual(1, len(passes))
        self.assertEqual(1, len(errors))
        self.assertIn("example:bad:1", errors[0])

    def test_exclusion_requires_component_absent_from_sbom(self):
        self.selections.write_text("ch.qos.logback:logback-core:1.5.36\tEPL-2.0\n")
        self.exclusions.write_text("example:bad:1\tbuild tool\n")
        self.assertEqual(1, len(POLICY.check(
            self.report, self.sbom, self.selections, self.exclusions)[1]))
        self._write_sbom(["ch.qos.logback:logback-core:1.5.36"])
        self.assertEqual([], POLICY.check(
            self.report, self.sbom, self.selections, self.exclusions)[1])

    def test_blocked_selection_and_empty_sbom_fail(self):
        self.selections.write_text("ch.qos.logback:logback-core:1.5.36\tLGPL\n")
        self.assertIn("not allowed", POLICY.check(
            self.report, self.sbom, self.selections, self.exclusions)[1][0])
        self.sbom.write_text('{"bomFormat":"CycloneDX","components":[],"dependencies":[]}')
        with self.assertRaisesRegex(ValueError, "empty"):
            POLICY.check(self.report, self.sbom, self.selections, self.exclusions)


    def test_catalog_jna_selection_requires_exact_coordinate_and_declaration(self):
        selected = MODULE.parents[1] / "config/license-selections.tsv"
        for version, has_apache, allowed in [
            ("5.19.1", True, True), ("5.19.1", False, False), ("5.19.2", True, False),
        ]:
            with self.subTest(version=version, has_apache=has_apache):
                coordinate = "net.java.dev.jna:jna:" + version
                component = f"        * JNA ({coordinate} - example)\n"
                report = "    LGPL-2.1-or-later:\n" + component
                if has_apache:
                    report += "    Apache 2.0:\n" + component
                self.report.write_text(report, encoding="utf-8")
                self._write_sbom([coordinate])
                passes, errors = POLICY.check(self.report, self.sbom, selected, self.exclusions)
                self.assertEqual(allowed, bool(passes))
                self.assertEqual(not allowed, bool(errors))

    def test_satoken_module_declares_verified_metadata_for_exact_versions(self):
        module = MODULE.parents[1] / "ddd4j-boot-auth/ddd4j-boot-auth-satoken"
        rows = (module / "LICENSE-3RD-PARTY.properties").read_text(encoding="utf-8").splitlines()
        self.assertIn("jakarta-regexp--jakarta-regexp--1.4=Apache-2.0", rows)
        self.assertIn("oro--oro--2.0.8=Apache-1.1", rows)

    def test_missing_metadata_does_not_turn_apache_1_1_into_an_approval(self):
        self.report.write_text(
            "    Apache-2.0:\n        * Regexp (jakarta-regexp:jakarta-regexp:1.4 - example)\n"
            "    Apache-1.1:\n        * ORO (oro:oro:2.0.8 - example)\n",
            encoding="utf-8",
        )
        self._write_sbom(["jakarta-regexp:jakarta-regexp:1.4", "oro:oro:2.0.8"])
        errors = POLICY.check(self.report, self.sbom, self.selections, self.exclusions)[1]
        self.assertEqual(["oro:oro:2.0.8: Apache-1.1"], errors)


    def test_exact_apache_2_license_aliases_are_valid_selections(self):
        coordinate = "example:dual-licensed:1"
        for name in ("AL 2.0", "Apache License 2.0", "Apache License v2.0"):
            with self.subTest(name=name):
                self.report.write_text(
                    f"    LGPL:\n        * Dual ({coordinate} - example)\n"
                    f"    {name}:\n        * Dual ({coordinate} - example)\n",
                    encoding="utf-8",
                )
                self._write_sbom([coordinate])
                self.selections.write_text(f"{coordinate}\t{name}\n", encoding="utf-8")
                self.assertEqual([], POLICY.check(
                    self.report, self.sbom, self.selections, self.exclusions)[1])

        self.report.write_text(
            f"    LGPL:\n        * Dual ({coordinate} - example)\n"
            f"    Apache License 2.1:\n        * Dual ({coordinate} - example)\n",
            encoding="utf-8",
        )
        self.selections.write_text(f"{coordinate}\tApache License 2.1\n", encoding="utf-8")
        self.assertEqual(1, len(POLICY.check(
            self.report, self.sbom, self.selections, self.exclusions)[1]))


if __name__ == "__main__":
    unittest.main()
