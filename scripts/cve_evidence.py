"""Record the binaries behind Dependency-Check findings, without changing its verdict."""
import gzip
import hashlib
import json
import os
from pathlib import Path
import zipfile
import zlib


# Presence is evidence of packaging only, not of runtime reachability.
MARKERS = (
    'org/apache/zookeeper/ZooKeeper.class',
    'org/apache/zookeeper/server/ZooKeeperServer.class',
    'org/apache/zookeeper/server/quorum/QuorumPeer.class',
    'com/ctrip/framework/apollo/ConfigService.class',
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


# A WebJar gzip resource is a single compressed file, not a ZIP directory.
# Reject oversized input/output rather than producing partial evidence.
MAX_GZIP_BYTES = 16 * 1024 * 1024
MAX_PAYLOAD_BYTES = 64 * 1024 * 1024


def gzip_entry(jar, entry):
    prefix, _, name = entry.partition('.gz/')
    member = prefix + '.gz'
    if (not name or name != prefix.rsplit('/', 1)[-1] or '\\' in entry
            or any(part in ('', '.', '..') for part in entry.split('/'))
            or entry in jar.namelist() or jar.namelist().count(member) != 1):
        raise ValueError(f'Invalid or ambiguous gzip path: {entry}')
    info = jar.getinfo(member)
    if info.file_size > MAX_GZIP_BYTES:
        raise ValueError(f'Oversized gzip member: {member}')
    packed, plain = hashlib.sha256(), hashlib.sha256()
    stream = zlib.decompressobj(16 + zlib.MAX_WBITS)
    remaining = MAX_PAYLOAD_BYTES
    with jar.open(info) as source:
        for chunk in iter(lambda: source.read(65536), b''):
            packed.update(chunk)
            try:
                data = stream.decompress(chunk, remaining + 1)
            except zlib.error as error:
                raise gzip.BadGzipFile(f'Invalid gzip member: {member}') from error
            remaining -= len(data)
            if remaining < 0 or stream.unused_data or stream.unconsumed_tail:
                raise ValueError(f'Oversized or trailing gzip data: {member}')
            plain.update(data)
    if not stream.eof:
        raise ValueError(f'Incomplete gzip member: {member}')
    return plain.hexdigest(), dict(compressed_entry=member, compressed_sha256=packed.hexdigest())


def inspect_jar(path, entry, expected):
    outer = digest(path)
    with zipfile.ZipFile(path) as jar:
        scanned, extra = outer, {}
        if '.gz/' in entry:
            scanned, extra = gzip_entry(jar, entry)
        elif entry:
            if (jar.namelist().count(entry) != 1 or set(entry.split('/')) & {'', '.', '..'}
                    or '\\' in entry):
                raise ValueError(f'Missing, unsafe or ambiguous archive entry: {entry}')
            with jar.open(entry) as stream:
                scanned = entry_digest(stream)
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
        if '.gz/' in suffix:
            raise ValueError('Missing decompressed payload digest')
        return dict(evidence='NO_DIGEST')
    return inspect_jar(path, suffix.removeprefix('/'), dep['sha256'])


def finding_metadata(finding):
    # RetireJS may provide a severity label without a numeric CVSS vector.
    return dict(source=finding.get('source'), severity=finding.get('severity'),
                scores={k: v for k, v in finding.items() if k.lower().startswith('cvss')})


def collect(dependencies, repository):
    rows = []
    hashes = {}
    for row in dependencies:
        hashes.setdefault(row.get('filePath'), []).append(row.get('sha256'))
    for dep in dependencies:
        if not dep.get('vulnerabilities'):
            continue
        proof = evidence(dep, repository)
        if proof['evidence'] == 'EMBEDDED_ENTRY':
            outer = dep['filePath'].removesuffix('/' + proof['entry'])
            if outer in hashes and hashes[outer] != [proof['jar_sha256']]:
                raise ValueError(f"Outer JAR digest mismatch for {dep['fileName']}")
            proof['outer_digest_in_scan'] = outer in hashes
            if 'compressed_entry' in proof:
                member = outer + '/' + proof['compressed_entry']
                if outer not in hashes or (member in hashes and hashes[member] != [proof['compressed_sha256']]):
                    raise ValueError(f"Missing outer JAR or mismatched gzip digest for {dep['fileName']}")
                proof['compressed_digest_in_scan'] = member in hashes
        for finding in dep['vulnerabilities']:
            # One dependency can carry multiple candidate CPEs. Only the
            # scanner's per-vulnerability match flag identifies a matched range.
            ranges = [item['software'] for item in finding.get('vulnerableSoftware', [])
                      if item.get('software', {}).get('vulnerabilityIdMatched') in (True, 'true')]
            rows.append(dict(id=finding['name'], file=dep['fileName'],
                             packages=dep.get('packages', []),
                             candidate_products=dep.get('vulnerabilityIds', []),
                             matched_ranges=ranges,
                             scan_sha256=dep.get('sha256'), **finding_metadata(finding), **proof))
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
    from thymeleaf_evidence import record_implementations
    record_implementations(report.parent)
    if (root / 'cve-reviewed' / report.name).is_file():
        record_implementations(root / 'cve-reviewed')
    print(f'Recorded evidence for {len(rows)} findings, without waiving any matches')


if __name__ == '__main__':
    main()
