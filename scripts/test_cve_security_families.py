"""Check the sample applications' local security overrides on both Maven model versions."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
SAMPLES = ROOT / "ddd4j-boot-samples"


def version(value):
    """Only a complete stable release is suitable for the sample runtime."""
    major, minor, patch = value.split(".")
    return int(major), int(minor), int(patch)


class SampleDependencySecurityTests(unittest.TestCase):
    def test_mongodb_sync_and_reactive_drivers_use_one_patched_family(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        starters = {dep.findtext("{*}artifactId") for dep in pom.findall("./{*}dependencies/{*}dependency")
                    if dep.findtext("{*}groupId") == "org.springframework.boot"}
        self.assertIn("spring-boot-starter-data-mongodb", starters)
        self.assertIn("spring-boot-starter-data-mongodb-reactive", starters)
        samples = ET.parse(SAMPLES / "pom.xml")
        managed = samples.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        boms = [dep for dep in managed if dep.findtext("{*}groupId") == "org.mongodb"
                and dep.findtext("{*}artifactId") == "mongodb-driver-bom"]
        self.assertEqual(1, len(boms))
        self.assertEqual("pom", boms[0].findtext("{*}type"))
        self.assertEqual("import", boms[0].findtext("{*}scope"))
        release = version(boms[0].findtext("{*}version"))
        self.assertGreaterEqual(release, (5, 16, 0))
        self.assertEqual(5, release[0])

    def test_mqtt_matches_boot_integration_line_with_security_fixes(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-druid-mqtt-client1/pom.xml")
        integration = {dep.findtext("{*}artifactId"): dep.findtext("{*}version")
                       for dep in pom.findall("./{*}dependencies/{*}dependency")
                       if dep.findtext("{*}groupId") == "org.springframework.integration"}
        self.assertIn("spring-integration-stream", integration)
        self.assertIsNone(integration["spring-integration-stream"])
        mqtt = integration.get("spring-integration-mqtt")
        self.assertIsNotNone(mqtt)
        boot = ET.parse(ROOT / "pom.xml").findtext("./{*}properties/{*}spring-boot.version")
        # CVE-2026-47864, CVE-2026-59324 and CVE-2026-59307.
        minimum = {(4, 0): (7, 0, 6), (4, 1): (7, 1, 1), (4, 2): (7, 2, 0)}
        floor = minimum[version(boot)[:2]]
        self.assertEqual(floor[:2], version(mqtt)[:2])
        self.assertGreaterEqual(version(mqtt), floor)
