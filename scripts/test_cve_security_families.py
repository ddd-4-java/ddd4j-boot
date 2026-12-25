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

    def test_mqtt_stream_and_core_follow_the_upstream_adapter_version(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-druid-mqtt-client1/pom.xml")
        direct = {dep.findtext("{*}artifactId"): dep.findtext("{*}version")
                  for dep in pom.findall("./{*}dependencies/{*}dependency")
                  if dep.findtext("{*}groupId") == "org.springframework.integration"}
        managed = {dep.findtext("{*}artifactId"): dep.findtext("{*}version")
                   for dep in pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
                   if dep.findtext("{*}groupId") == "org.springframework.integration"}
        # MQTT inherits the DDD4J 2.0.x release. Core and Stream must not fall back
        # to an older Boot release affected by CVE-2026-40987.
        self.assertIsNone(pom.find("./{*}properties/{*}spring-integration.version"))
        self.assertNotIn("spring-integration-mqtt", managed)
        for artifact in ("spring-integration-stream", "spring-integration-mqtt"):
            self.assertIn(artifact, direct)
            self.assertIsNone(direct[artifact])
        for artifact in ("spring-integration-core", "spring-integration-stream"):
            with self.subTest(artifact=artifact):
                self.assertEqual("${spring-integration.version}", managed.get(artifact))

    def test_r2dbc_and_mongodb_share_a_compatible_spring_data_train(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        managed = pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        data = [dep for dep in managed if dep.findtext("{*}groupId") == "org.springframework.data"]
        self.assertEqual(1, len(data))
        self.assertEqual("spring-data-bom", data[0].findtext("{*}artifactId"))
        self.assertEqual("pom", data[0].findtext("{*}type"))
        self.assertEqual("import", data[0].findtext("{*}scope"))
        release = version(data[0].findtext("{*}version"))
        self.assertEqual((2025, 0), release[:2])
        self.assertGreaterEqual(release[2], 13)
