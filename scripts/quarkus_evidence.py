"""Distinguish an old Quarkus distribution CPE from its independently resolved libraries."""
from collections import Counter
import csv
from hashlib import sha256
import json
from pathlib import Path
import re
from zipfile import BadZipFile, ZipFile

from cve_evidence import digest


CONFIG = Path(__file__).resolve().parents[1] / 'config'
QUARKUS = 'cpe:2.3:a:quarkus:quarkus:1.13.7:*:*:*:*:*:*:*'
ARC = 'cpe:2.3:a:arc_project:arc:1.13.7:*:*:*:*:*:*:*'
PRODUCT = 'cpe:2.3:a:quarkus:quarkus:*:*:*:*:*:*:*:*'
PREFIX = 'pkg:maven/io.quarkus'
LAUNCHER = PREFIX + '/quarkus-ide-launcher@'
NETTY = 'pkg:maven/io.netty/netty-codec@4.1.137.Final'
NETTY_ENTRY = 'META-INF/maven/io.netty/netty-codec/pom.xml'
NETTY_DIGEST = '6d389cab868344dfe7299f5aa24f82fc0a2cac0e43fd207dd178b334c27601d8'
ONS = 'pkg:maven/com.aliyun.openservices/ons-client@1.9.7.Final'
# Exact full reactor graph. A newly resolved dependency needs a new review.
GRAPHS = {
    '2.3.x': 'cb35bed6db10114bb442c15281af47eb3c5c2dd8c9bff2c4113c8f0cf1e8a7a0',
    '2.4.x': '2e5f4e48fc0fb36afbcce0535aa752a56c7c922275f7c900f6f26c29ccb7c7f1',
    '2.5.x': 'fb547b2fd353c4360da3500ea0193af16b2b61cc5f64f5f6c685020564cc2bcc',
    '2.6.x': '02a77dcc368b2f971db90ecc8e038b3628ed83565782e8a836c89cb04c6f5ab7',
    '2.7.x': 'c855063fd0ea20b19cdb144ae173986a5323cceaa8f5a09c0f7d5b19a42ecc97',
}
CURRENT = {
    '3.40.1.2': ('04a64a69f62483e2c809a42181d81eadb633906dfd6051957b44ec3cbd5a80f7', '9.7.0'),
    '3.38.2': ('b006e6302a6f2af937fa30e6e6369702971fbd6401b7598e1a41ea746b5ae879', '9.6.0'),
}


def fingerprint(value):
    return sha256(json.dumps(value, sort_keys=True, separators=(',', ':')).encode()).hexdigest()


def software_hash(items):
    return fingerprint(sorted(items, key=fingerprint))


def table(name, key, count):
    path = CONFIG / f'cve-quarkus-{name}.tsv'
    with path.open(encoding='utf-8') as stream:
        rows = list(csv.DictReader(stream, delimiter='\t'))
    result = {r[key]: r for r in rows}
    if len(result) != count or len(rows) != count:
        raise ValueError('Incomplete or ambiguous Quarkus evidence table')
    return result


def advisories():
    return table('advisories', 'cve', 10)


def candidates(purl, ids):
    arc = purl in (PREFIX + '.arc/arc@1.13.7.Final', PREFIX + '/quarkus-arc@1.13.7.Final')
    return sorted(ids) == sorted([QUARKUS, ARC] if arc else [QUARKUS])


def matches(finding, row):
    if finding.get('source') != 'NVD' or finding.get('name') != row['cve']:
        return False
    items = [s['software'] for s in finding.get('vulnerableSoftware', [])]
    target = [s for s in items if s.get('vulnerabilityIdMatched') in ('true', True)]
    expected = {'id': PRODUCT, 'vulnerabilityIdMatched': 'true', row['boundary']: row['version']}
    return (target == [expected] and software_hash(items) == row['software_sha256']
            and not row['product'].startswith('quarkus:')
            and any(s['id'].startswith('cpe:2.3:a:' + row['product'] + ':') for s in items)
            and any(r.get('url') == row['reference'] for r in finding.get('references', [])))


def foreign(name):
    path = '/' + name.lower()
    return (path.endswith(('.jar', '.zip', '.ide-launcher-res'))
            or any(p in path for p in ('/org/jsoup/', '/io/netty/', '/org/gradle/',
                                        '/com/mysql/', '/org/postgresql/', '/com/fasterxml/jackson/')))


def require(condition, message):
    if not condition:
        raise ValueError(message)


def index_files(deps):
    indexed = {}
    for dep in deps:
        for pkg in dep.get('packages', []):
            indexed.setdefault(pkg['id'], []).append(dep)
    return indexed


def verified_file(purl, expected, indexed, paths, repository):
    group, av = purl.removeprefix('pkg:maven/').split('/')
    artifact, version = av.split('@')
    path = repository / group.replace('.', '/') / artifact / version / f'{artifact}-{version}.jar'
    dep, = indexed.get(purl, [])
    require(path.resolve() == path and dep.get('filePath') == str(path) and paths[str(path)] == 1
            and dep.get('fileName') == path.name and dep.get('isVirtual') is False
            and not dep.get('relatedDependencies') and len(dep['packages']) == 1
            and dep.get('sha256') == expected and digest(path) == expected, 'Unverified ' + purl)
    return path


def verify_netty(indexed, carrier):
    dep, = indexed.get(NETTY, [])
    require(dep['filePath'] == str(carrier) + '/' + NETTY_ENTRY and dep.get('sha256') == NETTY_DIGEST
            and len(dep['packages']) == 1 and not dep.get('relatedDependencies')
            and dep.get('isVirtual') is False, 'Unverified shaded Netty')
    with ZipFile(carrier) as jar:
        names = jar.namelist()
        require(names.count(NETTY_ENTRY) == 1 and sha256(jar.read(NETTY_ENTRY)).hexdigest() == NETTY_DIGEST,
                'Unexpected shaded Netty POM')
        for decoder in ('Bzip2Decoder', 'SnappyFrameDecoder'):
            path = 'com/aliyun/openservices/shade/io/netty/handler/codec/compression/' + decoder + '.class'
            require(names.count(path) == 1, 'Missing shaded Netty decoder')


def verify_current(indexed, paths, repository, components):
    """No corrections for current Quarkus. Record the actual launcher payload."""
    purl, = [p for p in indexed if p.startswith(LAUNCHER)]
    require([p for p in components if p.startswith(LAUNCHER)] == [purl], 'Unexpected launcher graph')
    pin, version = CURRENT[purl.split('@')[1]]
    path = verified_file(purl, pin, indexed, paths, repository)
    with ZipFile(path) as jar:
        receipt = 'META-INF/ide-deps/org/gradle/build-receipt.properties.ide-launcher-res'
        names = jar.namelist()
        require(names.count(receipt) == 1 and not any('/org/jsoup/' in n for n in names),
                'Unexpected launcher payload')
        data = jar.read(receipt)
        require(('versionNumber=' + version) in data.decode().splitlines(), 'Unknown Gradle version')
        return dict(status='current', launcher=purl, sha256=pin, gradle=version,
                    receipt_sha256=sha256(data).hexdigest())


def prove(deps, bom, repository):
    indexed = index_files(deps)
    paths = Counter(d.get('filePath') for d in deps)
    components = [c['bom-ref'] for c in bom['components']]
    root = bom['metadata']['component']['bom-ref']
    if not root.startswith('pkg:maven/io.ddd4j.boot/ddd4j-boot@2.'):
        return verify_current(indexed, paths, repository, components)
    line, = [b for b in GRAPHS if root.startswith('pkg:maven/io.ddd4j.boot/ddd4j-boot@' + b + '.')]
    graph = fingerprint([root, sorted(bom['components'], key=lambda c: c['bom-ref']),
                         sorted((t['ref'], sorted(t['dependsOn'])) for t in bom['dependencies'])])
    require(graph == GRAPHS[line], 'Unreviewed reactor dependency graph')
    pins = {p: row['sha256'] for p, row in table('artifacts', 'package', 26).items()
            if p in components}
    quarkus = {p for p in pins if p.startswith(PREFIX)}
    require(len(pins) == 25 and len(quarkus) == 18, 'Unexpected implementation inventory')
    families = {p.partition('@')[0] for p in pins}
    observed = [p for p in indexed if p.startswith((PREFIX, 'pkg:maven/org.gradle'))
                or p.partition('@')[0] in families
                or re.search(r'/(?:gradle(?:-[^@]*)?|jackson-dataformat-cbor|mysql-connector-java|netty)@', p)]
    require(set(observed) == set(pins) | {NETTY}, 'Additional or missing implementation')
    for dep in deps:
        name = dep.get('fileName', '')
        if re.search(r'(?i)(?:^|:)(?:gradle-|quarkus-ide-launcher|jackson-dataformat-cbor|mysql-connector-java)', name):
            raise ValueError('Unreviewed archive ' + name)
        if (re.match(r'^(?:jsoup|postgresql|mysql-connector-j|jackson-databind|netty-codec(?:-compression)?)-[0-9]', name)
                and not any(pkg['id'] in pins for pkg in dep.get('packages', []))):
            raise ValueError('Unreviewed archive ' + name)
    for purl, pin in pins.items():
        path = verified_file(purl, pin, indexed, paths, repository)
        if purl in quarkus:
            with ZipFile(path) as jar:
                require(not any(foreign(n) for n in jar.namelist()), 'Embedded implementation in ' + purl)
        elif purl == ONS:
            verify_netty(indexed, path)
    return dict(status='verified', graph_sha256=graph, jars=pins, shaded={NETTY: NETTY_DIGEST},
                advisory_sha256=digest(CONFIG / 'cve-quarkus-advisories.tsv'),
                artifacts_sha256=digest(CONFIG / 'cve-quarkus-artifacts.tsv'))


def review(deps, bom, repository):
    try:
        return prove(deps, bom, repository)
    except (KeyError, ValueError, OSError, BadZipFile) as exc:
        # Preserve the original findings and allow all other independent checks to run.
        return dict(status='unverified', reason=str(exc))


def selectors(deps, evidence):
    if evidence.get('status') != 'verified':
        return []
    policy = advisories()
    selected = []
    for dep in deps:
        ids = [item['id'] for item in dep.get('packages', [])]
        if len(ids) != 1 or not ids[0].startswith(PREFIX) or ids[0] not in evidence['jars']:
            continue
        if dep.get('sha256') != evidence['jars'][ids[0]]:
            continue
        if not candidates(ids[0], [i['id'] for i in dep.get('vulnerabilityIds', [])]):
            continue
        for finding in dep.get('vulnerabilities', []):
            row = policy.get(finding['name'])
            if row and matches(finding, row):
                selected.append((dep, finding['name']))
    return selected
