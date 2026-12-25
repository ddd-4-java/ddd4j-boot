"""Verify the release scanner independently of its process exit status."""
import json
from pathlib import Path
import tempfile
import unittest

from dependencies.check_dependencies import validate_scan_report


class ReleaseReportTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.path = Path(work.name) / 'report.json'
        self.info = {'engineVersion': '13.1.0', 'dataSource': [
            {'name': 'NVD API Last Modified', 'timestamp': '2026-12-19T00:00:00Z'}]}

    def verify(self, dependencies):
        self.path.write_text(json.dumps({'scanInfo': self.info, 'dependencies': dependencies}))
        validate_scan_report(self.path)

    def test_missing_inputs_and_old_scanner_cannot_pass(self):
        for rows in ([], [{}], [None]):
            with self.subTest(rows=rows), self.assertRaises(ValueError):
                self.verify(rows)
        self.info['engineVersion'] = '12.2.2'
        with self.assertRaises(ValueError):
            self.verify([{'fileName': 'a.jar'}])
        self.info['engineVersion'] = '13.1.0'
        self.info['dataSource'] = []
        with self.assertRaises(ValueError):
            self.verify([{'fileName': 'a.jar'}])

    def test_highest_score_across_cvss_versions_blocks_even_when_scanner_returns_zero(self):
        for field, key in [('cvssv2', 'score'), ('cvssv3', 'baseScore'), ('cvssv4', 'baseScore')]:
            finding = {'name': 'CVE-example', 'cvssv3': {'baseScore': 3.0}, field: {key: 7}}
            with self.subTest(field=field), self.assertRaises(ValueError):
                self.verify([{'fileName': 'a.jar', 'vulnerabilities': [finding]}])
        self.verify([{'fileName': 'a.jar', 'vulnerabilities': [
            {'name': 'CVE-example', 'cvssv3': {'baseScore': 6.9}}]}])

    def test_missing_and_invalid_scores_are_not_a_pass(self):
        for score in ({}, {'cvssv3': {}}, {'cvssv2': {'score': 'NaN'}}, {'cvssv4': {'baseScore': 11}}):
            with self.subTest(score=score), self.assertRaises(ValueError):
                self.verify([{'fileName': 'a.jar', 'vulnerabilities': [{'name': 'CVE-example', **score}]}])

    def test_known_affected_package_without_its_advisory_is_not_clean(self):
        for name, package in [
                ('shiro-core-1.13.0.jar', 'org.apache.shiro/shiro-core@1.13.0'),
                ('mq.jar (shaded: ch.qos.logback:logback-core:1.3.5)', 'ch.qos.logback/logback-core@1.3.5')]:
            with self.subTest(name=name), self.assertRaises(ValueError):
                self.verify([{'fileName': name, 'packages': [{'id': 'pkg:maven/' + package}]}])
        self.verify([{'fileName': 'shiro-extension-core.jar'}])

    def test_missing_retirejs_alert_does_not_make_affected_swagger_assets_clean(self):
        for field in [
                dict(packages=[dict(id='pkg:maven/org.webjars/swagger-ui@5.36.0')]),
                dict(packages=[dict(id='pkg:javascript/DOMPurify@3.4.17')]),
                dict(sha256='12aa334cf5b1d5e97820be2135b3d13e6cfebf79ead63697d599474d93c25a7d'),
                dict(sha256='b164c5a22535e40dae08c00271674a67e437ec195098c55fcedf8ffac7ac3c88'),
                dict(sha256='db5966c52032af9bcac817121cc5e25889c1fa5ea31125e51b490efb9a9f72cf')]:
            with self.subTest(field=field), self.assertRaisesRegex(ValueError, 'DOMPurify'):
                self.verify([dict(fileName='renamed', **field)])
        self.verify([dict(fileName='clean.js', packages=[dict(id='pkg:javascript/DOMPurify@3.5.1')])])
