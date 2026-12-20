"""Record the binaries behind Dependency-Check findings, without changing its verdict."""
import gzip
import hashlib
import json
import os
from pathlib import Path
import zipfile


# Presence is evidence of packaging only, not of runtime reachability.
MARKERS = (
    'org/pf4j/util/Unzip.class',
    'org/pf4j/DefaultPluginManager.class',
    'org/redisson/Redisson.class',
    'org/apache/ibatis/io/Resources.class',
    'com/baomidou/mybatisplus/core/MybatisConfiguration.class',
    'org/apache/shiro/realm/ldap/DefaultLdapRealm.class',
    'org/apache/rocketmq/broker/BrokerController.class',
    'org/apache/rocketmq/namesrv/NamesrvController.class',
    'org/apache/rocketmq/controller/ControllerManager.class',
    'io/vertx/grpc/server/GrpcServer.class',
    'ch/qos/logback/classic/net/SocketReceiver.class',
    'ch/qos/logback/classic/net/SimpleSocketServer.class',
    'ch/qos/logback/core/net/HardenedObjectInputStream.class',
)


def digest(path):
    sha = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b''):
            sha.update(block)
    return sha.hexdigest()


def entry_digest(stream):
    sha = hashlib.sha256()
    size = 0
    for block in iter(lambda: stream.read(1024 * 1024), b''):
        size += len(block)
        if size > 64 * 1024 * 1024:
            raise ValueError('Archive entry exceeds evidence size limit')
        sha.update(block)
    return sha.hexdigest()


def inspect_jar(path, entry, expected):
    outer = digest(path)
    with zipfile.ZipFile(path) as jar:
        scanned, extra = outer, {}
        if entry:
            member, _, leaf = entry.rpartition('/')
            virtual = member.endswith('.gz')
            if virtual and (not leaf or leaf != member.split('/')[-1][:-3] or entry in jar.namelist()):
                raise ValueError(f'Invalid or ambiguous gzip path: {entry}')
            source = member if virtual else entry
            if (jar.namelist().count(source) != 1 or set(entry.split('/')) & {'', '.', '..'}
                    or '\\' in entry):
                raise ValueError(f'Missing, unsafe or ambiguous archive entry: {source}')
            with jar.open(source) as stream:
                scanned = entry_digest(stream)
            if virtual:
                extra = dict(compressed_entry=member, compressed_sha256=scanned)
                with jar.open(member) as stream, gzip.GzipFile(fileobj=stream, mode='rb') as content:
                    scanned = entry_digest(content)
        if scanned != expected:
            raise ValueError(f'Scan digest mismatch for {path.name} {entry}')
        markers = sorted(name for name in jar.namelist() if name.endswith(MARKERS))
    return dict(evidence='EMBEDDED_ENTRY' if entry else 'JAR', jar_sha256=outer,
                entry=entry, entry_sha256=scanned if entry else None, markers=markers, **extra)


def evidence(dep, repository):
    stem, sep, suffix = dep.get('filePath', '').partition('.jar')
    if not sep or (suffix and not suffix.startswith('/')):
        return dict(evidence='NO_JAR')
    path = Path(stem + sep).resolve()
    if repository.resolve() not in path.parents:
        return dict(evidence='OUTSIDE_REPOSITORY')
    if not dep.get('sha256'):
        return dict(evidence='NO_DIGEST')
    return inspect_jar(path, suffix.lstrip('/'), dep['sha256'])


def collect(dependencies, repository):
    rows = []
    hashes = {dep.get('filePath'): dep['sha256'] for dep in dependencies if dep.get('sha256')}
    for dep in dependencies:
        if not dep.get('vulnerabilities'):
            continue
        proof = evidence(dep, repository)
        if proof['evidence'] == 'EMBEDDED_ENTRY':
            outer = dep['filePath'].removesuffix('/' + proof['entry'])
            if outer in hashes and hashes[outer] != proof['jar_sha256']:
                raise ValueError(f"Outer JAR digest mismatch for {dep['fileName']}")
            proof['outer_digest_in_scan'] = outer in hashes
        for finding in dep['vulnerabilities']:
            # One dependency can carry multiple candidate CPEs. Only the
            # scanner's per-vulnerability match flag identifies a matched range.
            ranges = [item['software'] for item in finding.get('vulnerableSoftware', [])
                      if item.get('software', {}).get('vulnerabilityIdMatched') in (True, 'true')]
            rows.append(dict(id=finding['name'], file=dep['fileName'],
                             packages=dep.get('packages', []),
                             candidate_products=dep.get('vulnerabilityIds', []),
                             matched_ranges=ranges,
                             scan_sha256=dep.get('sha256'), **proof))
    return rows


def main():
    root = Path(os.environ['DDD4J_REPORT_DIR'])
    report = root / 'cve/dependency-check-report.json'
    sbom = root / 'sbom/ddd4j-sbom.json'
    rows = collect(json.loads(report.read_bytes())['dependencies'], Path.home() / '.m2/repository')
    result = dict(report_sha256=digest(report), findings=rows)
    # A failed SBOM step must not prevent collection of scanner evidence.
    if sbom.is_file():
        result['sbom_sha256'] = digest(sbom)
    (report.parent / 'binary-evidence.json').write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(f'Recorded evidence for {len(rows)} findings, without waiving any matches')


if __name__ == '__main__':
    main()
