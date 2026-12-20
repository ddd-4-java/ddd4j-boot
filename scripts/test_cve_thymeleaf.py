import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


class SampleThymeleafTest(unittest.TestCase):
    def test_core_uses_the_same_maintenance_line_as_thymeleaf_spring5(self):
        pom = ET.parse(Path(__file__).resolve().parents[1] / "ddd4j-boot-samples/pom.xml")
        dependencies = pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
        self.assertEqual(["${thymeleaf.version}"],
                         [item.findtext("{*}version") for item in dependencies
                          if item.findtext("{*}groupId") == "org.thymeleaf"
                          and item.findtext("{*}artifactId") == "thymeleaf"])
