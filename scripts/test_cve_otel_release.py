"""Guard both the platform SDK and the four RocketMQ ACL sample class paths."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
PIN = "${spring-boot-opentelemetry.version}"


def managed(pom):
    return [item for item in pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
            if item.findtext("{*}groupId") == "io.opentelemetry"]


class OpenTelemetryReleaseTest(unittest.TestCase):
    def test_sdk_exporters_and_incubator_share_one_release(self):
        platform = ET.parse(ROOT / "ddd4j-boot-dependencies/pom.xml")
        version = platform.findtext("{*}properties/{*}spring-boot-opentelemetry.version")
        self.assertRegex(version, r"^1[.][0-9]+[.][0-9]+$")
        self.assertGreaterEqual(tuple(map(int, version.split("."))), (1, 67, 0))
        pins = {dep.findtext("{*}artifactId"): dep.findtext("{*}version") for dep in managed(platform)}
        for artifact in ("bom", "api", "sdk", "exporter-otlp"):
            self.assertEqual(PIN, pins["opentelemetry-" + artifact])
        for artifact in ("api-incubator", "exporter-prometheus"):
            self.assertEqual(PIN + "-alpha", pins["opentelemetry-" + artifact])

    def test_samples_import_the_same_bom_without_adding_runtime_dependencies(self):
        directory = ROOT / "ddd4j-boot-samples"
        samples = ET.parse(directory / "pom.xml")
        imports = [(dep.findtext("{*}artifactId"), dep.findtext("{*}version"),
                    dep.findtext("{*}type"), dep.findtext("{*}scope")) for dep in managed(samples)]
        self.assertEqual([("opentelemetry-bom", PIN, "pom", "import")], imports)
        self.assertFalse(any(dep.findtext("{*}groupId") == "io.opentelemetry"
                             for dep in samples.findall("{*}dependencies/{*}dependency")))
        for pool in ("druid", "hikaricp"):
            for adapter in ("kafka", "rocketmq"):
                name = f"ddd4j-boot-sample-starter-{pool}-{adapter}"
                app = ET.parse(directory / name / "pom.xml")
                self.assertEqual("ddd4j-boot-samples", app.findtext("{*}parent/{*}artifactId"), name)
                self.assertEqual([], managed(app), name)
                self.assertIsNone(app.findtext("{*}properties/{*}spring-boot-opentelemetry.version"), name)
