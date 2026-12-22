"""Run against the real reactor, then challenge scope, contents and evidence separately."""
from pathlib import Path
import tempfile
import unittest
import zipfile

import distribution_license as audit


class DistributionTest(unittest.TestCase):
    def test_production_scope_and_unknown_hosts_are_not_exempt(self):
        for scope in ("compile", "runtime", "optional", "provided", "system", ""):
            with self.assertRaises(ValueError):
                audit.classify("ddd4j-boot-data-mybatis", "com.mysql:mysql-connector-j", scope)
        with self.assertRaises(ValueError):
            audit.classify("ddd4j-boot-sample-webmvc", "com.alibaba.cola:cola-component-dto", "test")
        with self.assertRaises(ValueError):
            audit.classify("ddd4j-boot-core", "com.mysql:mysql-connector-j", "test")
        self.assertEqual("test", audit.classify("ddd4j-boot-data-mybatis", "com.mysql:mysql-connector-j", "test"))

    def test_packaging_real_files(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "framework.jar"
            for name in ("com/alibaba/cola/dto/Response.class", "BOOT-INF/classes/com/mysql/cj/jdbc/Driver.class",
                         "WEB-INF/lib/renamed.jar", "META-INF/maven/com.mysql/mysql-connector-j/pom.xml"):
                with zipfile.ZipFile(path, "w") as jar:
                    jar.writestr(name, b"implementation")
                with self.assertRaises(ValueError):
                    audit.inspect_archive(path)

    def test_reactor_contract(self):
        root = Path(__file__).resolve().parents[1]
        audit.verify_owners(root)
