"""Attribute product-wide matches to the binaries that implement each advisory."""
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
                artifacts=index('artifacts', ('package',), 334),
                advisories=index('advisories', ('cve',), 61),
                ranges=index('ranges', ('product', 'version', 'cve'), 121))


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
        candidates = pin['candidates'].split(',') if pin['candidates'] != 'NONE' else []
        require(sorted(v['id'] for v in dep.get('vulnerabilityIds', [])) == candidates,
                'Changed product candidates: ' + pkg)
        with ZipFile(path) as jar:
            entries = classes(jar.namelist())
        binaries[pkg] = entries
    return graph, indexed, binaries


PRODUCTS = {'org.springframework': 'spring_framework', 'org.springframework.boot': 'spring_boot',
            'org.springframework.security': 'spring_security', 'org.apache.activemq': 'artemis',
            'org.eclipse.jetty': 'jetty', 'org.eclipse.jetty.websocket': 'jetty',
            'org.springframework.integration': 'spring_integration', 'org.apache.shiro': 'shiro',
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
            if interval and matches(finding, rule, interval) and announcement(finding, rule):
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


# Only these separately distributed modules were confirmed absent from the approved graphs.
ABSENT = frozenset({
    'CVE-2026-40972', 'CVE-2026-41838',
    'CVE-2022-0981', 'CVE-2022-4116', 'CVE-2023-1584', 'CVE-2023-4853',
    'CVE-2023-6267', 'CVE-2023-6394', 'CVE-2024-12225', 'CVE-2025-66560',
    'CVE-2026-40988', 'CVE-2026-41707', 'CVE-2026-59270', 'CVE-2026-5795',
    'CVE-2023-50780', 'CVE-2026-27446', 'CVE-2026-49362', 'CVE-2026-49363',
    'CVE-2026-57967', 'CVE-2026-67593',
    'CVE-2026-40987', 'CVE-2026-47864', 'CVE-2026-59307',
    'CVE-2026-39852', 'CVE-2026-50559',
})


def decisions(records):
    """Keep every actual owner, including mixed-version and inconclusive cases."""
    def key(pkg, cve):
        return pkg.rsplit('/', 1)[0], pkg.rsplit('@', 1)[-1], cve

    retained = {(pkg, cve) for pkg, cve, state in records if state == 'IMPLEMENTATION'}
    families = {key(pkg, cve) for pkg, cve in retained}
    uncertain = {cve for _, cve, state in records if state != 'NO_OWNER_IN_GRAPH'}

    def has_owner(pkg, cve):
        group, version, _ = key(pkg, cve)
        # Jetty ships its WebSocket adapters in a different Maven group. Only the
        # exact HTTP parser or digest authentication module can prove ownership.
        if group in ('pkg:maven/org.eclipse.jetty.websocket', 'pkg:maven/org.eclipse.jetty'):
            owner = {'CVE-2026-2332': 'jetty-http', 'CVE-2026-10050': 'jetty-security'}.get(cve)
            return bool(owner and (f'pkg:maven/org.eclipse.jetty/{owner}@{version}', cve) in retained)
        return key(pkg, cve) in families

    return [[pkg, cve] for pkg, cve, state in records
            if (state == 'OWNER_ELSEWHERE' and has_owner(pkg, cve))
            or (state == 'NO_OWNER_IN_GRAPH' and cve in ABSENT and cve not in uncertain)]


def announcement(finding, rule):
    scores = {k: v for k, v in finding.items() if k.lower().startswith('cvss')}
    return (finding.get('source') == 'NVD' and finding.get('name') == rule['cve']
            and any(r.get('url') == rule['scan_reference'] for r in finding.get('references', []))
            and fingerprint([finding.get('description'), scores]) == rule['notice_sha256'])


def selectors(deps, proof):
    if proof['status'] != 'verified':
        return []
    rules = policy()
    graph = rules['graphs'].get(proof['graph'])
    require(graph is not None, 'Missing module graph')
    if fingerprint(proof['records']) != graph['records_sha256']:
        return []
    selected = []
    indexed = index_files(deps)
    for pkg, cve in decisions(proof['records']):
        dep, = indexed[pkg]
        require(dep['sha256'] == rules['artifacts'][pkg]['sha256'], 'Changed implementation')
        finding, = [v for v in dep['vulnerabilities'] if v['name'] == cve]
        rule = rules['advisories'][cve]
        require(announcement(finding, rule), 'Unverified advisory')
        selected.append((dep, cve))
    return selected


def reviewed_evidence(deps, bom, repository, expected):
    """Recheck the actual second-scan files, including only our exact reviewed CVE records."""
    if not expected['selected']:
        return review(deps, bom, repository)
    pending = {tuple(pair) for pair in expected['selected']}
    restored = []
    for dep in deps:
        alerts = list(dep.get('vulnerabilities', []))
        for v in dep.get('suppressedVulnerabilities', []):
            ids = [p['id'] for p in dep.get('packages', [])]
            if len(ids) == 1 and (ids[0], v['name']) in pending:
                alerts.append(v)
                pending.remove((ids[0], v['name']))
        restored.append(dict(dep, vulnerabilities=alerts))
    require(not pending, 'Missing exact module correction in second scan')
    return review(restored, bom, repository)
