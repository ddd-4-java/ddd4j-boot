"""Quarkus distribution attribution must never remove a Quarkus implementation finding."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parents[1]


class PanacheDependencyTest(unittest.TestCase):
    def test_isolate_legacy_launcher_only_in_java8_sample(self):
        boot = ET.parse(ROOT / 'pom.xml').findtext('{*}properties/{*}spring-boot.version')
        pom = ET.parse(ROOT / 'ddd4j-boot-samples/ddd4j-boot-sample-infrastructure-panache/pom.xml')
        panache, = [dep for dep in pom.findall('{*}dependencies/{*}dependency')
                    if dep.findtext('{*}artifactId') == 'ddd4j-data-panache']
        exclusions = {(e.findtext('{*}groupId'), e.findtext('{*}artifactId'))
                      for e in panache.findall('{*}exclusions/{*}exclusion')}
        self.assertEqual(boot.startswith('2.'), ('io.quarkus', 'quarkus-ide-launcher') in exclusions)
        self.assertFalse(any(a in ('quarkus-core', 'quarkus-arc', 'quarkus-hibernate-orm-panache')
                             for g, a in exclusions))


class DistributionEvidenceTest(unittest.TestCase):
    def setUp(self):
        import quarkus_evidence as q
        self.q = q

    def test_never_correct_native_or_unknown_advisories(self):
        policy = self.q.advisories()
        self.assertEqual(10, len(policy))
        for name in ('CVE-2023-1584', 'CVE-2022-0981', 'CVE-2026-50559', 'CVE-2999-0001'):
            self.assertNotIn(name, policy)
        self.assertTrue(all(not row['product'].startswith('quarkus:') for row in policy.values()))

    def test_requires_unique_exact_candidate_set(self):
        q = self.q
        arc = 'pkg:maven/io.quarkus.arc/arc@1.13.7.Final'
        other = 'pkg:maven/io.quarkus/quarkus-core@1.13.7.Final'
        self.assertTrue(q.candidates(arc, [q.ARC, q.QUARKUS]))
        self.assertTrue(q.candidates(other, [q.QUARKUS]))
        for ids in ([], [q.ARC], [q.QUARKUS], [q.ARC, q.QUARKUS, q.ARC], [q.QUARKUS, 'extra']):
            self.assertFalse(q.candidates(arc, ids))
        self.assertFalse(q.candidates(other, [q.ARC, q.QUARKUS]))

    def test_only_the_reviewed_distribution_range_can_match(self):
        q = self.q
        row = q.advisories()['CVE-2022-21724']
        target = dict(id=q.PRODUCT, vulnerabilityIdMatched='true', versionEndExcluding='2.7.2')
        driver = dict(id='cpe:2.3:a:postgresql:postgresql_jdbc_driver:*:*:*:*:*:*:*:*')
        finding = dict(name=row['cve'], source='NVD', references=[dict(url=row['reference'])],
                       vulnerableSoftware=[dict(software=s) for s in (target, driver)])
        row = dict(row, software_sha256=q.software_hash([target, driver]))
        self.assertTrue(q.matches(finding, row))
        for change in (dict(source='other'), dict(references=[]), dict(name='CVE-2022-0981'),
                       dict(vulnerableSoftware=[dict(software=target)])):
            self.assertFalse(q.matches(dict(finding, **change), row))
        driver['vulnerabilityIdMatched'] = 'true'
        self.assertFalse(q.matches(finding, dict(row, software_sha256=q.software_hash([target, driver]))))
        driver.pop('vulnerabilityIdMatched')
        target['versionEndExcluding'] = '3.0'
        self.assertFalse(q.matches(finding, dict(row, software_sha256=q.software_hash([target, driver]))))

    def test_real_ide_resources_cannot_pass_as_metadata(self):
        for path in ('META-INF/ide-deps/org/jsoup/Jsoup.class.ide-launcher-res',
                     'relocated/com/mysql/cj/jdbc/Driver.class', 'org/gradle/Main.class',
                     'nested.jar', 'org/postgresql/Driver.class', 'a/io/netty/ByteBuf.class',
                     'com/fasterxml/jackson/dataformat/cbor/CBORFactory.class'):
            self.assertTrue(self.q.foreign(path))
        self.assertFalse(self.q.foreign('io/quarkus/arc/Arc.class'))

    def test_absence_of_evidence_never_authorizes_a_selector(self):
        self.assertEqual([], self.q.selectors([], {}))
        self.assertEqual([], self.q.selectors([], {'status': 'unverified'}))
