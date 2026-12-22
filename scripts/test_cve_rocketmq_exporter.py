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

    def test_java8_clients_route_logs_through_one_provider(self):
        root = Path(__file__).resolve().parents[1]
        module = root / "ddd4j-boot-mq/ddd4j-boot-mq-rocketmq"
        samples = [root / "ddd4j-boot-samples" / f"ddd4j-boot-sample-starter-{pool}-{broker}"
                   for pool in ("druid", "hikaricp") for broker in ("kafka", "rocketmq")]
        for path in [module, *samples]:
            with self.subTest(module=path.name):
                deps = ET.parse(path / "pom.xml").findall("{*}dependencies/{*}dependency")
                artifacts = {dep.findtext("{*}artifactId"): dep for dep in deps}
                client = "ddd4j-mq-rocketmq" if path == module else "rocketmq-spring-boot-starter"
                excluded = {(item.findtext("{*}groupId"), item.findtext("{*}artifactId"))
                            for item in artifacts[client].findall("{*}exclusions/{*}exclusion")}
                self.assertIn(("io.github.aliyunmq", "rocketmq-logback-classic"), excluded)
                self.assertNotIn("rocketmq-logback-classic", artifacts)
                self.assertNotIn("rocketmq-slf4j-api-bridge", artifacts)
                if path == module:
                    api = artifacts["rocketmq-slf4j-api"]
                    self.assertEqual("io.github.aliyunmq", api.findtext("{*}groupId"))
                    self.assertEqual("1.0.1", api.findtext("{*}version"))
                else:
                    bridge = artifacts["ddd4j-boot-mq-rocketmq"]
                    self.assertEqual("io.ddd4j.boot", bridge.findtext("{*}groupId"))
                    self.assertEqual("runtime", bridge.findtext("{*}scope"))
