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
    def test_mongodb_sync_and_reactive_drivers_use_one_compatible_family(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        starters = {dep.findtext("{*}artifactId") for dep in pom.findall("./{*}dependencies/{*}dependency")
                    if dep.findtext("{*}groupId") == "org.springframework.boot"}
        self.assertIn("spring-boot-starter-data-mongodb", starters)
        self.assertIn("spring-boot-starter-data-mongodb-reactive", starters)
        samples = ET.parse(SAMPLES / "pom.xml")
        managed = samples.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        # The sample uses TransportSettings and must keep the two clients on the same patched driver.
        drivers = [dep for dep in managed if dep.findtext("{*}groupId") == "org.mongodb"]
        expected = {"bson", "bson-record-codec", "mongodb-driver-core", "mongodb-driver-sync",
                    "mongodb-driver-reactivestreams"}
        self.assertEqual(len(expected), len(drivers))
        self.assertEqual(expected, {dep.findtext("{*}artifactId") for dep in drivers})
        self.assertEqual({"${sample.mongodb-driver.version}"}, {dep.findtext("{*}version") for dep in drivers})
        release = version(samples.findtext("./{*}properties/{*}sample.mongodb-driver.version"))
        self.assertGreaterEqual(release, (5, 13, 0))
        self.assertEqual((5, 13, 0), release)
        self.assertIsNone(pom.find("./{*}properties/{*}sample.mongodb-driver.version"))
        for dep in pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency"):
            self.assertNotEqual("org.mongodb", dep.findtext("{*}groupId"))

    def test_r2dbc_and_mongodb_share_a_compatible_spring_data_train(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        managed = pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        data = [dep for dep in managed if dep.findtext("{*}groupId") == "org.springframework.data"]
        self.assertEqual(1, len(data))
        self.assertEqual("spring-data-bom", data[0].findtext("{*}artifactId"))
        self.assertEqual("pom", data[0].findtext("{*}type"))
        self.assertEqual("import", data[0].findtext("{*}scope"))
        release = version(data[0].findtext("{*}version"))
        self.assertEqual((2023, 1), release[:2])
        self.assertGreaterEqual(release[2], 12)
