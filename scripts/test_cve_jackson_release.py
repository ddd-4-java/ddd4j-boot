"""Keep the starter samples on one supported Jackson 2 line."""
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


class JacksonReleaseTest(unittest.TestCase):
    def test_jackson_2_bom_covers_the_starter_parent(self):
        root = Path(__file__).resolve().parents[1]
        pom = ET.parse(root / "ddd4j-boot-parent/pom.xml")
        imports = [dep for dep in pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
                   if dep.findtext("{*}type") == "pom" and dep.findtext("{*}scope") == "import"]
        names = [(dep.findtext("{*}groupId"), dep.findtext("{*}artifactId")) for dep in imports]
        jackson = ("com.fasterxml.jackson", "jackson-bom")
        self.assertEqual(1, names.count(jackson))
        self.assertLess(names.index(jackson), names.index(("io.ddd4j.boot", "ddd4j-boot-bom")))
        version = imports[names.index(jackson)].findtext("{*}version")
        self.assertRegex(version, r"^2[.][0-9]+[.][0-9]+$")
        self.assertGreaterEqual(tuple(map(int, version.split("."))), (2, 23, 0))
        # Direct Databind and Core pins, where present, must agree with the other modules.
        platform = ET.parse(root / "ddd4j-boot-dependencies/pom.xml")
        pin = platform.findtext("{*}properties/{*}jackson-bom.version")
        if pin:
            self.assertEqual(pin, version)
