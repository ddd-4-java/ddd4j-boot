"""The starter's version is Spring Boot's, not the version of its template engine."""
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
import zipfile

import thymeleaf_evidence as th


class StarterEvidenceTest(unittest.TestCase):
    def setUp(self):
        self.starter = th.STARTER + '2.7.18'
        self.product = 'cpe:2.3:a:thymeleaf:thymeleaf:2.7.18:*:*:*:*:*:*:*'
        self.products = [self.product, self.product.replace('thymeleaf:thymeleaf', 'vmware:spring_boot')]
        self.finding = dict(name='CVE-2026-40477', source='NVD', references=[dict(
            url='https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-r4v4-5mwr-2fwr')])
        self.target = dict(id='cpe:2.3:a:thymeleaf:thymeleaf:*:*:*:*:*:*:*:*',
                           versionEndExcluding='3.1.4', vulnerabilityIdMatched='true')
        self.rule = dict(package=self.starter, container=self.starter, cpe=self.product, entry='-',
                         implementations='org.thymeleaf:thymeleaf@3.1.5.RELEASE,org.thymeleaf:thymeleaf-spring5@3.1.5.RELEASE')
        self.graph = {self.starter: [th.purl('thymeleaf-spring5')],
                      th.purl('thymeleaf-spring5'): [th.purl('thymeleaf')]}

    def test_ambiguous_candidates_and_real_boot_findings_stay_visible(self):
        def allowed(ids):
            return th.is_starter_match(self.rule, self.finding, self.target, ids)

        self.assertTrue(allowed(self.products[::-1]))
        for ids in ([], self.products[:1], self.products * 2, self.products + ['unknown']):
            self.assertFalse(allowed(ids))
        self.target['versionEndExcluding'] = '3.1.5'
        self.assertFalse(allowed(self.products))
        self.target['versionEndExcluding'] = '3.1.4'
        self.finding['references'] = []
        self.assertFalse(allowed(self.products))
        self.finding['name'] = 'CVE-2026-40973'
        self.assertFalse(allowed(self.products))

    def test_no_classes_or_unreviewed_entries_in_starter(self):
        with tempfile.TemporaryDirectory() as temp:
            path = Path(temp) / 'starter.jar'
            with zipfile.ZipFile(path, 'w') as jar:
                for name in ('META-INF/', 'META-INF/MANIFEST.MF', 'META-INF/NOTICE.txt', 'META-INF/LICENSE.txt'):
                    jar.writestr(name, b'')
            self.assertTrue(th.metadata_only(path))
            with zipfile.ZipFile(path, 'a') as jar:
                jar.writestr('nested/engine.jar', b'implementation')
            self.assertFalse(th.metadata_only(path))

    def test_missing_dependency_edges_do_not_prove_the_engine(self):
        self.assertTrue(th.connected(self.starter, self.graph))
        for key in self.graph:
            self.assertFalse(th.connected(self.starter, {**self.graph, key: []}))

    def test_cache_digest_mismatch_never_replaces_a_file_with_unverified_content(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp).resolve()
            cache = root / 'repository'
            file = cache / th.relative('thymeleaf', 'jar')
            file.parent.mkdir(parents=True)
            file.write_bytes(b'previous')
            with patch.object(th, 'download', return_value=b'wrong'), self.assertRaises(ValueError):
                th.prepare(cache, root, 'thymeleaf')
            self.assertEqual(b'previous', file.read_bytes())
            outside = root / 'outside'
            outside.mkdir()
            (root / 'link').symlink_to(outside)
            with self.assertRaises(ValueError):
                th.prepare(root / 'link', root, 'thymeleaf')

    def test_refuse_drift_and_duplicate_edges(self):
        deps = [dict(ref=k, dependsOn=v) for k, v in self.graph.items()]
        with patch.object(th, 'verify_implementations', side_effect=ValueError('digest')):
            self.assertFalse(th.proven(self.starter, deps, [], Path('.')))
        with patch.object(th, 'verify_implementations', return_value=th.PINS):
            self.assertTrue(th.proven(self.starter, deps, [], Path('.')))
            self.assertFalse(th.proven(self.starter, deps + deps, [], Path('.')))
            self.assertFalse(th.proven(self.starter, deps[:1], [], Path('.')))

    def test_real_implementation_requires_scanned_and_published_bytes(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp).resolve()
            deps = []
            pins = {}
            for name in ('thymeleaf', 'thymeleaf-spring5'):
                jar = root / th.relative(name, 'jar')
                jar.parent.mkdir(parents=True)
                pins[name] = {}
                for ext in ('jar', 'pom'):
                    data = (name + ext).encode()
                    (root / th.relative(name, ext)).write_bytes(data)
                    pins[name][ext] = th.sha256(data).hexdigest()
                deps.append(dict(filePath=str(jar), fileName=jar.name, isVirtual=False,
                                 packages=[dict(id=th.purl(name))], sha256=pins[name]['jar']))
            with patch.object(th, 'PINS', pins), patch.object(th, 'adapter', return_value='thymeleaf-spring5'):
                self.assertEqual(2, len(th.verify_implementations(deps, root)))
                for invalid in (deps[:1], deps * 2, [deps[0], {**deps[1], 'sha256': 'f' * 64}],
                                [deps[0], {**deps[1], 'isVirtual': True}]):
                    with self.assertRaises(ValueError):
                        th.verify_implementations(invalid, root)
                jar.write_bytes(b'replaced')
                with self.assertRaises(ValueError):
                    th.verify_implementations(deps, root)

    def test_download_can_recover_from_central_rate_limiting(self):
        error = th.subprocess.CalledProcessError(22, ['curl'])
        with patch.object(th.subprocess, 'check_output', side_effect=[error, error, b'payload']) as fetch:
            self.assertEqual(b'payload', th.download(th.relative('thymeleaf', 'jar')))
            urls = [call.args[0][-1] for call in fetch.call_args_list]
            self.assertEqual(3, len(set(urls)))
            self.assertTrue(all(u.startswith('https://') and u.endswith('/thymeleaf-3.1.5.RELEASE.jar')
                                for u in urls))

    def test_mirror_never_retries_untrusted_bytes_or_tls_failure(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp).resolve()
            with patch.object(th.subprocess, 'check_output', return_value=b'bad') as fetch:
                with self.assertRaises(ValueError):
                    th.prepare(root / 'repo', root, 'thymeleaf')
                fetch.assert_called_once()
                self.assertFalse((root / 'repo').exists())
        with patch.object(th.subprocess, 'check_output',
                          side_effect=th.subprocess.CalledProcessError(60, ['curl'])) as fetch:
            with self.assertRaises(th.subprocess.CalledProcessError):
                th.download(th.relative('thymeleaf', 'pom'))
            fetch.assert_called_once()

    def test_unavailable_mirrors_cannot_succeed(self):
        with patch.object(th.subprocess, 'check_output',
                          side_effect=th.subprocess.CalledProcessError(28, ['curl'])) as fetch:
            with self.assertRaises(th.subprocess.CalledProcessError):
                th.download(th.relative('thymeleaf', 'pom'))
            self.assertEqual(3, fetch.call_count)
