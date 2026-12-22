"""Check the sample applications' local security overrides on both Maven model versions."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
SAMPLES = ROOT / "ddd4j-boot-samples"


class SampleDependencySecurityTests(unittest.TestCase):
    def test_mongodb_sync_and_reactive_drivers_use_one_driver_5_release(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        starters = {dep.findtext("{*}artifactId") for dep in pom.findall("./{*}dependencies/{*}dependency")
                    if dep.findtext("{*}groupId") == "org.springframework.boot"}
        self.assertIn("spring-boot-starter-data-mongodb", starters)
        self.assertIn("spring-boot-starter-data-mongodb-reactive", starters)
        self.assertEqual("5.13.0", pom.findtext("./{*}properties/{*}sample.mongodb-driver.version"))
        managed = pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        for artifact in ("bson", "bson-record-codec", "mongodb-driver-core",
                         "mongodb-driver-sync", "mongodb-driver-reactivestreams"):
            with self.subTest(artifact=artifact):
                self.assertEqual(["${sample.mongodb-driver.version}"],
                                 [dep.findtext("{*}version") for dep in managed
                                  if dep.findtext("{*}groupId") == "org.mongodb"
                                  and dep.findtext("{*}artifactId") == artifact])

    def test_webflux_reactor_supports_mongo_streams_and_http_requests(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        managed = pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        core = [dep.findtext("{*}version") for dep in managed
                if dep.findtext("{*}groupId") == "io.projectreactor"
                and dep.findtext("{*}artifactId") == "reactor-core"]
        self.assertEqual(["3.4.41"], core)
        self.assertEqual("1.0.48", pom.findtext("./{*}properties/{*}reactor-netty.version"))

    def test_webflux_imports_one_compatible_spring_data_family(self):
        pom = ET.parse(SAMPLES / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        managed = pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
        data = [dep for dep in managed if dep.findtext("{*}groupId") == "org.springframework.data"]
        self.assertEqual(1, len(data))
        self.assertEqual("spring-data-bom", data[0].findtext("{*}artifactId"))
        self.assertEqual("2021.2.18", data[0].findtext("{*}version"))
        self.assertEqual("pom", data[0].findtext("{*}type"))
        self.assertEqual("import", data[0].findtext("{*}scope"))
        lettuce = [dep.findtext("{*}version") for dep in managed
                   if dep.findtext("{*}groupId") == "io.lettuce"
                   and dep.findtext("{*}artifactId") == "lettuce-core"]
        self.assertEqual(["6.1.10.RELEASE"], lettuce)
