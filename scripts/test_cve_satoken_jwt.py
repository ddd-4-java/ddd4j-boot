import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


class SaTokenJwtTest(unittest.TestCase):
    def test_sa_token_jwt_follows_the_ddd4j_hutool_family(self):
        pom = ET.parse(Path(__file__).resolve().parents[1] / "ddd4j-boot-dependencies/pom.xml")
        dependencies = pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
        self.assertIsNone(pom.find("{*}properties/{*}hutool.version"))
        self.assertEqual(["${hutool.version}"],
                         [item.findtext("{*}version") for item in dependencies
                          if item.findtext("{*}groupId") == "cn.hutool"
                          and item.findtext("{*}artifactId") == "hutool-jwt"])
