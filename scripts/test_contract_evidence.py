"""反例约束跨线契约，拒绝跳过、缺失、重复、跨版本或过期的证据。"""
import copy
import tempfile
import unittest
from pathlib import Path

from consistency import contract_evidence as ev


class ContractEvidenceTest(unittest.TestCase):
    def test_only_fresh_executed_cases_are_accepted(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder).resolve() / "TEST-a.Test.xml"
            case = '<testcase classname="a.Test" name="run">{}</testcase>'
            for result in ("", "<skipped/>", "<failure/>", "<error/>", "<flakyFailure/>"):
                path.write_text('<testsuite name="a.Test" tests="1"><properties>'
                                '<property name="java.specification.version" value="17"/>'
                                '</properties>' + case.format(result) + '</testsuite>')
                if result:
                    with self.assertRaises(ValueError):
                        ev.read_suite(path, "a.Test", ["run"], "17", 0)
                else:
                    ev.read_suite(path, "a.Test", ["run"], "17", 0)
                    for names, jdk, start in [(["missing"], "17", 0), (["run"], "21", 0),
                                              (["run"], "17", path.stat().st_mtime_ns + 1)]:
                        with self.assertRaises(ValueError):
                            ev.read_suite(path, "a.Test", names, jdk, start)
            path.write_text(path.read_text().replace('<flakyFailure/>', '').replace(
                '</testsuite>', case.format('') + '</testsuite>').replace('tests="1"', 'tests="2"'))
            with self.assertRaises(ValueError):
                ev.read_suite(path, "a.Test", ["run"], "17", 0)

    def test_branch_head_gates_and_named_cases_are_mandatory(self):
        base = {key: "value" for key in ev.IDENTITY}
        base["commit"] = "a" * 40
        expected = {"AUTH": {"mod/a.Test": ["run"]}}
        proof = dict(base, command=ev.COMMAND, gates=list(ev.GATES), started_ns=1, finished_ns=2,
                     sbom_sha256="b" * 64, trees={"mod": "f" * 64},
                     suites={"mod/a.Test": {"tests": ["run"], "sha256": "c" * 64}},
                     contracts=expected)
        ev.validate(proof, base, expected)
        for key, wrong in [("commit", "b" * 40), ("branch", "other"), ("java_version", "8"),
                           ("ddd4j_version", "old"), ("spring_boot_version", "old"),
                           ("gates", []), ("trees", {}), ("sbom_sha256", "bad"), ("contracts", {}),
                           ("finished_ns", 0), ("suites", {})]:
            with self.subTest(key=key), self.assertRaises(ValueError):
                ev.validate(dict(proof, **{key: wrong}), base, expected)
        for names in ([], ["other"], ["run", "run"]):
            bad = copy.deepcopy(proof)
            bad["suites"]["mod/a.Test"]["tests"] = names
            with self.assertRaises(ValueError):
                ev.validate(bad, base, expected)
