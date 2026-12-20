import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


class NettyReleaseTest(unittest.TestCase):
    def test_netty_41_security_bom_is_scoped_to_the_starter_parent(self):
        root = Path(__file__).resolve().parents[1]
        pom = ET.parse(root / "ddd4j-boot-parent/pom.xml")
        imports = [dep for dep in pom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
                   if dep.findtext("{*}type") == "pom" and dep.findtext("{*}scope") == "import"]
        names = [(dep.findtext("{*}groupId"), dep.findtext("{*}artifactId")) for dep in imports]
        netty = ("io.netty", "netty-bom")
        self.assertEqual(1, names.count(netty))
        self.assertLess(names.index(netty), names.index(("io.ddd4j.boot", "ddd4j-boot-bom")))
        version = imports[names.index(netty)].findtext("{*}version")
        self.assertRegex(version, r"^4[.]1[.][0-9]+[.]Final$")
        self.assertGreaterEqual(int(version.split(".")[2]), 142)
        # Netty 4.2 remains managed by the platform for the other modules.
        for path in ("pom.xml", "ddd4j-boot-dependencies/pom.xml"):
            for dep in ET.parse(root / path).findall("{*}dependencyManagement/{*}dependencies/{*}dependency"):
                if (dep.findtext("{*}groupId"), dep.findtext("{*}artifactId")) == netty:
                    self.assertFalse(dep.findtext("{*}version", "").startswith("4.1."), path)
