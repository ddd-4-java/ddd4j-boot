"""Attribute product-wide matches to actual Spring and Quarkus binaries."""
from collections import Counter
import csv
from zipfile import BadZipFile, ZipFile

from quarkus_evidence import (CONFIG, fingerprint, index_files, require, software_hash,
                               verified_file)


def index(name, fields, count):
    with (CONFIG / f'cve-module-{name}.tsv').open(encoding='utf-8') as source:
        rows = list(csv.DictReader(source, delimiter='\t'))
    result = {tuple(row[f] for f in fields): row for row in rows}
    require(len(result) == len(rows) == count, 'Missing or duplicate module evidence: ' + name)
    if len(fields) == 1:
        return {key[0]: row for key, row in result.items()}
    return result


def policy():
    return dict(graphs=index('graphs', ('graph_sha256',), 11),
                artifacts=index('artifacts', ('package',), 274),
                advisories=index('advisories', ('cve',), 39),
                ranges=index('ranges', ('product', 'version', 'cve'), 85))


def classes(names):
    require(not any(n.lower().endswith(('.jar', '.zip', '.ide-launcher-res')) for n in names),
            'Unexpected embedded archive')
    entries = [name for name in names if name.endswith('.class')]
    require(len(entries) == len(set(entries)), 'Duplicate implementation entry')
    return entries


def classify(artifact, entries, rule):
    for marker in rule['markers'].split(','):
        if marker.startswith('/'):
            if any(marker in '/' + name for name in entries):
                return 'IMPLEMENTATION'
        elif any(name.endswith('/' + marker + '.class') for name in entries):
            return 'IMPLEMENTATION'
    if artifact in rule['modules'].split(','):
        return 'RELATED_MODULE'
    return 'OTHER_MODULE'


def matches(finding, rule, interval):
    if finding.get('source') != 'NVD' or finding['name'] != rule['cve']:
        return False
    items = [s['software'] for s in finding['vulnerableSoftware']]
    selected = [s for s in items if s.get('vulnerabilityIdMatched') in (True, 'true')]
    target = dict(id='cpe:2.3:a:' + rule['product'] + ':*:*:*:*:*:*:*:*', vulnerabilityIdMatched='true')
    target.update(dict(pair.split('=', 1) for pair in interval['interval'].split(',')))
    return selected == [target] and software_hash(items) == interval['software_sha256']


def graph_id(bom):
    return fingerprint([bom['metadata']['component']['bom-ref'],
                        sorted(bom['components'], key=lambda item: item['bom-ref']),
                        sorted((edge['ref'], sorted(edge['dependsOn'])) for edge in bom['dependencies'])])


def inspect_inventory(deps, bom, repository, rules):
    graph = graph_id(bom)
    baseline = rules['graphs'][graph]
    require(baseline['root'] == bom['metadata']['component']['bom-ref'], 'Wrong reactor')
    packages = sorted(c['bom-ref'] for c in bom['components'] if c['bom-ref'] in rules['artifacts'])
    require(len(packages) == int(baseline['packages']) and fingerprint(packages) == baseline['inventory_sha256'],
            'Unverified package set')
    indexed = index_files(deps)
    paths = Counter(d.get('filePath') for d in deps)
    groups = tuple(sorted({p.rsplit('/', 1)[0] + '/' for p in packages}))
    require(sorted(p for p in indexed if p.startswith(groups)) == packages, 'Extra or missing implementation')
    binaries = {}
    for pkg in packages:
        pin = rules['artifacts'][pkg]
        path = verified_file(pkg, pin['sha256'], indexed, paths, repository)
        dep, = indexed[pkg]
        require(sorted(v['id'] for v in dep['vulnerabilityIds']) == pin['candidates'].split(','),
                'Changed product candidates: ' + pkg)
        with ZipFile(path) as jar:
            entries = classes(jar.namelist())
        binaries[pkg] = entries
    return graph, indexed, binaries


PRODUCTS = {'org.springframework': 'spring_framework', 'org.springframework.boot': 'spring_boot',
            'io.quarkus': 'quarkus', 'io.quarkus.arc': 'quarkus'}


def prove(deps, bom, repository):
    rules = policy()
    graph, indexed, binaries = inspect_inventory(deps, bom, repository, rules)
    records = []
    names = {c['name'] for c in bom['components']}
    present = {key: sorted(names.intersection(row['modules'].split(',')))
               for key, row in rules['advisories'].items()}
    for pkg, entries in binaries.items():
        group, gav = pkg.removeprefix('pkg:maven/').split('/')
        artifact, version = gav.split('@')
        dep, = indexed[pkg]
        for finding in dep.get('vulnerabilities', []):
            cve = finding['name']
            if cve not in rules['advisories']:
                continue
            rule = rules['advisories'][cve]
            interval = rules['ranges'].get((PRODUCTS[group], version, cve))
            state = 'UNVERIFIED'
            if interval and matches(finding, rule, interval):
                state = classify(artifact, entries, rule)
            if state == 'OTHER_MODULE':
                state = 'OWNER_ELSEWHERE' if present[cve] else 'NO_OWNER_IN_GRAPH'
            records.append([pkg, cve, state])
    return dict(status='verified', graph=graph, policy=fingerprint(
        [sorted(table.values(), key=fingerprint) for table in rules.values()]),
        modules=present, classes={k: len(v) for k, v in binaries.items()}, records=sorted(records))


def review(deps, bom, repository):
    try:
        ids = policy()['advisories'].keys()
        if not any(v.get('name') in ids for dep in deps for v in dep.get('vulnerabilities', [])):
            return dict(status='no_matches', graph=graph_id(bom), records=[])
        return prove(deps, bom, repository)
    except (KeyError, TypeError, ValueError, OSError, BadZipFile) as exc:
        return dict(status='unverified', reason=str(exc), records=[])
