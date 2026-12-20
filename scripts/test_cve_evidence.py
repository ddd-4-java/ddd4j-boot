"""Exercise binary provenance separately from Dependency-Check's verdict."""
import gzip
import hashlib
import io
from pathlib import Path
import tempfile
import unittest
import zipfile
from unittest.mock import patch

from cve_evidence import inspect_jar, collect, entry_digest


class EvidenceTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.jar = self.root / 'example.jar'
        self.pom = 'META-INF/maven/test/core/pom.xml'
        with zipfile.ZipFile(self.jar, 'w') as jar:
            jar.writestr(self.pom, 'inner')
            jar.writestr('prefix/ch/qos/logback/classic/net/SocketReceiver.class', '')
        self.sha = hashlib.sha256(self.jar.read_bytes()).hexdigest()

    def test_embedded_pom_is_not_outer_jar(self):
        digest = hashlib.sha256(b'inner').hexdigest()
        result = inspect_jar(self.jar, self.pom, digest)
        self.assertEqual(result['jar_sha256'], self.sha)
        self.assertEqual(result['entry_sha256'], digest)
        self.assertEqual(result['markers'], ['prefix/ch/qos/logback/classic/net/SocketReceiver.class'])
        with self.assertRaises(ValueError):
            inspect_jar(self.jar, self.pom, self.sha)
        with self.assertRaises(ValueError):
            inspect_jar(self.jar, '', digest)

    def test_matching_inner_pom_cannot_hide_changed_outer_jar(self):
        outer = dict(filePath=str(self.jar), sha256=self.sha)
        inner = dict(filePath=str(self.jar) + '/' + self.pom, fileName='embedded',
                     sha256=hashlib.sha256(b'inner').hexdigest(), vulnerabilities=[dict(name='test')])
        self.assertTrue(collect([outer, inner], self.root)[0]['outer_digest_in_scan'])
        self.assertFalse(collect([inner], self.root)[0]['outer_digest_in_scan'])
        with zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr('extra', b'changed')
        with self.assertRaises(ValueError):
            collect([inner, outer], self.root)

    def gzip_records(self, payload=b'web bundle', compressed=None):
        name = 'META-INF/resources/webjars/js/chunk.js.gz'
        raw = gzip.compress(payload) if compressed is None else compressed
        with zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr(name, raw)
            # The ordinary JS is an independent finding, never a substitute.
            jar.writestr(name[:-3], payload)
        outer = dict(filePath=str(self.jar), sha256=hashlib.sha256(self.jar.read_bytes()).hexdigest())
        archive = dict(filePath=str(self.jar) + '/' + name, sha256=hashlib.sha256(raw).hexdigest())
        inner = dict(filePath=archive['filePath'] + '/chunk.js', fileName='virtual',
                     sha256=hashlib.sha256(payload).hexdigest(), vulnerabilities=[dict(name='test')])
        return outer, archive, inner

    def test_gzip_evidence_binds_the_outer_jar_stream_and_payload(self):
        outer, archive, inner = self.gzip_records()
        plain = dict(inner, filePath=archive['filePath'][:-3], fileName='ordinary')
        compressed, ordinary = collect([outer, inner, plain], self.root)
        self.assertEqual('EMBEDDED_ENTRY', compressed['evidence'])
        self.assertEqual('EMBEDDED_ENTRY', ordinary['evidence'])
        self.assertEqual(outer['sha256'], compressed['jar_sha256'])
        self.assertEqual(archive['sha256'], compressed['compressed_sha256'])
        self.assertEqual(inner['sha256'], compressed['entry_sha256'])
        self.assertTrue(compressed['outer_digest_in_scan'])
        self.assertFalse(compressed['compressed_digest_in_scan'])
        self.assertTrue(collect([outer, archive, inner], self.root)[0]['compressed_digest_in_scan'])
        for records in ([inner], [outer, dict(inner, sha256=None)], [outer, outer, inner],
                        [outer, archive, archive, inner],
                        [dict(outer, sha256='0' * 64), inner],
                        [outer, dict(archive, sha256='0' * 64), inner],
                        [outer, dict(inner, sha256='0' * 64)]):
            with self.assertRaises(ValueError):
                collect(records, self.root)

    def test_gzip_virtual_path_must_be_unique_and_exact(self):
        outer, archive, inner = self.gzip_records()
        for suffix in ('/other.js', '//chunk.js', '/../chunk.js', '/path/chunk.js', '/chunk.js/extra'):
            with self.assertRaises(ValueError):
                collect([outer, dict(inner, filePath=archive['filePath'] + suffix)], self.root)
        with zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr('META-INF/resources/webjars/js/chunk.js.gz/chunk.js', b'web bundle')
        outer['sha256'] = hashlib.sha256(self.jar.read_bytes()).hexdigest()
        with self.assertRaises(ValueError):
            collect([outer, inner], self.root)

    def test_gzip_refuses_corrupt_streams_and_never_substitutes_the_plain_sibling(self):
        payload = gzip.compress(b'web bundle')
        for broken in (payload[:-1], payload + b'junk', payload + gzip.compress(b''),
                       gzip.compress(b'other'), b'not gzip'):
            with self.subTest(size=len(broken)):
                self.jar.unlink()
                with self.assertRaises((ValueError, gzip.BadGzipFile)):
                    collect(self.gzip_records(compressed=broken), self.root)

    def test_gzip_limits_compressed_and_decompressed_bytes(self):
        records = self.gzip_records(b'0' * 1024)
        for limit in ('MAX_GZIP_BYTES', 'MAX_PAYLOAD_BYTES'):
            with patch('cve_evidence.' + limit, 16), self.assertRaises(ValueError):
                collect(records, self.root)

    def test_unscored_and_project_findings_are_never_dropped(self):
        dep = dict(filePath='/build/pom.xml', fileName='test:module:1',
                   vulnerabilities=[dict(name='unknown'), dict(name='B', cvssv3=dict(baseScore=8))])
        rows = collect([dep], self.root)
        self.assertEqual([r['id'] for r in rows], ['unknown', 'B'])
        self.assertTrue(all(r['evidence'] == 'NO_JAR' for r in rows))

    def test_outside_repository_is_not_read(self):
        dep = dict(filePath=str(self.jar), fileName=self.jar.name, sha256=self.sha,
                   vulnerabilities=[dict(name='test')])
        self.assertEqual(collect([dep], self.root / 'other')[0]['evidence'], 'OUTSIDE_REPOSITORY')
        self.assertEqual(collect([dep], self.root)[0]['jar_sha256'], self.sha)

    def test_workflow_archives_even_after_scan_failure(self):
        workflow = (Path(__file__).resolve().parents[1] / '.github/workflows/verify.yml').read_text()
        step, = [s for s in workflow.split('      - name: ') if 'scripts/cve_evidence.py' in s]
        self.assertIn("!cancelled() && steps.cve_report.outcome == 'success'", step)
        self.assertNotIn('continue-on-error', step)
        self.assertNotIn('NVD_API_KEY', step)

    def test_matched_range_is_distinct_from_product_candidates(self):
        target = 'cpe:2.3:a:vendor:server:*:*:*:*:*:*:*:*'
        other = 'cpe:2.3:a:vendor:client:*:*:*:*:*:*:*:*'
        dep = dict(filePath=str(self.jar), fileName=self.jar.name, sha256=self.sha,
                   packages=[dict(id="pkg:maven/test/client@1")],
                   vulnerabilityIds=[dict(id=other), dict(id=target)],
                   vulnerabilities=[
                       dict(name='A', vulnerableSoftware=[
                           dict(software=dict(id=target, vulnerabilityIdMatched='true',
                                              versionEndExcluding='2')),
                           dict(software=dict(id=other, vulnerabilityIdMatched='false'))]),
                       dict(name='B', vulnerableSoftware=[
                           dict(software=dict(id=other, vulnerabilityIdMatched=True))]),
                       dict(name='C')])
        a, b, c = collect([dep], self.root)
        self.assertEqual(a['packages'], dep['packages'])
        self.assertEqual(a['candidate_products'], dep['vulnerabilityIds'])
        self.assertEqual([target], [item['id'] for item in a['matched_ranges']])
        self.assertEqual('2', a['matched_ranges'][0]['versionEndExcluding'])
        self.assertEqual([other], [item['id'] for item in b['matched_ranges']])
        self.assertEqual([], c['matched_ranges'])

    def test_virtual_gzip_entry_requires_exact_path_and_content(self):
        member = 'META-INF/resources/bundle.js.gz'
        virtual = member + '/bundle.js'
        packed = gzip.compress(b'scanned')
        with zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr(member, packed)
            jar.writestr('bad.gz', b'wrong format')
        expected = hashlib.sha256(b'scanned').hexdigest()
        proof = inspect_jar(self.jar, virtual, expected)
        self.assertEqual(virtual, proof['entry'])
        self.assertEqual(expected, proof['entry_sha256'])
        self.assertEqual(member, proof['compressed_entry'])
        self.assertEqual(hashlib.sha256(packed).hexdigest(), proof['compressed_sha256'])
        for invalid in ('/other.js', '/../bundle.js', '/sub/bundle.js'):
            with self.assertRaises(ValueError):
                inspect_jar(self.jar, member + invalid, expected)
        with self.assertRaises(ValueError):
            inspect_jar(self.jar, virtual, self.sha)
        with self.assertRaises(gzip.BadGzipFile):
            inspect_jar(self.jar, 'bad.gz/bad', expected)
        with self.assertWarns(UserWarning), zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr(member, packed)
        with self.assertRaises(ValueError):
            inspect_jar(self.jar, virtual, expected)

    def test_entry_size_limit(self):
        with self.assertRaisesRegex(ValueError, 'size limit'):
            entry_digest(io.BytesIO(b'x' * (64 * 1024 * 1024 + 1)))

    def test_retirejs_without_cvss_retains_the_reported_severity(self):
        finding = dict(name='CVE-2026-144292', source='RETIREJS', severity='high')
        dep = dict(fileName='swagger-ui-bundle.js', vulnerabilities=[finding])
        row, = collect([dep], self.root)
        self.assertEqual(('RETIREJS', 'high', {}), (row['source'], row['severity'], row['scores']))
