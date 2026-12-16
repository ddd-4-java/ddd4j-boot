"""Spring Boot 3.x 示例基线的报告与打包回归。"""
import os
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET
from zipfile import ZipFile

from verify_catalog_baseline import verify_module


class CatalogBaselineTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.module = Path(work.name) / "ddd4j-boot-sample-catalog-webflux"
        reports = self.module / "target/surefire-reports"
        reports.mkdir(parents=True)
        name = "io.ddd4j.boot.sample.reactive.ReactiveCatalogTest"
        self.report = reports / ("TEST-" + name + ".xml")
        self.suite = ET.Element("testsuite", name=name, tests="2", skipped="0", failures="0", errors="0")
        for method in ("servesOrdersOnReactiveThreadsAndPublishesOnlyOnce",
                       "cancellationRollsBackBothRowsAndReleasesConnection"):
            ET.SubElement(self.suite, "testcase", classname=name, name=method)
        self.version = "2.0.x.test-SNAPSHOT"
        self.deps = []
        for artifact in ("app", "client", "domain", "adapter-http", "bootstrap",
                         "infrastructure-common", "infrastructure-r2dbc"):
            jar = self.module / ("ddd4j-sample-" + artifact + "-" + self.version + ".jar")
            jar.write_bytes(artifact.encode())
            self.deps.append(jar)
        props = ET.SubElement(self.suite, "properties")
        ET.SubElement(props, "property", name="surefire.test.class.path",
                      value=os.pathsep.join(map(str, self.deps)))
        self.package(self.deps)

    def package(self, libs):
        with ZipFile(self.module / "target" / (self.module.name + ".jar"), "w") as jar:
            for dep in libs:
                jar.write(dep, "BOOT-INF/lib/" + dep.name)

    def verify(self):
        ET.ElementTree(self.suite).write(self.report)
        verify_module(self.module, self.version)

    def test_matching_reports_and_runtime_jars(self):
        self.verify()

    def test_skipped_case_even_if_suite_counts_are_zero(self):
        ET.SubElement(self.suite.find("testcase"), "skipped")
        with self.assertRaises(ValueError):
            self.verify()

    def test_duplicate_does_not_replace_missing_case(self):
        first, second = self.suite.findall("testcase")
        second.set("name", first.get("name"))
        with self.assertRaises(ValueError):
            self.verify()

    def test_same_snapshot_version_with_changed_content(self):
        self.deps[0].write_bytes(b"updated")
        with self.assertRaises(ValueError):
            self.verify()

    def test_missing_runtime_library(self):
        self.package(self.deps[:-1])
        with self.assertRaises(ValueError):
            self.verify()

    def test_extra_stale_version(self):
        extra = self.module / "ddd4j-sample-app-old.jar"
        extra.write_bytes(b"obsolete")
        self.package(self.deps + [extra])
        with self.assertRaises(ValueError):
            self.verify()
