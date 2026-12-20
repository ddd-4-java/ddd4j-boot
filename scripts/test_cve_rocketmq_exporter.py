from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


class RocketMqExporterTest(unittest.TestCase):
    def test_rocketmq_samples_use_the_sdk_release_for_both_exporters(self):
        root = Path(__file__).resolve().parents[1]
        samples = root / "ddd4j-boot-samples"
        expected = "${rocketmq-otel.version}"
        module = root / "ddd4j-boot-mq/ddd4j-boot-mq-rocketmq/pom.xml"
        found = set()
        for path in [module, *samples.glob("ddd4j-boot-sample-starter-*/pom.xml")]:
            project = ET.parse(path)
            dependencies = project.findall("{*}dependencies/{*}dependency")
            if path != module and not any(
                    dep.findtext("{*}groupId") == "org.apache.rocketmq" and
                    dep.findtext("{*}artifactId") == "rocketmq-spring-boot-starter" for dep in dependencies):
                continue
            with self.subTest(sample=path.parent.name):
                found.add(path.parent.name)
                managed = project.findall("{*}dependencyManagement/{*}dependencies/{*}dependency")
                otel = [dep for dep in managed if dep.findtext("{*}groupId") == "io.opentelemetry"]
                versions = [dep.findtext("{*}version") for dep in otel
                            if dep.findtext("{*}artifactId") == "opentelemetry-exporter-prometheus"]
                self.assertEqual([expected + "-alpha"], versions)
                imports = [(dep.findtext("{*}version"), dep.findtext("{*}type"), dep.findtext("{*}scope"))
                           for dep in otel if dep.findtext("{*}artifactId") == "opentelemetry-bom"]
                self.assertEqual([(expected, "pom", "import")], imports)
                self.assertEqual("1.67.0", project.findtext("{*}properties/{*}rocketmq-otel.version"))
                okio = [dep.findtext("{*}version") for dep in managed
                        if dep.findtext("{*}groupId") == "com.squareup.okio"
                        and dep.findtext("{*}artifactId") == "okio-jvm"]
                self.assertEqual(["3.18.1"], okio)
        self.assertTrue({f"ddd4j-boot-sample-starter-{pool}-{broker}"
                         for pool in ("druid", "hikaricp")
                         for broker in ("kafka", "rocketmq")}.issubset(found))
