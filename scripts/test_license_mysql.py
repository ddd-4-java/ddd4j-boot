"""A working JDBC service and an unverified license must still block release."""
import hashlib
import importlib.util
import io
from pathlib import Path
import tempfile
import unittest
import zipfile


SPEC = importlib.util.spec_from_file_location('policy', Path(__file__).with_name('check-license-policy.py'))
POLICY = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(POLICY)


class ConnectorEvidenceTest(unittest.TestCase):
    def test_replaced_notice_on_complete_driver_is_not_verified(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            coordinate = 'com.mysql:mysql-connector-j:26.10.0'
            pom = POLICY.coordinate_path(root, coordinate, 'pom')
            pom.parent.mkdir(parents=True)
            pom.write_text('<project><groupId>com.mysql</groupId><artifactId>mysql-connector-j</artifactId>'
                           '<version>26.10.0</version></project>')
            with zipfile.ZipFile(POLICY.coordinate_path(root, coordinate, 'jar'), 'w') as archive:
                archive.writestr('META-INF/services/java.sql.Driver', b'com.mysql.cj.jdbc.Driver')
                archive.writestr('com/mysql/cj/jdbc/Driver.class', b'implementation')
                archive.writestr('com/mysql/cj/jdbc/MysqlDataSource.class', b'implementation')
                archive.writestr('LICENSE', b'replaced')
            record = POLICY.runtime_artifact(root, coordinate)
            self.assertEqual('com.mysql.cj.jdbc.Driver', record['provider'])
            self.assertEqual(hashlib.sha256(b'replaced').hexdigest(), record['license_sha256'])
            self.assertEqual('unverified Connector/J license digest', record['connector_error'])

    def test_reject_oversized_notice_before_decompression(self):
        data = io.BytesIO()
        with zipfile.ZipFile(data, 'w', zipfile.ZIP_DEFLATED) as archive:
            archive.writestr('META-INF/services/java.sql.Driver', b'com.mysql.cj.jdbc.Driver')
            archive.writestr('com/mysql/cj/jdbc/Driver.class', b'implementation')
            archive.writestr('com/mysql/cj/jdbc/MysqlDataSource.class', b'implementation')
            archive.writestr('LICENSE', b'0' * (1024 * 1024 + 1))
        with self.assertRaises(ValueError):
            POLICY.connector_evidence(data.getvalue())

    def test_verified_gpl_is_not_a_license_selection(self):
        self.assertTrue(POLICY.FORBIDDEN.search('The GNU General Public License, v2 with Universal FOSS Exception'))
