"""Negative cases for product identity and COLA runtime license evidence."""
import hashlib
import importlib.util
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

import cve_identity as ci


class ProductTests(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name).resolve()

    def test_avro_requires_both_products_and_hamba_go_advisory(self):
        pkg = 'pkg:maven/org.apache.avro/avro-protobuf@1.11.4'
        cpe = 'cpe:2.3:a:avro_project:avro:1.11.4:*:*:*:*:*:*:*'
        rule = dict(package=pkg, container=pkg, cve='CVE-2023-37475', cpe=cpe,
                    implementations='org.apache.avro:avro@1.11.4', entry='-')
        url = 'https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45'
        finding = dict(name=rule['cve'], source='NVD', references=[dict(url=url)])
        ids = [cpe, 'cpe:2.3:a:protobuf:protobuf:1.11.4:*:*:*:*:*:*:*']
        target = 'cpe:2.3:a:avro_project:avro:*:*:*:*:*:go:*:*'
        self.assertTrue(ci.avro_pair(rule, finding, target, ids))
        self.assertFalse(ci.avro_pair(rule, finding, target.replace(':go:', ':java:'), ids))
        self.assertFalse(ci.avro_pair(rule, dict(finding, source='other'), target, ids))
        self.assertFalse(ci.avro_pair(dict(rule, implementations=''), finding, target, ids))
        self.assertFalse(ci.avro_pair(rule, dict(finding, references=[]), target, ids))
        self.assertFalse(ci.avro_pair(rule, finding, target, ids + [cpe]))

    def test_relocated_product_class_or_extra_implementation_is_not_an_adapter(self):
        jar = self.root / 'dubbo.jar'
        with zipfile.ZipFile(jar, 'w') as z:
            z.writestr('shadow/org/apache/zookeeper/ZooKeeper.class', b'implementation')
        self.assertFalse(ci.adapter_only(jar, set()))
        with zipfile.ZipFile(jar, 'w') as z:
            z.writestr('org/apache/dubbo/registry/zookeeper/Adapter.class', b'code')
        self.assertTrue(ci.adapter_only(jar, set()))
        self.assertFalse(ci.adapter_only(jar, {'org.apache.zookeeper:zookeeper@3.2.17'}))

    def test_cola_embedded_pom_and_api_are_mandatory(self):
        spec = importlib.util.spec_from_file_location('licenses', Path(__file__).with_name('check-license-policy.py'))
        checker = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(checker)
        artifact = 'cola-component-dto'
        base = self.root / 'com/alibaba/cola' / artifact / '5.0.0'
        base.mkdir(parents=True)
        xml = (b'<project><groupId>com.alibaba.cola</groupId><artifactId>cola-component-dto</artifactId>'
               b'<version>5.0.0</version><licenses><license><name>LGPL</name></license></licenses></project>')
        (base / (artifact + '-5.0.0.pom')).write_bytes(xml)
        gav = 'com.alibaba.cola:cola-component-dto:5.0.0'
        for body, api in [(xml, False), (xml.replace(b'LGPL', b'MIT'), True), (xml, True)]:
            with zipfile.ZipFile(base / (artifact + '-5.0.0.jar'), 'w') as z:
                z.writestr('META-INF/maven/com.alibaba.cola/cola-component-dto/pom.xml', body)
                if api:
                    z.writestr('com/alibaba/cola/dto/Response.class', b'example')
            if not api or body != xml:
                with self.assertRaises(ValueError):
                    checker.runtime_artifact(self.root, gav)
            else:
                record = checker.runtime_artifact(self.root, gav)
                self.assertEqual(record['pom_sha256'], record['embedded_pom_sha256'])
                self.assertEqual(['LGPL'], record['licenses'])


class SampleIdentityTests(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name).resolve()
        self.name = 'ddd4j-boot-sample-infrastructure-mybatis'
        self.version = '3.0.x.20260630-SNAPSHOT'
        folder = self.root / 'ddd4j-boot-samples' / self.name
        self.classes = folder / 'target/classes'
        self.classes.mkdir(parents=True)
        self.pom = folder / 'pom.xml'
        self.pom.write_text('<project/>')
        self.jar = folder / 'target' / (self.name + '-' + self.version + '.jar')
        self.entry = 'io/ddd4j/boot/sample/trade/infrastructure/mybatis/MybatisTradeSession.class'
        self.output = self.classes / self.entry
        self.output.parent.mkdir(parents=True)
        self.output.write_bytes(b'tested')
        self.rule = dict(package=f'pkg:maven/io.ddd4j.boot/{self.name}@{self.version}',
                         pom_sha256=hashlib.sha256(self.pom.read_bytes()).hexdigest(),
                         cpe='cpe:2.3:a:mybatis:mybatis:3.0.20260630:snapshot:*:*:*:*:*:*', plus='3.5.18.1')
        self.dep = dict(isVirtual=True, fileName='io.ddd4j.boot:' + self.name + ':' + self.version,
                        filePath=str(self.pom), packages=[dict(id=self.rule['package'])],
                        vulnerabilityIds=[dict(id=self.rule['cpe'])])
        self.make_jar()

    def make_jar(self, extra=None):
        with zipfile.ZipFile(self.jar, 'w') as jar:
            jar.writestr(self.entry, self.output.read_bytes())
            jar.writestr('META-INF/maven/io.ddd4j.boot/' + self.name + '/pom.properties',
                         f'groupId=io.ddd4j.boot\nartifactId={self.name}\nversion={self.version}\n')
            if extra:
                jar.writestr(extra, b'other')

    def proof(self):
        return ci.sample_proof(self.dep, self.rule, self.root)

    def test_proof_rechecks_module_jar_and_compiled_output(self):
        self.assertEqual(self.rule['pom_sha256'], self.proof()['pom_sha256'])
        self.assertEqual(hashlib.sha256(self.jar.read_bytes()).hexdigest(), self.proof()['jar_sha256'])
        self.output.write_bytes(b'not the same build')
        self.assertIsNone(self.proof())
        self.make_jar('org/apache/ibatis/session/SqlSession.class')
        self.assertIsNone(self.proof())
        self.make_jar('lib/real-mybatis.jar')
        self.assertIsNone(self.proof())
        self.jar.unlink()
        self.assertIsNone(self.proof())

    def test_pom_digest_and_virtual_identity_are_mandatory(self):
        for change in [dict(isVirtual=False), dict(sha256='0' * 64), dict(relatedDependencies=[{}]),
                       dict(filePath=str(self.root / 'pom.xml')), dict(packages=self.dep['packages'] * 2),
                       dict(fileName='org.mybatis:mybatis:3.0.0'), dict(vulnerabilityIds=[])]:
            with self.subTest(change=change):
                self.assertIsNone(ci.sample_proof(dict(self.dep, **change), self.rule, self.root))
        self.pom.write_text('<project>changed</project>')
        self.assertIsNone(self.proof())

    def test_unapproved_advisory_or_other_range_is_retained(self):
        target = dict(id='cpe:2.3:a:mybatis:mybatis:*:*:*:*:*:*:*:*',
                      vulnerabilityIdMatched='true', versionEndExcluding='3.5.6')
        url = 'https://github.com/mybatis/mybatis-3/pull/2079'
        finding = dict(name='CVE-2020-26945', source='NVD', references=[dict(url=url)],
                       vulnerableSoftware=[dict(software=target)])
        self.assertTrue(ci.sample_advisory(finding))
        self.assertFalse(ci.sample_advisory(dict(finding, name='CVE-2020-0000')))
        self.assertFalse(ci.sample_advisory(dict(finding, references=[])))
        self.assertFalse(ci.sample_advisory(dict(finding, vulnerableSoftware=finding['vulnerableSoftware'] * 2)))
        target['versionEndExcluding'] = '3.5.7'
        self.assertFalse(ci.sample_advisory(finding))

    def test_duplicate_or_rebound_reviewed_purl_must_fail(self):
        evidence = dict(package=self.rule['package'])
        ci.verify_sample_record([self.dep], [self.dep], evidence)
        for reviewed in [[], [self.dep] * 2, [dict(self.dep, filePath='/other/pom.xml')],
                         [dict(self.dep, packages=[])], [dict(self.dep, isVirtual=False)]]:
            with self.subTest(record=reviewed), self.assertRaises(ValueError):
                ci.verify_sample_record([self.dep], reviewed, evidence)
