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

    def test_java8_pulsar_consumers_use_the_shared_bouncy_castle_provider(self):
        root = Path(__file__).resolve().parents[1] / 'ddd4j-boot-mq'
        legacy = {('org.bouncycastle', name + '-jdk15on')
                  for name in ('bcprov', 'bcprov-ext', 'bcpkix', 'bcutil')}
        legacy.add(('org.apache.pulsar', 'bouncy-castle-bc'))
        for broker in ('pulsar', 'tdmq'):
            with self.subTest(broker=broker):
                pom = ET.parse(root / ('ddd4j-boot-mq-' + broker) / 'pom.xml')
                clients = [dep for dep in pom.findall('{*}dependencies/{*}dependency')
                           if dep.findtext('{*}groupId') == 'io.ddd4j'
                           and dep.findtext('{*}artifactId') == 'ddd4j-mq-' + broker]
                self.assertEqual(1, len(clients))
                self.assertEqual('compile', clients[0].findtext('{*}scope', 'compile'))
                excluded = {(d.findtext('{*}groupId'), d.findtext('{*}artifactId'))
                            for d in clients[0].findall('{*}exclusions/{*}exclusion')}
                self.assertFalse(legacy - excluded, legacy - excluded)
