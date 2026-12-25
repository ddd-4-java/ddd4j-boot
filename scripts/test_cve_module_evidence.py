"""Regression cases for file-level attribution across product modules."""
import unittest
from unittest.mock import patch

import module_evidence as mod


class ModuleReviewTest(unittest.TestCase):
    def test_exact_packages_and_namespaces(self):
        rules = mod.policy()['advisories']
        for cve, owner, marker in (
                ('2026-47885', 'spring-web', 'org/springframework/http/codec/multipart/PartEventHttpMessageReader.class'),
                ('2026-40975', 'spring-boot', 'org/springframework/boot/env/RandomValuePropertySource.class'),
                ('2026-41855', 'spring-jms', 'org/springframework/jms/support/converter/MappingJackson2MessageConverter.class'),
                ('2026-59283', 'spring-expression', 'org/springframework/expression/spel/support/SimpleEvaluationContext.class'),
                ('2024-12225', 'quarkus-security-webauthn', 'io/quarkus/security/webauthn/WebAuthnSecurity.class')):
            rule = rules['CVE-' + cve]
            self.assertEqual('IMPLEMENTATION', mod.classify(owner, [marker], rule))
            self.assertEqual('RELATED_MODULE', mod.classify(owner, [], rule))
            self.assertEqual('IMPLEMENTATION', mod.classify('other', ['shaded/' + marker], rule))
            self.assertEqual('OTHER_MODULE', mod.classify('other', [], rule))

    def test_reactive_namesake_is_not_a_spring_websocket_class(self):
        rule = mod.policy()['advisories']['CVE-2026-41838']
        self.assertEqual('OTHER_MODULE', mod.classify('spring-webflux', [
            'org/springframework/web/reactive/socket/adapter/AbstractWebSocketSession.class'], rule))

    def test_range_and_product_drift(self):
        item = dict(id='cpe:2.3:a:vmware:spring_boot:*:*:*:*:*:*:*:*',
                    vulnerabilityIdMatched='true', versionEndExcluding='3.4.16')
        finding = dict(source='NVD', name='CVE-2026-40972', vulnerableSoftware=[dict(software=item)])
        row = dict(interval='versionEndExcluding=3.4.16', software_sha256=mod.fingerprint([item]))
        rule = mod.policy()['advisories'][finding['name']]
        self.assertTrue(mod.matches(finding, rule, row))
        for key in ('source', 'name'):
            self.assertFalse(mod.matches(dict(finding, **{key: 'changed'}), rule, row))
        item['versionEndExcluding'] = '3.4.17'
        self.assertFalse(mod.matches(finding, rule, row))

    def test_unknown_graph_never_reuses_an_approval(self):
        bom = {'metadata': {'component': {'bom-ref': 'changed'}}, 'components': [], 'dependencies': []}
        self.assertEqual('unverified', mod.review([{'vulnerabilities': [{'name': 'CVE-2026-40972'}]}], bom, None)['status'])

    def test_duplicate_or_missing_pin_rejected(self):
        with patch.object(mod, 'CONFIG') as root:
            for contents in ('key\nx\nx\n', 'key\nx\n'):
                (root / 'ignored').open.return_value.__enter__.return_value = contents.splitlines()
                with self.assertRaises(ValueError):
                    mod.index('test', ('key',), 2)

    def test_archive_is_not_just_a_collection_of_classes(self):
        for entry in ('lib/another.jar', 'nested/core.zip', 'payload.class.ide-launcher-res'):
            with self.assertRaises(ValueError):
                mod.classes([entry])
        with self.assertRaises(ValueError):
            mod.classes(['example/Foo.class', 'example/Foo.class'])


    def test_clean_scan_is_distinct_from_missing_evidence(self):
        bom = {'metadata': {'component': {'bom-ref': '4.x'}}, 'components': [], 'dependencies': []}
        self.assertEqual('no_matches', mod.review([], bom, None)['status'])

    def test_all_module_declarations_bind_an_exact_version_and_advisory(self):
        rules = mod.policy()
        self.assertEqual({cve for product, version, cve in rules['ranges']}, set(rules['advisories']))
        for entry in rules['advisories'].values():
            self.assertTrue(entry['reference'].startswith('https://'))
            self.assertTrue(entry['modules'] and entry['markers'])
        for row in rules['artifacts'].values():
            self.assertRegex(row['sha256'], '^[a-f0-9]{64}$')
            self.assertIn('@', row['package'])

    def test_no_release_without_equal_version_implementation(self):
        rows = [['pkg:maven/org.springframework/spring-web@6.2.19', 'CVE-2026-47884', 'OWNER_ELSEWHERE']]
        self.assertEqual([], mod.decisions(rows))
        owner = ['pkg:maven/org.springframework/spring-webmvc@5.3.39', 'CVE-2026-47884', 'IMPLEMENTATION']
        self.assertEqual([], mod.decisions(rows + [owner]))
        owner[0] = owner[0].replace('5.3.39', '6.2.19')
        self.assertEqual([rows[0][:2]], mod.decisions(rows + [owner]))
        owner[2] = 'RELATED_MODULE'
        self.assertEqual([], mod.decisions(rows + [owner]))

    def test_never_release_actual_implementations_or_unproven_absence(self):
        key = ['pkg:maven/io.quarkus/quarkus-arc@1.13.7.Final', 'CVE-2024-12225']
        for status in ('IMPLEMENTATION', 'RELATED_MODULE', 'UNVERIFIED'):
            self.assertEqual([], mod.decisions([key + [status]]))
        self.assertEqual([key], mod.decisions([key + ['NO_OWNER_IN_GRAPH']]))
        self.assertEqual([], mod.decisions([[key[0], 'CVE-2999-0000', 'NO_OWNER_IN_GRAPH']]))

    def test_report_drift_cannot_select_a_file(self):
        self.assertEqual([], mod.selectors([], {'status': 'unverified', 'records': []}))
        self.assertEqual([], mod.selectors([], {'status': 'no_matches', 'records': []}))
        with self.assertRaises(ValueError):
            mod.selectors([], {'status': 'verified', 'records': [['x', 'CVE-2999-0000', 'UNVERIFIED']],
                               'graph': '0' * 64})

    def test_security_jetty_and_artemis_owners(self):
        rules = mod.policy()['advisories']
        for cve, owner, marker in (
                ('2026-22732', 'spring-security-web', 'HeaderWriterFilter'),
                ('2026-47838', 'spring-security-web', 'SubjectDnX509PrincipalExtractor'),
                ('2026-47841', 'spring-security-web', 'UserVerificationRequirement'),
                ('2026-40988', 'spring-security-saml2-service-provider', 'OpenSaml4LogoutRequestValidator'),
                ('2026-41707', 'spring-security-oauth2-jose', 'DPoPProofJwtDecoderFactory'),
                ('2026-59270', 'spring-security-ldap', 'UnboundIdContainer'),
                ('2026-10050', 'jetty-security', 'DigestAuthenticator'),
                ('2026-2332', 'jetty-http', 'HttpParser'),
                ('2026-5795', 'jetty-jaspi', 'JASPIAuthenticator'),
                ('2026-49362', 'artemis-server', 'ActiveMQPacketHandler'),
                ('2026-49364', 'artemis-core-client', 'DiscoveryGroup'),
                ('2026-67593', 'artemis-openwire-protocol', 'OpenWireConnection')):
            with self.subTest(cve=cve):
                rule = rules['CVE-' + cve]
                self.assertEqual('IMPLEMENTATION', mod.classify('shaded', ['x/' + marker + '.class'], rule))
                self.assertEqual('RELATED_MODULE', mod.classify(owner, [], rule))
                self.assertEqual('OTHER_MODULE', mod.classify('unrelated', [], rule))

    def test_websocket_requires_the_exact_jetty_owner(self):
        pkg = 'pkg:maven/org.eclipse.jetty.websocket/websocket-client@9.4.58.v20250814'
        row = [pkg, 'CVE-2026-2332', 'OWNER_ELSEWHERE']
        http = 'pkg:maven/org.eclipse.jetty/jetty-http@9.4.58.v20250814'
        owner = [http, row[1], 'IMPLEMENTATION']
        self.assertEqual([row[:2]], mod.decisions([row, owner]))
        for other in (http.replace('jetty-http', 'jetty-server'), http.replace('9.4.58', '9.4.57'),
                      http.replace('org.eclipse.jetty', 'other')):
            self.assertEqual([], mod.decisions([row, [other, row[1], 'IMPLEMENTATION']]))
        self.assertEqual([], mod.decisions([row, [http, 'CVE-2026-10050', 'IMPLEMENTATION']]))

    def test_cluster_discovery_and_web_filters_cannot_use_absence(self):
        for cve in ('CVE-2026-49364', 'CVE-2026-47838', 'CVE-2026-2332'):
            self.assertEqual([], mod.decisions([['pkg:maven/test/unknown@1', cve, 'NO_OWNER_IN_GRAPH']]))


    def test_absence_cannot_override_a_shaded_or_unknown_record(self):
        row = ['pkg:maven/org.springframework.security/spring-security-core@6.5.11',
               'CVE-2026-59270', 'NO_OWNER_IN_GRAPH']
        self.assertEqual([row[:2]], mod.decisions([row]))
        for state in ('IMPLEMENTATION', 'RELATED_MODULE', 'UNVERIFIED'):
            self.assertEqual([], mod.decisions([row, ['pkg:maven/group/shaded@1', row[1], state]]))

    def test_integration_and_shiro_implementation_ownership(self):
        rules = mod.policy()['advisories']
        for cve, owner, marker in (
                ('40987', 'spring-integration-file', 'AbstractInboundFileSynchronizer'),
                ('47864', 'spring-integration-http', 'SerializingHttpMessageConverter'),
                ('59307', 'spring-integration-jdbc', 'JdbcMessageStore'),
                ('59324', 'spring-integration-core', 'BaseIntegrationFlowDefinition'),
                ('49268', 'shiro-core', 'DefaultLdapRealm')):
            with self.subTest(cve=cve):
                rule = rules['CVE-2026-' + cve]
                self.assertEqual('RELATED_MODULE', mod.classify(owner, [], rule))
                self.assertEqual('IMPLEMENTATION', mod.classify('shaded', ['lib/' + marker + '.class'], rule))
                self.assertEqual('OTHER_MODULE', mod.classify('unrelated', [], rule))

    def test_shiro_and_flux_transform_require_an_implementation_in_the_same_version(self):
        for group, name, version, cve in (
                ('org.apache.shiro', 'shiro', '1.13.0', 'CVE-2026-49268'),
                ('org.springframework.integration', 'spring-integration', '6.5.10', 'CVE-2026-59324')):
            prefix = f'pkg:maven/{group}/{name}-'
            module = [prefix + 'other@' + version, cve]
            owner = [prefix + 'core@' + version, cve, 'IMPLEMENTATION']
            item = module + ['OWNER_ELSEWHERE']
            self.assertEqual([], mod.decisions([module + ['NO_OWNER_IN_GRAPH']]))
            self.assertEqual([], mod.decisions([item, [prefix + 'core@0', cve, 'IMPLEMENTATION']]))
            self.assertEqual([module], mod.decisions([item, owner]))

    def test_integration_absence_requires_complete_agreement(self):
        for cve in ('40987', '47864', '59307'):
            key = ['pkg:maven/org.springframework.integration/spring-integration-mqtt@6.5.10',
                   'CVE-2026-' + cve]
            row = key + ['NO_OWNER_IN_GRAPH']
            self.assertEqual([key], mod.decisions([row]))
            for other in ('IMPLEMENTATION', 'RELATED_MODULE', 'UNVERIFIED'):
                self.assertEqual([], mod.decisions([row, ['pkg:maven/other/file@1', key[1], other]]))

    def test_actuator_starter_has_only_distribution_metadata(self):
        names = ['META-INF/', 'META-INF/MANIFEST.MF', 'META-INF/LICENSE.txt', 'META-INF/NOTICE.txt']
        mod.verify_starter(names)
        for changed in (names[:-1], names + ['extra.class'], names + ['app.jar'], names + [names[0]]):
            with self.assertRaises(ValueError):
                mod.verify_starter(changed)

    def test_starter_requires_direct_same_version_owner_and_keeps_actuator(self):
        prefix = 'pkg:maven/org.springframework.boot/spring-boot-'
        pkg = prefix + 'starter-actuator@3.4.13'
        owner = prefix + 'actuator-autoconfigure@3.4.13'
        for cve in ('CVE-2026-22731', 'CVE-2026-22733'):
            rule = mod.policy()['advisories'][cve]
            self.assertEqual('OTHER_MODULE', mod.classify('spring-boot-starter-actuator', [], rule))
            self.assertEqual('RELATED_MODULE', mod.classify('spring-boot-actuator', [], rule))
            records = [[pkg, cve, 'OWNER_ELSEWHERE'], [owner, cve, 'IMPLEMENTATION']]
            entries = {owner: ['org/springframework/boot/actuate/autoconfigure/security/servlet/EndpointRequest.class']}
            for deps in ([], [owner + '0']):
                with self.assertRaises(ValueError):
                    mod.verify_spring_owners(records, entries, [{'ref': pkg, 'dependsOn': deps}])
            mod.verify_spring_owners(records, entries, [{'ref': pkg, 'dependsOn': [owner]}])
            self.assertEqual([[pkg, cve]], mod.decisions(records))

    def test_spring_exact_owner_paths_and_retained_matches(self):
        rules = mod.policy()['advisories']
        for cve, (candidate, paths) in mod.SPRING_FILES.items():
            if candidate == 'spring-boot-starter-actuator':
                continue
            with self.subTest(cve=cve):
                def package(name):
                    return 'pkg:maven/org.springframework/' + name + '@6.2.19'
                self.assertEqual('OTHER_MODULE', mod.classify(candidate, [], rules[cve]))
                pkg = package(candidate)
                records = [[pkg, cve, 'OWNER_ELSEWHERE']]
                entries = {}
                for owner, path in paths.items():
                    records.append([package(owner), cve, 'IMPLEMENTATION'])
                    entries[package(owner)] = [path]
                mod.verify_spring_owners(records, entries, [])
                self.assertEqual([[pkg, cve]], mod.decisions(records))
                for owner, path in paths.items():
                    name = package(owner)
                    with self.assertRaises(ValueError):
                        mod.verify_spring_owners([r for r in records if r[0] != name], entries, [])
                    for changed in ([], ['different/' + path], [path, path]):
                        with self.assertRaises(ValueError):
                            mod.verify_spring_owners(records, dict(entries, **{name: changed}), [])
                for state in ('UNVERIFIED', 'RELATED_MODULE', 'IMPLEMENTATION'):
                    self.assertEqual([], mod.decisions([[pkg, cve, state]] + records[1:]))

    def test_related_modules_without_class_level_evidence_stay_blocked(self):
        rules = mod.policy()['advisories']
        for cve, artifact in (('47893', 'spring-web'), ('47890', 'spring-webflux'),
                              ('59282', 'spring-web'), ('40973', 'spring-boot-autoconfigure')):
            self.assertEqual('RELATED_MODULE', mod.classify(artifact, [], rules['CVE-2026-' + cve]))

    def test_named_implementation_requires_exact_same_version_and_retained_match(self):
        for cve, group, version, candidate, owner, path in (
                ('CVE-2026-47893', 'org.springframework', '5.3.39', 'spring-web', 'spring-webflux',
                 'org/springframework/web/reactive/socket/server/support/HandshakeWebSocketService.class'),
                ('CVE-2026-40973', 'org.springframework.boot', '3.4.13', 'spring-boot-autoconfigure',
                 'spring-boot', 'org/springframework/boot/system/ApplicationTemp.class')):
            with self.subTest(cve=cve):
                pkg = f'pkg:maven/{group}/{candidate}@{version}'
                impl = f'pkg:maven/{group}/{owner}@{version}'
                files = {pkg: ['Candidate.class'], impl: [path]}
                related = [pkg, cve, 'RELATED_MODULE']
                retained = [impl, cve, 'IMPLEMENTATION']
                records = [related, retained]
                output = mod.attribute_named_spring_files(records, files)
                self.assertEqual([[pkg, cve, 'OWNER_ELSEWHERE'], retained], output)
                self.assertEqual([[pkg, cve]], mod.decisions(output))
                for altered in ([related], [related, retained, retained],
                                [related, [impl, cve, 'UNVERIFIED']],
                                [related, [impl + '.1', cve, 'IMPLEMENTATION']],
                                [related, [impl, 'CVE-2026-00000', 'IMPLEMENTATION']]):
                    with self.assertRaises(ValueError):
                        mod.attribute_named_spring_files(altered, files)
                for changed in ([], [path, path], ['shaded/' + path], [path, 'shaded/' + path]):
                    with self.assertRaises(ValueError):
                        mod.attribute_named_spring_files(records, {pkg: ['Candidate.class'], impl: changed})
                for changed in ([], [path], ['shaded/' + path], ['other/' + path.rsplit('/', 1)[1]]):
                    with self.assertRaises(ValueError):
                        mod.attribute_named_spring_files(records, {pkg: changed, impl: [path]})
                for state in ('IMPLEMENTATION', 'UNVERIFIED', 'NO_OWNER_IN_GRAPH'):
                    original = [[pkg, cve, state], retained]
                    self.assertEqual(original, mod.attribute_named_spring_files(original, files))

    def test_related_record_for_another_advisory_is_not_reclassified(self):
        records = [['pkg:maven/org.springframework/spring-web@6.2.19', 'CVE-2026-59282', 'RELATED_MODULE']]
        self.assertEqual(records, mod.attribute_named_spring_files(records, {}))
        self.assertEqual([], mod.decisions(records))
