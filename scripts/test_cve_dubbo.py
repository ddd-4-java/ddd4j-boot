"""A second product must never widen the general single-candidate policy."""
import csv
import json
import unittest

import cve_identity as identity


class DubboAdapterTest(unittest.TestCase):
    def setUp(self):
        with identity.POLICY.open(encoding='utf-8') as stream:
            pins = csv.DictReader(stream, delimiter='\t', quoting=csv.QUOTE_NONE)
            self.pins = [r for r in pins if r['container'].startswith('pkg:maven/org.apache.dubbo/dubbo@')]
        self.assertEqual(16, len(self.pins))
        self.pin = next(r for r in self.pins if r['cve'] == 'CVE-2016-5017')
        self.version = self.pin['container'].split('@')[1]
        self.dubbo = f'cpe:2.3:a:apache:dubbo:{self.version}:*:*:*:*:*:*:*'
        self.finding = dict(name=self.pin['cve'], source='NVD',
                            references=[dict(url='http://www.openwall.com/lists/oss-security/2016/09/17/3')])
        self.target = json.loads(self.pin['matched_range'])

    def allowed(self, ids=None, graph=(), **changes):
        return identity.dubbo_identity(dict(self.pin, **changes), self.finding, self.target,
                                       ids if ids is not None else [self.dubbo, self.pin['cpe']], graph)

    def test_only_two_distinct_candidates_with_one_non_dubbo_target(self):
        self.assertTrue(self.allowed([self.pin['cpe'], self.dubbo]))
        for ids in ([], [self.dubbo], [self.pin['cpe']], [self.dubbo] * 2,
                    [self.dubbo, self.pin['cpe'], self.pin['cpe']], [self.dubbo, 'other']):
            self.assertFalse(self.allowed(ids))
        self.target['id'] = 'cpe:2.3:a:apache:dubbo:*:*:*:*:*:*:*:*'
        self.assertFalse(self.allowed())

    def test_implementation_or_unbound_advisory_blocks(self):
        for ga in ('org.apache.zookeeper:zookeeper@3.3.6', 'com.ctrip.framework.apollo:apollo-client@2.0'):
            self.assertFalse(self.allowed(graph={ga}))
        self.assertFalse(self.allowed(entry='META-INF/other/pom.xml'))
        self.assertFalse(self.allowed(implementations=''))
        self.assertFalse(self.allowed(package=self.pin['container']))
        self.finding['source'] = 'other'
        self.assertFalse(self.allowed())
        self.finding['source'] = 'NVD'
        self.finding['references'] = []
        self.assertFalse(self.allowed())
        self.finding['name'] = 'CVE-2019-0201'
        self.assertFalse(self.allowed(cve=self.finding['name']))

    def test_other_product_in_related_scan_entry_denies_correction(self):
        dep = dict(relatedDependencies=[dict(packages=[dict(id='pkg:maven/org.apache.zookeeper/zookeeper@3')])])
        self.assertFalse(identity.dubbo_inventory(self.pin, [dep]))
        dep = dict(fileName='zookeeper-3.3.6.jar')
        self.assertFalse(identity.dubbo_inventory(self.pin, [dep]))
