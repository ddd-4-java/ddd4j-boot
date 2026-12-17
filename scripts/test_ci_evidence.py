"""CI 必须拒绝缺失、空白、跳过或未达到原门槛的报告。"""
import tempfile
import unittest
from pathlib import Path

import verify_ci_evidence as evidence


class CiEvidenceTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name)

    def write(self, path, text):
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def test_requires_execution_data_and_module_line_counter(self):
        target = self.root / "target"
        report = target / "site/jacoco/jacoco.xml"
        xml = '<report name="core"><counter type="LINE" covered="9" missed="1"/></report>'
        self.write(report, xml)
        with self.assertRaises(OSError):
            evidence.coverage(target, "core")
        self.write(target / "jacoco.exec", "data")
        self.assertEqual((9, 10), evidence.coverage(target, "core"))
        for invalid in (xml.replace('name="core"', 'name="cache"'),
                        xml.replace("LINE", "BRANCH"),
                        xml.replace('missed="1"', 'missed="2"'),
                        xml.replace('covered="9" missed="1"', 'covered="0" missed="0"')):
            self.write(report, invalid)
            with self.assertRaises(ValueError):
                evidence.coverage(target, "core")

    def test_requires_the_named_container_scenario(self):
        case = f'<testcase classname="{evidence.SUITE}" name="{evidence.METHOD}">{{}}</testcase>'
        for detail in ("<skipped/>", "<error/>", "<failure/>", ""):
            self.write(self.root / "suite.xml", f'<testsuite name="{evidence.SUITE}">{case.format(detail)}</testsuite>')
            if detail:
                with self.assertRaises(ValueError):
                    evidence.redis(self.root / "suite.xml")
            else:
                evidence.redis(self.root / "suite.xml")
        self.write(self.root / "suite.xml", f'<testsuite name="{evidence.SUITE}"/>')
        with self.assertRaises(ValueError):
            evidence.redis(self.root / "suite.xml")
