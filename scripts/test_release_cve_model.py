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

    def test_release_includes_extension_and_sample_parents(self):
        root = Path(__file__).resolve().parents[1]
        model = ET.parse(root / "pom.xml")
        self.assertEqual("true", model.findtext("{*}properties/{*}ddd4j.cve.skip"))
        profile, = [p for p in model.findall("{*}profiles/{*}profile")
                    if p.findtext("{*}id") == "ddd4j-release-cve"]
        self.assertEqual("false", profile.findtext("{*}properties/{*}ddd4j.cve.skip"))
        for module in ("ddd4j-boot-extensions", "ddd4j-boot-parent"):
            parent = ET.parse(root / module / "pom.xml")
            self.assertIsNone(parent.find(".//{*}nvdApiKey"))
            config, = [plugin.find("{*}configuration") for plugin in parent.findall(
                "{*}build/{*}pluginManagement/{*}plugins/{*}plugin")
                if plugin.findtext("{*}artifactId") == "dependency-check-maven"]
            self.assertEqual("${ddd4j.cve.skip}", config.findtext("{*}skip"))
            self.assertEqual("NVD_API_KEY", config.findtext("{*}nvdApiKeyEnvironmentVariable"))

    def test_async_tls_client_and_matching_core_are_patched(self):
        # CVE-2026-71290 affects the async transport even when tests use classic HTTP.
        root = Path(__file__).resolve().parents[1]
        bom = ET.parse(root / "ddd4j-boot-dependencies/pom.xml")
        versions = {(dep.findtext("{*}groupId"), dep.findtext("{*}artifactId")):
                    tuple(map(int, dep.findtext("{*}version").split(".")))
                    for dep in bom.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
                    if dep.findtext("{*}artifactId") in {"httpclient5", "httpcore5", "httpcore5-h2"}}
        client = versions[("org.apache.httpcomponents.client5", "httpclient5")]
        core = versions[("org.apache.httpcomponents.core5", "httpcore5")]
        self.assertGreaterEqual(client, (5, 6, 4))
        self.assertGreaterEqual(core, (5, 4, 4))
        self.assertEqual(core, versions[("org.apache.httpcomponents.core5", "httpcore5-h2")])
