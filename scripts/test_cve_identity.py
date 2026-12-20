"""Regression tests for the strict tuple used by the second scan."""
import copy
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import zipfile

from cve_identity import eligible, reconcile


class IdentityTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.repo = Path(work.name)
        self.jar = (self.repo / 'com/aliyun/openservices/ons-client/2.0.11.Final/ons-client-2.0.11.Final.jar')
        self.jar.parent.mkdir(parents=True)
        entry = 'META-INF/maven/org.apache.rocketmq/rocketmq-proto/pom.xml'
        with zipfile.ZipFile(self.jar, 'w') as jar:
            jar.writestr(entry, 'inner')
        self.parent = dict(fileName=self.jar.name, filePath=str(self.jar),
                           sha256=hashlib.sha256(self.jar.read_bytes()).hexdigest(),
                           packages=[dict(id='pkg:maven/com.aliyun.openservices/ons-client@2.0.11.Final')])
        matched = dict(id='cpe:2.3:a:apache:rocketmq:*:*:*:*:*:*:*:*', vulnerabilityIdMatched='true')
        self.v = dict(name='CVE-2023-33246', cvssv3=dict(baseScore=9.8),
                      vulnerableSoftware=[dict(software=matched)])
        self.dep = dict(fileName='inner', filePath=str(self.jar) + '/' + entry,
                        packages=[dict(id='pkg:maven/org.apache.rocketmq/rocketmq-proto@5.0.0-alpha12')],
                        vulnerabilityIds=[dict(id='cpe:2.3:a:apache:rocketmq:5.0.0:alpha12:*:*:*:*:*:*')],
                        vulnerabilities=[self.v], sha256=hashlib.sha256(b'inner').hexdigest())
        self.impl = 'org.apache.rocketmq:rocketmq-client@5.5.0'
        self.rule = dict(package=self.dep['packages'][0]['id'], container=self.parent['packages'][0]['id'],
                         cve=self.v['name'], cpe=self.dep['vulnerabilityIds'][0]['id'],
                         jar_sha256=self.parent['sha256'], entry=entry, scan_sha256=self.dep['sha256'],
                         matched_range=json.dumps(matched), implementations=self.impl)
        self.graph = {self.impl, 'com.aliyun.openservices:ons-client@2.0.11.Final'}
        self.parents = {str(self.jar): self.parent}

    def matches(self):
        return eligible(self.dep, self.v, self.rule, self.parents, self.graph, self.repo)

    def test_hamba_advisory_must_be_present(self):
        self.rule['cve'] = self.v['name'] = 'CVE-2023-37475'
        self.rule['cpe'] = self.dep['vulnerabilityIds'][0]['id'] = 'cpe:2.3:a:avro_project:avro:1.11.3:*:*:*:*:*:*:*'
        self.assertFalse(self.matches())
        self.v['references'] = [dict(url='https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45')]
        self.assertTrue(self.matches())

    def test_all_identity_fields_and_actual_implementation_are_required(self):
        self.assertTrue(self.matches())
        for field in self.rule:
            with self.subTest(field=field):
                original = self.rule[field]
                self.rule[field] = '{}' if field == 'matched_range' else 'changed'
                self.assertFalse(self.matches())
                self.rule[field] = original
        self.graph.add('org.apache.rocketmq:rocketmq-broker@4.9.0')
        self.assertFalse(self.matches())
        self.graph.clear()
        self.assertFalse(self.matches())

    def test_additional_product_or_range_cannot_be_removed(self):
        self.dep['vulnerabilityIds'].append(dict(id='other'))
        self.assertFalse(self.matches())
        self.dep['vulnerabilityIds'].pop()
        self.v['vulnerableSoftware'] *= 2
        self.assertFalse(self.matches())

    def test_missing_parent_or_changed_container_cannot_pass(self):
        self.parents.clear()
        self.assertFalse(self.matches())
        self.parents[str(self.jar)] = self.parent
        with zipfile.ZipFile(self.jar, 'a') as jar:
            jar.writestr('changed', 'changed')
        with self.assertRaises(ValueError):
            self.matches()

    def test_lost_findings_or_changed_inputs_block_the_second_scan(self):
        self.dep['vulnerabilities'].append(dict(name='CVE-2026-9999', cvssv3=dict(baseScore=5.0)))
        raw = dict(scanInfo=dict(engineVersion='13.1.0', dataSource=[
            dict(name='NVD API Last Modified', timestamp='2026-12-19T00:00:00Z')]), dependencies=[self.dep])
        after = copy.deepcopy(raw)
        dep = after['dependencies'][0]
        dep['suppressedVulnerabilities'] = [dep['vulnerabilities'].pop(0)]
        allowed = [('inner', self.dep['sha256'], self.v['name'])]
        reconcile(raw, after, allowed)
        for key in ('sha256', 'fileName', 'vulnerabilities', 'suppressedVulnerabilities'):
            changed = copy.deepcopy(after)
            del changed['dependencies'][0][key]
            with self.assertRaises(ValueError):
                reconcile(raw, changed, allowed)
        after['scanInfo']['dataSource'][0]['timestamp'] = 'changed'
        with self.assertRaises(ValueError):
            reconcile(raw, after, allowed)

    def test_related_files_require_independent_product_evidence(self):
        self.dep['relatedDependencies'] = [dict(fileName='peer.jar', sha256='a' * 64)]
        self.assertFalse(self.matches())

    def test_another_version_of_the_implementation_blocks_correction(self):
        self.graph.add('org.apache.rocketmq:rocketmq-client@4.9.0')
        self.assertFalse(self.matches())

    def test_runtime_scan_requires_each_exact_licensed_binary(self):
        from cve_identity import runtime_coverage
        pins = Path(__file__).resolve().parents[1] / 'config/license-runtime-sha256.tsv'
        entries = []
        for line in pins.read_text().splitlines():
            if not line or line.startswith('#'):
                continue
            gav, _, sha = line.split('\t')
            group, name, version = gav.split(':')
            entries.append(dict(fileName=f'{name}-{version}.jar', sha256=sha,
                                packages=[dict(id=f'pkg:maven/{group}/{name}@{version}')]))
        self.assertEqual(4, len(runtime_coverage(entries)))
        for bad in [entries[1:], entries + entries[:1], entries[:-1] + [dict(entries[-1], sha256='0' * 64)],
                    entries[:-1] + [dict(entries[-1], packages=[])]]:
            with self.assertRaises(ValueError):
                runtime_coverage(bad)

    def test_go_advisory_requires_the_exact_upstream_reference(self):
        cpe = 'cpe:2.3:a:opentelemetry:opentelemetry:1.19.0:*:*:*:*:*:*:*'
        self.dep['vulnerabilityIds'] = [dict(id=cpe)]
        self.rule['cpe'] = cpe
        self.rule['cve'] = self.v['name'] = 'CVE-2026-39883'
        self.assertFalse(self.matches())
        self.v['references'] = [dict(url='https://github.com/open-telemetry/opentelemetry-go/'
                                         'security/advisories/GHSA-9h8m-3fm2-qjrq')]
        self.assertFalse(self.matches())

    def test_pf4j_adapter_requires_unique_verified_core(self):
        from cve_identity import verified_pf4j
        core = dict(fileName='pf4j-3.15.0.jar', packages=[dict(id='pkg:maven/org.pf4j/pf4j@3.15.0')],
                    sha256='b56717cb6b864cc6b5a7c04b381861ea874805471bab43e8c6a2fe553aa8973d')
        self.assertTrue(verified_pf4j([core, self.dep]))
        for deps in [[], [core, core], [dict(core, sha256='0' * 64)], [dict(core, packages=[])],
                     [core, dict(core, packages=[dict(id='pkg:maven/org.pf4j/pf4j@3.9.0')])]]:
            self.assertFalse(verified_pf4j(deps))

    def test_java_otel_must_not_waive_java_or_ambiguous_advisories(self):
        name = 'opentelemetry-api'
        jar = self.repo / 'io/opentelemetry' / name / '1.25.0' / (name + '-1.25.0.jar')
        jar.parent.mkdir(parents=True)
        with zipfile.ZipFile(jar, 'w') as archive:
            archive.writestr('io/opentelemetry/api/OpenTelemetry.class', 'contract')
        sha = hashlib.sha256(jar.read_bytes()).hexdigest()
        package = 'pkg:maven/io.opentelemetry/opentelemetry-api@1.25.0'
        cpe = 'cpe:2.3:a:opentelemetry:opentelemetry:1.25.0:*:*:*:*:*:*:*'
        dep = dict(filePath=str(jar), fileName=jar.name, sha256=sha,
                   packages=[dict(id=package)], vulnerabilityIds=[dict(id=cpe)])
        implementations = 'io.opentelemetry:opentelemetry-api@1.25.0,io.opentelemetry:opentelemetry-sdk@1.25.0'
        rule = dict(package=package, container=package, jar_sha256=sha, scan_sha256=sha,
                    entry='-', cpe=cpe, implementations=implementations)
        graph = set(implementations.split(','))

        go = 'https://github.com/open-telemetry/opentelemetry-go/security/advisories/GHSA-9h8m-3fm2-qjrq'
        node = 'https://github.com/open-telemetry/opentelemetry-js/security/advisories/GHSA-8988-4f7v-96qf'
        cpp = 'https://github.com/open-telemetry/opentelemetry-cpp/security/advisories/GHSA-5qhm-4rfp-qqvj'

        def check(cve, platform, url=go):
            target = dict(id='cpe:2.3:a:opentelemetry:opentelemetry:*:*:*:*:*:' + platform + ':*:*',
                          vulnerabilityIdMatched='true')
            rule.update(cve=cve, matched_range=json.dumps(target))
            finding = dict(name=cve, references=[dict(url=url)], vulnerableSoftware=[dict(software=target)])
            return eligible(dep, finding, rule, {str(jar): dep}, graph, self.repo)

        self.assertTrue(check('CVE-2026-24051', 'go'))
        self.assertTrue(check('CVE-2026-54285', 'node.js', node))
        self.assertTrue(check('CVE-2026-44967', r'c\+\+', cpp))
        self.assertFalse(check('CVE-2026-24051', 'go', ''))
        self.assertFalse(check('CVE-2026-24051', 'go', go + '/other'))
        self.assertFalse(check('CVE-2026-54285', 'node.js', cpp))
        self.assertFalse(check('CVE-2026-44967', r'c\+\+', go))
        for platform in ('*', 'java', 'node.js'):
            self.assertFalse(check('CVE-2026-24051', platform))
        self.assertFalse(check('CVE-2099-00001', 'go'))
        dep['packages'].append(dict(id='pkg:golang/go.opentelemetry.io/otel@1.25.0'))
        self.assertFalse(check('CVE-2026-24051', 'go'))
        dep['packages'].pop()
        graph.add('io.opentelemetry:opentelemetry-sdk@1.26.0')
        self.assertFalse(check('CVE-2026-24051', 'go'))

    def test_scanner_and_sbom_must_each_pin_one_otel_version(self):
        from cve_identity import exact_versions
        container = 'io.opentelemetry:opentelemetry-context@1.25.0'
        api = 'io.opentelemetry:opentelemetry-api@1.25.0'
        sdk = 'io.opentelemetry:opentelemetry-sdk@1.25.0'
        rule = dict(implementations=api + ',' + sdk)
        coordinates = {container, api, sdk}
        self.assertTrue(exact_versions(container, rule, coordinates))
        for artifact in coordinates:
            other = artifact.replace('@1.25.0', '@1.26.0')
            self.assertFalse(exact_versions(container, rule, coordinates | {other}))
            self.assertFalse(exact_versions(container, rule, coordinates - {artifact}))

    def test_implementation_needs_a_unique_scan_record_and_real_binary(self):
        from collections import Counter
        from cve_identity import implementation_verified

        required = 'com.aliyun.openservices:ons-client@2.0.11.Final'
        scanned = Counter([required])
        self.assertTrue(implementation_verified(required, scanned, self.parents, self.repo))
        for entries in ([], [required, required], [required, 'com.aliyun.openservices:ons-client@1.0']):
            self.assertFalse(implementation_verified(required, Counter(entries), self.parents, self.repo))
        for record in (None, dict(self.parent, packages=[]), dict(self.parent, sha256='a' * 64),
                       dict(self.parent, relatedDependencies=[self.parent])):
            self.assertFalse(implementation_verified(required, scanned, {str(self.jar): record}, self.repo))
        self.jar.write_bytes(b'different')
        self.assertFalse(implementation_verified(required, scanned, self.parents, self.repo))

    def test_missing_digest_or_grouped_parent_blocks_correction(self):
        for dep in (self.dep, self.parent):
            digest = dep.pop('sha256')
            self.assertFalse(self.matches())
            dep['sha256'] = digest
        self.parent['relatedDependencies'] = [dict(fileName='peer.jar', sha256='a' * 64)]
        self.assertFalse(self.matches())

    def test_different_package_cannot_share_an_approved_product(self):
        for dep in (self.dep, self.parent):
            dep['packages'].append(dict(id='pkg:maven/org.apache.rocketmq/rocketmq-broker@4.9.0'))
            self.assertFalse(self.matches())
            dep['packages'].pop()

    def test_snapshot_may_only_have_one_matching_timestamp_alias(self):
        from cve_identity import exact_package

        base = 'pkg:maven/io.ddd4j/ddd4j-extension-pf4j@3.0.x.20260630-'
        version = base + 'SNAPSHOT'
        alias = base + '20261216.072805-17'

        def check(*values):
            return exact_package(dict(packages=[dict(id=v) for v in values]), version)

        self.assertTrue(check(version))
        self.assertTrue(check(version, alias))
        self.assertFalse(check(alias))
        self.assertFalse(check(version, alias, base + '20261217.072805-18'))
        self.assertFalse(check(version, alias.replace('3.0.x', '3.1.x')))
        self.assertFalse(check(version, alias.replace('io.ddd4j', 'other')))
        self.assertFalse(check(version, alias + '-classifier'))

    def test_unscored_javascript_finding_cannot_change_severity_or_source(self):
        item = dict(name='CVE-2026-144292', source='RETIREJS', severity='high')
        raw = dict(scanInfo=dict(engineVersion='13.1.0', dataSource=[
            dict(name='NVD API Last Modified', timestamp='2026-12-19T00:00:00Z')]),
            dependencies=[dict(fileName='swagger-ui-bundle.js', vulnerabilities=[item])])
        reconcile(raw, copy.deepcopy(raw), [])
        for key, value in [('severity', 'medium'), ('source', 'other')]:
            other = copy.deepcopy(raw)
            other['dependencies'][0]['vulnerabilities'][0][key] = value
            with self.subTest(key=key), self.assertRaises(ValueError):
                reconcile(raw, other, [])

    def test_coverage_records_unscored_alerts_even_after_a_scored_blocker(self):
        from cve_identity import record_coverage, POLICY, REPORT

        deps = []
        for line in POLICY.with_name('license-runtime-sha256.tsv').read_text().splitlines():
            if line and not line.startswith('#'):
                gav, _, sha = line.split()
                group, artifact, version = gav.split(':')
                deps.append(dict(fileName=f'{artifact}-{version}.jar', sha256=sha,
                                 packages=[dict(id=f'pkg:maven/{group}/{artifact}@{version}')]))
        deps[0]['vulnerabilities'] = [dict(name='other', cvssv3=dict(baseScore=9.0))]
        alert = dict(name='CVE-2026-144292', severity='high', source='RETIREJS')
        deps.append(dict(fileName='swagger-ui-bundle.js', sha256='c' * 64, vulnerabilities=[alert]))
        (self.repo / REPORT).write_text(json.dumps(dict(dependencies=deps)))
        record_coverage(self.repo)
        record = json.loads((self.repo / 'runtime-coverage.json').read_bytes())
        self.assertEqual([dict(file='swagger-ui-bundle.js', sha256='c' * 64, **alert)], record['unscored'])
