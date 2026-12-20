"""Keep both Java 8 adapters on the unshaded client and the shared providers."""

import unittest
import xml.etree.ElementTree as ET
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1] / "ddd4j-boot-mq"


def coordinate(node):
    return node.findtext("{*}groupId") + ":" + node.findtext("{*}artifactId")


def exclusions(node):
    return {coordinate(item) for item in node.findall("{*}exclusions/{*}exclusion")}


class PulsarClientTest(unittest.TestCase):
    def test_both_adapters_use_the_same_unshaded_runtime(self):
        for broker in ("pulsar", "tdmq"):
            with self.subTest(broker=broker):
                project = ET.parse(ROOT / ("ddd4j-boot-mq-" + broker) / "pom.xml")
                dependencies = {coordinate(node): node for node in
                                project.findall("{*}dependencies/{*}dependency")}
                shaded = "org.apache.pulsar:pulsar-client"
                self.assertNotIn(shaded, dependencies)
                self.assertIn(shaded, exclusions(dependencies["io.ddd4j:ddd4j-mq-" + broker]))
                self.assertEqual("2.10.6", project.findtext("{*}properties/{*}pulsar.client.version"))
                for artifact in ("pulsar-client-original", "pulsar-client-messagecrypto-bc"):
                    client = dependencies["org.apache.pulsar:" + artifact]
                    self.assertEqual("${pulsar.client.version}", client.findtext("{*}version"))
                    self.assertEqual("compile", client.findtext("{*}scope", "compile"))
                    self.assertEqual("false", client.findtext("{*}optional", "false"))

    def test_original_client_keeps_compatible_licensed_dependencies(self):
        for broker in ("pulsar", "tdmq"):
            with self.subTest(broker=broker):
                project = ET.parse(ROOT / ("ddd4j-boot-mq-" + broker) / "pom.xml")
                dependencies = {coordinate(node): node for node in
                                project.findall("{*}dependencies/{*}dependency")}
                original = "org.apache.pulsar:pulsar-client-original"
                self.assertIn(original, dependencies)
                blocked = {"org.apache.pulsar:bouncy-castle-bc", "net.jcip:jcip-annotations",
                           "com.sun.activation:javax.activation", "commons-configuration:commons-configuration"}
                blocked.update("org.bouncycastle:" + name + "-jdk15on"
                               for name in ("bcprov", "bcprov-ext", "bcpkix", "bcutil"))
                self.assertFalse(blocked - exclusions(dependencies[original]))
                self.assertEqual("2.6", dependencies["commons-lang:commons-lang"].findtext("{*}version"))
                self.assertEqual("1.0-1", dependencies["com.github.stephenc.jcip:jcip-annotations"]
                                 .findtext("{*}version"))
                managed = {coordinate(node): node.findtext("{*}version") for node in project.findall(
                    "{*}dependencyManagement/{*}dependencies/{*}dependency")}
                self.assertEqual("2.0.3", managed.get("io.airlift:aircompressor"))
                self.assertEqual("1.11.4", managed.get("org.apache.avro:avro-protobuf"))
