"""检查实际用于全仓扫描的 Maven 插件配置。"""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


class ReleaseCveModelTests(unittest.TestCase):
    def test_scan_overrides_inherited_skip_and_uses_environment_variable(self):
        pom = ET.parse(Path(__file__).resolve().parents[1] / "pom.xml")
        profiles = [p for p in pom.findall("{*}profiles/{*}profile")
                    if p.findtext("{*}id") == "ddd4j-release-cve"]
        self.assertEqual(1, len(profiles))
        plugin = profiles[0].find("{*}build/{*}plugins/{*}plugin")
        self.assertEqual("org.owasp", plugin.findtext("{*}groupId"))
        self.assertEqual("dependency-check-maven", plugin.findtext("{*}artifactId"))
        self.assertEqual("13.1.0", plugin.findtext("{*}version"))
        config = plugin.find("{*}configuration")
        self.assertEqual("override", config.get("combine.self"))
        self.assertEqual("false", config.findtext("{*}skip"))
        self.assertEqual("7", config.findtext("{*}failBuildOnCVSS"))
        self.assertIsNone(config.find("{*}nvdApiKey"))
        self.assertEqual("NVD_API_KEY", config.findtext("{*}nvdApiKeyEnvironmentVariable"))
