"""Keep the Java EE 8 APIs on their javax package lines and in the caller's scope."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]


def ga(dep):
    return dep.findtext("{*}groupId") + ":" + dep.findtext("{*}artifactId")


class Java8DependencyTest(unittest.TestCase):
    def assert_replaced(self, module, parent, excluded, required, scope="compile"):
        project = ET.parse(ROOT / module / "pom.xml")
        deps = {ga(d): d for d in project.findall("{*}dependencies/{*}dependency")}
        removed = {ga(d) for d in deps[parent].findall("{*}exclusions/{*}exclusion")}
        self.assertTrue(set(excluded) <= removed, (module, set(excluded) - removed))
        for key, version in required.items():
            self.assertEqual(scope, deps[key].findtext("{*}scope", "compile"), key)
            self.assertEqual(version, deps[key].findtext("{*}version"), key)

    def test_hibernate_apis_keep_the_original_scope(self):
        for module in ("ddd4j-boot-core", "ddd4j-boot-data/ddd4j-boot-data-jpa",
                       "ddd4j-boot-mq/ddd4j-boot-mq-core",
                       "ddd4j-boot-samples/ddd4j-boot-sample-infrastructure-jpa"):
            with self.subTest(module=module):
                self.assert_replaced(
                    module, "org.hibernate:hibernate-core",
                    ["javax.activation:javax.activation-api", "javax.xml.bind:jaxb-api",
                     "org.jboss.spec.javax.transaction:jboss-transaction-api_1.2_spec"],
                    {"jakarta.transaction:jakarta.transaction-api": "1.3.3",
                     "jakarta.xml.bind:jakarta.xml.bind-api": "2.3.3",
                     "jakarta.activation:jakarta.activation-api": "1.2.2"},
                    "compile" if module.endswith("infrastructure-jpa") else "test")

    def test_both_pulsar_consumers_keep_the_activation_provider(self):
        for broker in ("pulsar", "tdmq"):
            self.assert_replaced("ddd4j-boot-mq/ddd4j-boot-mq-" + broker,
                                 "io.ddd4j:ddd4j-mq-" + broker,
                                 ["com.sun.activation:javax.activation"],
                                 {"com.sun.activation:jakarta.activation": "1.2.2"})

    def test_samples_keep_connector_and_binding_implementations(self):
        self.assert_replaced("ddd4j-boot-samples/ddd4j-boot-sample-infrastructure-panache",
                             "io.ddd4j:ddd4j-data-panache",
                             ["org.jboss.spec.javax.resource:jboss-connector-api_1.7_spec"],
                             {"jakarta.resource:jakarta.resource-api": "1.7.4"})
        self.assert_replaced("ddd4j-boot-samples/ddd4j-boot-sample-starter-druid-rocketmq",
                             "org.dromara.sms4j:sms4j-spring-boot-starter",
                             ["com.sun.xml.bind:jaxb-impl", "com.sun.xml.bind:jaxb-core"],
                             {"org.glassfish.jaxb:jaxb-runtime": None})
