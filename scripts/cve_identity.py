"""Bind scanner product corrections to exact binaries and reconcile a second scan."""
from collections import Counter
import csv
import json
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET
import zipfile

import module_evidence
import quarkus_evidence as quarkus
import thymeleaf_evidence as thymeleaf
from cve_evidence import digest, evidence, finding_metadata
from dependencies.check_dependencies import ENGINE, validate_scan_report


POLICY = Path(__file__).resolve().parents[1] / 'config/cve-product-identities.tsv'
REPORT = 'dependency-check-report.json'
SERVER = {'org.apache.rocketmq:rocketmq-' + name for name in ('broker', 'controller', 'namesrv', 'all')}


def packages(dep):
    return {item['id'] for item in dep.get('packages', [])}


def runtime_coverage(deps):
    """Require each license-pinned runtime JAR in the actual scanner input."""
    pins = POLICY.with_name('license-runtime-sha256.tsv')
    covered = {}
    for line in pins.read_text(encoding='utf-8').splitlines():
        if not line.strip() or line.startswith('#'):
            continue
        coordinate, _, expected = line.split('\t')
        group, artifact, version = coordinate.split(':')
        purl = f'pkg:maven/{group}/{artifact}@{version}'
        name = f'{artifact}-{version}.jar'
        matches = [d for d in deps if d.get('fileName') == name or purl in packages(d)]
        if len(matches) != 1 or matches[0].get('fileName') != name or purl not in packages(matches[0]):
            raise ValueError(f'Missing or ambiguous runtime scan entry: {coordinate}')
        if not re.fullmatch('[0-9a-f]{64}', expected) or matches[0].get('sha256') != expected:
            raise ValueError(f'Runtime scan digest mismatch: {coordinate}')
        if coordinate in covered:
            raise ValueError(f'Duplicate runtime pin: {coordinate}')
        covered[coordinate] = expected
    if len(covered) != 4:
        raise ValueError('Expected three COLA artifacts and Connector/J')
    return covered


def record_coverage(directory):
    report = directory / REPORT
    deps = json.loads(report.read_bytes())['dependencies']
    covered = runtime_coverage(deps)
    # Keep alerts visible even when an earlier CVSS failure ends validation.
    unscored = []
    for dep in deps:
        for finding in dep.get('vulnerabilities', []):
            if not finding_metadata(finding)['scores']:
                unscored.append(dict(file=dep['fileName'], sha256=dep.get('sha256'),
                                     name=finding['name'], source=finding.get('source'),
                                     severity=finding.get('severity')))
    record = dict(report_sha256=digest(report), jars=covered, unscored=unscored)
    (directory / 'runtime-coverage.json').write_text(json.dumps(record, indent=2) + '\n')


# Each Java product correction must match its non-Java target AND upstream advisory.
OTEL_ADVISORIES = {
    'CVE-2026-24051': ('go', 'go', 'GHSA-9h8m-3fm2-qjrq'),
    'CVE-2026-39883': ('go', 'go', 'GHSA-hfvc-g4fc-pqhx'),
    'CVE-2026-39882': ('go', 'go', 'GHSA-w8rr-5gcm-pp58'),
    'CVE-2026-41178': ('go', 'go', 'GHSA-5wrp-cwcj-q835'),
    'CVE-2026-44967': (r'c\+\+', 'cpp', 'GHSA-5qhm-4rfp-qqvj'),
    'CVE-2026-54285': ('node.js', 'js', 'GHSA-8988-4f7v-96qf'),
}


def java_otel_identity(rule, dep, finding, target):
    advisory = OTEL_ADVISORIES.get(finding['name'])
    if not advisory:
        return False
    platform, project, ghsa = advisory
    expected = f'https://github.com/open-telemetry/opentelemetry-{project}/security/advisories/{ghsa}'
    if not any(ref.get('url') == expected for ref in finding.get('references', [])):
        return False
    if target.get('id') != f'cpe:2.3:a:opentelemetry:opentelemetry:*:*:*:*:*:{platform}:*:*':
        return False
    package = rule['package']
    if not package.startswith(('pkg:maven/io.opentelemetry/', 'pkg:maven/io.opentelemetry.instrumentation/')):
        return False
    if packages(dep) != {package} or rule['container'] != package or rule['entry'] != '-':
        return False
    # The exact versions are checked independently in the SBOM and scan.
    implementations = {item.partition('@')[0] for item in rule['implementations'].split(',')}
    return implementations == {'io.opentelemetry:opentelemetry-api', 'io.opentelemetry:opentelemetry-sdk'}


def exact_versions(container, rule, graph):
    for required in [container, *rule['implementations'].split(',')]:
        ga, sep, version = required.partition('@')
        if not sep or not version or {g for g in graph if g.startswith(ga + '@')} != {required}:
            return False
    return True


def exact_package(dep, package):
    """Only one timestamped spelling of the same Maven SNAPSHOT may coexist."""
    ids = packages(dep)
    if ids == {package}:
        return True
    if package not in ids or len(ids) != 2 or not package.endswith('-SNAPSHOT'):
        return False
    alias, = ids - {package}
    prefix = re.escape(package.removesuffix('SNAPSHOT'))
    return re.fullmatch(prefix + r'[0-9]{8}\.[0-9]{6}-[0-9]+', alias) is not None


def implementation_verified(required, scanned, parents, repository):
    """Resolve an implementation to one exact, independently scanned Maven binary."""
    ga, _, version = required.partition('@')
    if scanned[required] != 1 or any(item.startswith(ga + '@') and item != required for item in scanned):
        return False
    group, artifact = ga.split(':')
    name = f'{artifact}-{version}.jar'
    path = repository / group.replace('.', '/') / artifact / version / name
    dep = parents.get(str(path))
    purl = f'pkg:maven/{group}/{artifact}@{version}'
    if not dep or dep.get('fileName') != name or packages(dep) != {purl} or dep.get('relatedDependencies'):
        return False
    return (repository.resolve() in path.resolve().parents and path.is_file()
            and digest(path) == dep.get('sha256'))


DUBBO = 'pkg:maven/org.apache.dubbo/dubbo@'
DUBBO_JARS = {
    '3.2.17': 'bf9759b2dde62e0b50bc92e678d49480e3b1d296341d0cac8ea29a1bb53dabb6',
    '3.3.6': 'd40260c11f92a400ac8f10569e457eb60c5043f7239091f7f433d3a56722feb2',
}
MUTINY_SHA256 = '468035abda56638307e8dad7d4be3bd818b05725f0559140b32e087be017b83f'
DUBBO_ADVISORIES = {
    'apollo_project:apollo': {
        'CVE-2015-10043': 'https://github.com/abreen/Apollo/commit/6206406630780bbd074aff34f4683fb764faba71',
    },
    'apache:zookeeper': {
        'CVE-2016-5017': 'http://www.openwall.com/lists/oss-security/2016/09/17/3',
        'CVE-2018-8012': 'https://lists.apache.org/thread.html/'
                         'c75147028c1c79bdebd4f8fa5db2b77da85de2b05ecc0d54d708b393%40%3Cdev.zookeeper.apache.org%3E',
        'CVE-2023-44981': 'https://lists.apache.org/thread/wf0yrk84dg1942z1o74kd8nycg6pgm5b',
    },
    'mutiny:mutiny': {
        'CVE-2013-0136': 'http://www.kb.cert.org/vuls/id/701572',
        'CVE-2018-15529': 'https://doddsecurity.com/135/remote-command-execution-on-the-monitoring-appliances/',
        'CVE-2022-37832': 'https://labs.jumpsec.com/advisory-cve-2022-37832-mutiny-network-monitoring-'
                          'appliance-hardcoded-credentials/',
    },
}


def dubbo_identity(rule, finding, target, ids, graph):
    """Only the non-Dubbo product may match the reviewed advisory."""
    version = rule['container'].removeprefix(DUBBO)
    if version not in DUBBO_JARS or rule['jar_sha256'] != DUBBO_JARS[version]:
        return False
    adapter = rule['package'].removeprefix('pkg:maven/org.apache.dubbo/').partition('@')[0]
    if (rule['package'] != f'pkg:maven/org.apache.dubbo/{adapter}@{version}'
            or rule['entry'] != f'META-INF/maven/org.apache.dubbo/{adapter}/pom.xml'):
        return False
    required = f'org.apache.dubbo:dubbo@{version}'
    if adapter == 'dubbo-configcenter-apollo':
        product = 'apollo_project:apollo'
    elif adapter == 'dubbo-mutiny' and version == '3.3.6':
        product = 'mutiny:mutiny'
        required += ',io.smallrye.reactive:mutiny@3.3.0'
    elif adapter in ('dubbo-configcenter-zookeeper', 'dubbo-metadata-report-zookeeper',
                     'dubbo-registry-zookeeper', 'dubbo-remoting-zookeeper-curator5') or (
            version == '3.2.17' and adapter == 'dubbo-remoting-zookeeper'):
        product = 'apache:zookeeper'
    else:
        return False
    if rule['implementations'] != required or any(
            ga.startswith(('org.apache.zookeeper:', 'com.ctrip.framework.apollo:')) for ga in graph):
        return False
    other = f'cpe:2.3:a:{product}:{version}:*:*:*:*:*:*:*'
    if (rule['cpe'] != other or len(ids) != 2
            or set(ids) != {other, f'cpe:2.3:a:apache:dubbo:{version}:*:*:*:*:*:*:*'}
            or target.get('id') != f'cpe:2.3:a:{product}:*:*:*:*:*:*:*:*'):
        return False
    url = DUBBO_ADVISORIES[product].get(finding['name'])
    return (finding.get('source') == 'NVD' and url is not None
            and any(ref.get('url') == url for ref in finding.get('references', [])))


def dubbo_inventory(rule, deps):
    """Check scanner-only and grouped binaries independently of the Maven tree."""
    mutiny = []
    for primary in deps:
        for dep in [primary, *primary.get('relatedDependencies', [])]:
            if (any(p.startswith(('pkg:maven/org.apache.zookeeper/', 'pkg:maven/com.ctrip.framework.apollo/'))
                    for p in packages(dep))
                    or re.search(r'(?:^|[/ ])(?:zookeeper|apollo-client)(?:-.*)?\.jar$', dep.get('fileName', ''))):
                return False
            if 'pkg:maven/io.smallrye.reactive/mutiny@3.3.0' in packages(dep):
                mutiny.append(dep.get('sha256'))
    return 'mutiny:mutiny:' not in rule['cpe'] or mutiny == [MUTINY_SHA256]


AVRO_PROTOBUF = 'pkg:maven/org.apache.avro/avro-protobuf@1.11.4'


def avro_pair(rule, finding, target, ids):
    product = 'cpe:2.3:a:avro_project:avro:1.11.4:*:*:*:*:*:*:*'
    return (finding.get('source') == 'NVD' and finding['name'] == rule['cve'] == 'CVE-2023-37475'
            and rule['package'] == rule['container'] == AVRO_PROTOBUF and rule['entry'] == '-'
            and rule['implementations'] == 'org.apache.avro:avro@1.11.4'
            and rule['cpe'] == product and target == 'cpe:2.3:a:avro_project:avro:*:*:*:*:*:go:*:*'
            and len(ids) == 2 and set(ids) == {product, 'cpe:2.3:a:protobuf:protobuf:1.11.4:*:*:*:*:*:*:*'}
            and any(r.get('url') == 'https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45'
                    for r in finding.get('references', [])))


def adapter_only(path, coordinates):
    if any(k.startswith(('org.apache.zookeeper:', 'com.ctrip.framework.apollo:')) for k in coordinates):
        return False
    with zipfile.ZipFile(path) as jar:
        return not any(name.endswith('.class') and any(marker in '/' + name for marker in (
            '/org/apache/zookeeper/', '/com/ctrip/framework/apollo/', '/io/smallrye/mutiny/'))
            for name in jar.namelist())


def eligible(dep, finding, rule, parents, graph, repository):
    """Missing or ambiguous identity leaves the original match in force."""
    if finding['name'] != rule['cve'] or not exact_package(dep, rule['package']):
        return False
    if dep.get('relatedDependencies') or dep.get('sha256') != rule['scan_sha256']:
        return False
    ids = [item['id'] for item in dep.get('vulnerabilityIds', [])]
    matched = [item['software'] for item in finding.get('vulnerableSoftware', [])
               if item.get('software', {}).get('vulnerabilityIdMatched') in ('true', True)]
    if matched != [json.loads(rule['matched_range'])]:
        return False
    if rule['container'].startswith(DUBBO) or rule['package'] == AVRO_PROTOBUF:
        if dep.get('isVirtual') is not False or len(dep.get('packages', [])) != 1:
            return False
    if rule['container'].startswith(DUBBO):
        if not dubbo_identity(rule, finding, matched[0], ids, graph):
            return False
    elif rule['package'] == AVRO_PROTOBUF:
        if not avro_pair(rule, finding, matched[0].get('id'), ids):
            return False
    elif rule['package'].startswith(thymeleaf.STARTER):
        if (dep.get('isVirtual') is not False or len(dep.get('packages', [])) != 1
                or not thymeleaf.is_starter_match(rule, finding, matched[0], ids)):
            return False
    elif ids != [rule['cpe']]:
        return False
    if 'avro_project:avro:' in rule['cpe'] and rule['package'] != AVRO_PROTOBUF:
        advisory = 'https://github.com/hamba/avro/security/advisories/GHSA-9x44-9pgq-cf45'
        if finding['name'] != 'CVE-2023-37475' or not any(
                r.get('url') == advisory for r in finding.get('references', [])):
            return False
    if 'opentelemetry:opentelemetry:' in rule['cpe']:
        if not java_otel_identity(rule, dep, finding, matched[0]):
            return False
    path = dep.get('filePath', '').partition('.jar')[0] + '.jar'
    parent = parents.get(path)
    if (not parent or parent.get('relatedDependencies') or parent.get('sha256') != rule['jar_sha256']
            or not exact_package(parent, rule['container'])):
        return False
    container = rule['container'].removeprefix('pkg:maven/').replace('/', ':')
    group, coordinate = container.split(':')
    artifact, version = coordinate.split('@')
    expected = repository / group.replace('.', '/') / artifact / version / f'{artifact}-{version}.jar'
    if Path(path) != expected or parent['fileName'] != expected.name:
        return False
    if not exact_versions(container, rule, graph):
        return False
    modules = {g.partition('@')[0] for g in graph}
    if 'apache:rocketmq:' in rule['cpe'] and SERVER.intersection(modules):
        return False
    if 'eclipse:vert.x:' in rule['cpe'] and 'io.vertx:vertx-grpc-server' in modules:
        return False
    if rule['container'].startswith(DUBBO) and (
            dep['filePath'] != str(expected) + '/' + rule['entry'] or not adapter_only(expected, graph)):
        return False
    if rule['package'].startswith(thymeleaf.STARTER) and (
            dep['filePath'] != str(expected) or not thymeleaf.metadata_only(expected)):
        return False
    proof = evidence(dep, repository)
    if proof.get('jar_sha256') != rule['jar_sha256']:
        raise ValueError('Outer JAR changed or unavailable')
    if (proof.get('entry') or '-') != rule['entry']:
        return False
    # An embedded component needs its own hash as well as the outer scan record.
    if rule['entry'] != '-' and proof.get('entry_sha256') != rule['scan_sha256']:
        return False
    if rule['container'].startswith(DUBBO) and any(
            '/zookeeper/' in marker or '/apollo/' in marker for marker in proof['markers']):
        return False
    if any('Controller' in marker or 'GrpcServer' in marker or '/ibatis/' in marker
           or '/mybatisplus/' in marker for marker in proof['markers']):
        return False
    if 'pf4j_project:pf4j:' in rule['cpe'] and (
            rule['implementations'] != 'org.pf4j:pf4j@3.15.0'
            or any('/pf4j/' in marker for marker in proof['markers'])):
        return False
    return True


def inventory(report):
    if report['scanInfo']['engineVersion'] != ENGINE or not report['dependencies']:
        raise ValueError('Incomplete scan or wrong engine')
    dates = {s['name']: s['timestamp'] for s in report['scanInfo']['dataSource']
             if s['name'].startswith('NVD')}
    if not dates.get('NVD API Last Modified'):
        raise ValueError('Missing NVD timestamp')
    files, matches = Counter(), {}
    for dep in report['dependencies']:
        key = (dep.get('fileName'), dep.get('sha256'))
        files[key] += 1
        for item in dep.get('vulnerabilities', []):
            identity = (*key, item['name'])
            if identity in matches:
                raise ValueError('Ambiguous finding')
            matches[identity] = finding_metadata(item)
    return dates, files, matches


def corrections(report):
    return Counter((d.get('fileName'), d.get('sha256'), v['name'])
                   for d in report['dependencies'] for v in d.get('suppressedVulnerabilities', []))


def reconcile(raw, reviewed, approved):
    dates, files, matches = inventory(raw)
    for identity in approved:
        if matches.pop(tuple(identity), None) is None:
            raise ValueError('Correction not present in original report')
    if corrections(reviewed) != corrections(raw) + Counter(map(tuple, approved)):
        raise ValueError('Missing or unexpected product correction in second report')
    if inventory(reviewed) != (dates, files, matches):
        raise ValueError('Changed NVD data, inventory, scores or unexpected difference in findings')


def verified_pf4j(deps):
    prefix = 'pkg:maven/org.pf4j/pf4j@'
    cores = [d for d in deps if any(pkg.startswith(prefix) for pkg in packages(d))
             or d.get('fileName') == 'pf4j-3.15.0.jar']
    return (len(cores) == 1 and cores[0].get('fileName') == 'pf4j-3.15.0.jar'
            and packages(cores[0]) == {prefix + '3.15.0'}
            and cores[0].get('sha256') == 'b56717cb6b864cc6b5a7c04b381861ea874805471bab43e8c6a2fe553aa8973d')


SAMPLE = 'ddd4j-boot-sample-infrastructure-mybatis'
SAMPLE_GROUP = 'io.ddd4j.boot'
MYBATIS_TARGETS = {
    'CVE-2020-26945': ('3.5.6', 'https://github.com/mybatis/mybatis-3/pull/2079'),
    'CVE-2023-25330': ('3.5.3.1', 'https://baomidou.com/reference/about-cve/'),
}


def sample_proof(dep, rule, project):
    """Bind the virtual Maven record to a pinned source POM and this reactor's compiled classes."""
    package = rule['package']
    version = package.partition('@')[2]
    if (package != f'pkg:maven/{SAMPLE_GROUP}/{SAMPLE}@{version}' or not version.endswith('-SNAPSHOT')
            or dep.get('fileName') != f'{SAMPLE_GROUP}:{SAMPLE}:{version}' or dep.get('isVirtual') is not True
            or dep.get('sha256') or dep.get('sha1') or dep.get('relatedDependencies')
            or [item['id'] for item in dep.get('packages', [])] != [package]
            or [item['id'] for item in dep.get('vulnerabilityIds', [])] != [rule['cpe']]):
        return None
    module = project / 'ddd4j-boot-samples' / SAMPLE
    pom = module / 'pom.xml'
    jar = module / 'target' / f'{SAMPLE}-{version}.jar'
    if (dep.get('filePath') != str(pom) or not pom.is_file() or not jar.is_file()
            or pom.resolve() != pom or jar.resolve() != jar or digest(pom) != rule['pom_sha256']):
        return None
    prefix = 'io/ddd4j/boot/sample/trade/infrastructure/mybatis/'
    output = module / 'target/classes'
    classes = {p.relative_to(output).as_posix(): p for p in output.rglob('*.class')}
    if prefix + 'MybatisTradeSession.class' not in classes or not all(k.startswith(prefix) for k in classes):
        return None
    metadata = f'META-INF/maven/{SAMPLE_GROUP}/{SAMPLE}/pom.properties'
    with zipfile.ZipFile(jar) as archive:
        names = archive.namelist()
        if (len(names) != len(set(names)) or metadata not in names
                or any(name.lower().endswith(('.jar', '.zip', '.war')) for name in names)
                or {k for k in names if k.endswith('.class')} != set(classes)):
            return None
        props = [s for s in archive.read(metadata).decode('ascii').splitlines() if s and not s.startswith('#')]
        if sorted(props) != sorted([f'groupId={SAMPLE_GROUP}', f'artifactId={SAMPLE}', f'version={version}']):
            return None
        for name, path in classes.items():
            if (path.resolve() != path or path.stat().st_size != archive.getinfo(name).file_size
                    or path.read_bytes() != archive.read(name)):
                return None
    return dict(package=package, pom_sha256=digest(pom), jar_sha256=digest(jar), classes=len(classes))


def sample_advisory(finding):
    if finding.get('source') != 'NVD' or finding['name'] not in MYBATIS_TARGETS:
        return False
    end, advisory = MYBATIS_TARGETS[finding['name']]
    matched = [v['software'] for v in finding.get('vulnerableSoftware', [])
               if v.get('software', {}).get('vulnerabilityIdMatched') in ('true', True)]
    return (matched == [dict(id='cpe:2.3:a:mybatis:mybatis:*:*:*:*:*:*:*:*',
                             vulnerabilityIdMatched='true', versionEndExcluding=end)]
            and any(r.get('url') == advisory for r in finding.get('references', [])))


def verify_sample_record(original, reviewed, proof):
    if not proof:
        return

    def record(deps):
        entries = [d for d in deps if proof['package'] in packages(d)]
        if len(entries) != 1:
            raise ValueError('Missing or duplicate reactor sample')
        return {key: entries[0].get(key) for key in
                ('isVirtual', 'fileName', 'filePath', 'packages', 'vulnerabilityIds', 'relatedDependencies')}

    if record(original) != record(reviewed):
        raise ValueError('Reactor sample identity changed in second scan')


def review_sample(deps, bom, graph, scanned, parents, repository, xml, approved):
    policy = POLICY.with_name('cve-mybatis-sample.json')
    if not policy.is_file():
        return None
    rule = json.loads(policy.read_bytes())
    package = rule['package']
    module = package.removeprefix('pkg:maven/').replace('/', ':')
    required = ['org.mybatis:mybatis@3.5.19', 'com.baomidou:mybatis-plus-core@' + rule['plus']]
    versions = dict(implementations=','.join(required))
    records = [d for d in deps if any(p.casefold() == package.casefold() for p in packages(d))]
    edges = [edge for edge in bom['dependencies'] if edge['ref'] == package]
    if (len(records) != 1 or len(edges) != 1 or scanned[module] != 1
            or not any(ref.startswith('pkg:maven/io.ddd4j/ddd4j-data-mybatis@') for ref in edges[0]['dependsOn'])
            or not all(exact_versions(module, versions, source) for source in (graph, scanned))
            or not all(implementation_verified(gav, scanned, parents, repository) for gav in required)):
        return None
    dep = records[0]
    proof = sample_proof(dep, rule, POLICY.parent.parent)
    if not proof:
        return None
    before = len(approved)
    for finding in dep.get('vulnerabilities', []):
        name = finding['name']
        if not sample_advisory(finding):
            continue
        # The engine's virtual POM has no SHA-1. Select only its unique, exact PURL and this CVE.
        node = ET.SubElement(xml, 'suppress')
        ET.SubElement(node, 'packageUrl', regex='false', caseSensitive='true').text = package
        ET.SubElement(node, 'cve').text = name
        approved.append([dep['fileName'], None, name])
    if len(approved) == before:
        return None
    return dict(proof, policy=digest(policy), implementations=required)


def derive(root, repository):
    source = root / 'cve' / REPORT
    raw = json.loads(source.read_bytes())
    inventory(raw)
    sbom = root / 'sbom/ddd4j-sbom.json'
    bom = json.loads(sbom.read_bytes())
    if bom.get('bomFormat') != 'CycloneDX' or not bom.get('dependencies'):
        raise ValueError('Full reactor SBOM required')
    graph = {c.get('group', '') + ':' + c['name'] + '@' + c['version'] for c in bom['components']}
    deps = raw['dependencies']
    parents = {}
    for dep in deps:
        path = dep.get('filePath', '')
        if path.endswith('.jar'):
            # Duplicate paths cannot serve as a unique parent for a correction.
            parents[path] = dep if path not in parents else None
    scanned = Counter(pkg.removeprefix('pkg:maven/').replace('/', ':').partition('?')[0]
                      for d in deps for pkg in packages(d) if pkg.startswith('pkg:maven/'))
    verified = {}
    with POLICY.open(encoding='utf-8') as stream:
        rules = list(csv.DictReader(stream, delimiter='\t', quoting=csv.QUOTE_NONE))
    approved = []
    xml = ET.Element('suppressions', xmlns='https://jeremylong.github.io/DependencyCheck/dependency-suppression.1.4.xsd')
    selectors = Counter(d.get('sha1') for d in deps)

    def add_selector(dep, cve):
        # SHA-1 is only the XML selector. Approval requires independent SHA-256 evidence.
        sha1 = dep.get('sha1', '')
        identity = [dep['fileName'], dep['sha256'], cve]
        if not re.fullmatch('[0-9a-f]{40}', sha1) or selectors[sha1] != 1 or identity in approved:
            raise ValueError('Missing, duplicate or ambiguous scanner selector')
        node = ET.SubElement(xml, 'suppress')
        ET.SubElement(node, 'sha1').text = sha1
        ET.SubElement(node, 'cve').text = cve
        approved.append(identity)

    for dep in deps:
        for finding in dep.get('vulnerabilities', []):
            matched = [r for r in rules if eligible(dep, finding, r, parents, graph, repository)]
            if not matched:
                continue
            implementations = matched[0]['implementations'].split(',')
            for required in implementations:
                if required not in verified:
                    verified[required] = implementation_verified(required, scanned, parents, repository)
            if not all(verified[required] for required in implementations):
                continue
            products = {pkg.partition('@')[0] for pkg in scanned}
            cpe = matched[0]['cpe']
            if matched[0]['container'].startswith(DUBBO) and not dubbo_inventory(matched[0], deps):
                continue
            if 'pf4j_project:pf4j:' in cpe and not verified_pf4j(deps):
                continue
            if matched[0]['container'].startswith(DUBBO) or matched[0]['package'] == AVRO_PROTOBUF:
                container = matched[0]['container'].removeprefix('pkg:maven/').replace('/', ':')
                if not exact_versions(container, matched[0], scanned) or scanned[container] != 1:
                    continue
            if 'opentelemetry:opentelemetry:' in cpe:
                container = matched[0]['container'].removeprefix('pkg:maven/').replace('/', ':')
                if not exact_versions(container, matched[0], scanned):
                    continue
            if ('apache:rocketmq:' in cpe and SERVER.intersection(products)) or (
                    'eclipse:vert.x:' in cpe and 'io.vertx:vertx-grpc-server' in products):
                continue
            starter = matched[0]['package']
            if starter.startswith(thymeleaf.STARTER):
                container = starter.removeprefix('pkg:maven/').replace('/', ':')
                if scanned[container] != 1 or not exact_versions(container, matched[0], scanned):
                    continue
                if not thymeleaf.proven(starter, bom['dependencies'], deps, repository):
                    continue
            if len(matched) != 1:
                raise ValueError('Ambiguous correction')
            add_selector(dep, finding['name'])
    distribution = quarkus.review(deps, bom, repository)
    for dep, cve in quarkus.selectors(deps, distribution):
        add_selector(dep, cve)
    modules = module_evidence.review(deps, bom, repository)
    modules['selected'] = []
    for dep, cve in module_evidence.selectors(deps, modules):
        add_selector(dep, cve)
        modules['selected'].append([dep['packages'][0]['id'], cve])
    sample = review_sample(deps, bom, graph, scanned, parents, repository, xml, approved)
    if not approved:
        raise ValueError('No exact product correction applies')
    return xml, dict(report=digest(source), sbom=digest(sbom), policy=digest(POLICY), approved=approved,
                     sample=sample, quarkus=distribution,
                     modules=modules)


def prepare(root, repository):
    xml, record = derive(root, repository)
    dest = root / 'cve-reviewed'
    dest.mkdir(exist_ok=True)
    ET.ElementTree(xml).write(dest / 'exact.xml', encoding='utf-8', xml_declaration=True)
    record['selectors'] = digest(dest / 'exact.xml')
    (dest / 'review.json').write_text(json.dumps(record, indent=2) + '\n')
    print(f'Prepared {len(record["approved"])} exact product checks for an independent scan')


def verify(root):
    dest = root / 'cve-reviewed'
    review = json.loads((dest / 'review.json').read_bytes())
    xml, expected = derive(root, Path.home() / '.m2/repository')
    expected['selectors'] = digest(dest / 'exact.xml')
    if review != expected or (dest / 'exact.xml').read_bytes() != ET.tostring(
            xml, encoding='utf-8', xml_declaration=True):
        raise ValueError('Changed review inputs or selectors')
    raw = json.loads((root / 'cve' / REPORT).read_bytes())
    reviewed = json.loads((dest / REPORT).read_bytes())
    record_coverage(dest)
    verify_sample_record(raw['dependencies'], reviewed['dependencies'], review['sample'])
    reconcile(raw, reviewed, review['approved'])
    stats = dict(reviewed_sha256=digest(dest / REPORT), original=len(inventory(raw)[2]),
                 corrected=len(review['approved']), remaining=len(inventory(reviewed)[2]))
    (dest / 'reconciled.json').write_text(json.dumps(stats, indent=2) + '\n')
    from swagger_resources import verify_resources
    verify_resources(dest)
    bom = json.loads((root / 'sbom/ddd4j-sbom.json').read_bytes())
    second = quarkus.prove(reviewed['dependencies'], bom, Path.home() / '.m2/repository')
    if second != review['quarkus']:
        raise ValueError('Changed Quarkus distribution evidence')
    report = module_evidence.reviewed_evidence(
        reviewed['dependencies'], bom, Path.home() / '.m2/repository', review['modules'])
    if report != {k: v for k, v in review['modules'].items() if k != 'selected'}:
        raise ValueError('Changed module evidence between scans')
    validate_scan_report(dest / REPORT)


if __name__ == '__main__':
    action, directory = sys.argv[1:]
    if action == 'coverage':
        record_coverage(Path(directory))
        from swagger_resources import verify_resources
        verify_resources(Path(directory))
    elif action == 'prepare':
        prepare(Path(directory), Path.home() / '.m2/repository')
    elif action == 'verify':
        verify(Path(directory))
    else:
        raise SystemExit('Expected prepare or verify')
