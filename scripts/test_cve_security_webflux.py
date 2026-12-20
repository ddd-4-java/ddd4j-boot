"""Keep the R2DBC WebFlux application on a single Spring Security family."""

from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]
SAMPLE = ROOT / "ddd4j-boot-samples/ddd4j-boot-sample-starter-r2dbc-webflux"


class SecurityWebFluxTest(unittest.TestCase):
    def test_sample_imports_one_security_bom_without_replacing_the_starter(self):
        pom = ET.parse(SAMPLE / "pom.xml")
        direct = {(dep.findtext("{*}groupId"), dep.findtext("{*}artifactId"))
                  for dep in pom.findall("./{*}dependencies/{*}dependency")}
        self.assertIn(("org.springframework.boot", "spring-boot-starter-security"), direct)
        managed = [dep for dep in pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
                   if dep.findtext("{*}groupId") == "org.springframework.security"]
        self.assertEqual(1, len(managed))
        bom = managed[0]
        self.assertEqual("spring-security-bom", bom.findtext("{*}artifactId"))
        self.assertEqual("pom", bom.findtext("{*}type"))
        self.assertEqual("import", bom.findtext("{*}scope"))
        self.assertEqual("${spring-security.version}", bom.findtext("{*}version"))
