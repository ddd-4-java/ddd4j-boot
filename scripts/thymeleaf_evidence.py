"""Verify the two actual Thymeleaf binaries independently of the Spring Boot starter."""
from hashlib import sha256
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from zipfile import ZipFile


VERSION = '3.1.5.RELEASE'
STARTER = 'pkg:maven/org.springframework.boot/spring-boot-starter-thymeleaf@'
PINS = {
    'thymeleaf': {
        'jar': '4011795f8494dd69e764b7709443dd13d3068ba8ac37624f61d7084f4429cbe2',
        'pom': 'f44256f3292e48d8445da0a50e91ce8e87e7505de4cb1325a168dc1d864fffbd',
    },
    'thymeleaf-spring5': {
        'jar': 'a8f07a87168a6d7aafad2e49bb84aee14d1b676b7c5763ad7ecc5c9ff24d050f',
        'pom': 'a6edad968f9af0d5d2c35567f8c0f13cbc2d5900a104c0892baef03331310c13',
    },
    'thymeleaf-spring6': {
        'jar': 'fd5d306052d7aa6769a8ec77778d328e6f7c83af5ac074df38035bbb1e9cd72b',
        'pom': 'b99cc84eb7fe26dd0c6fec00f102986ab051c148c7ad21e9366d1b9a0873dd04',
    },
}
ADVISORIES = {
    'CVE-2026-40477': 'https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-r4v4-5mwr-2fwr',
    'CVE-2026-40478': 'https://github.com/thymeleaf/thymeleaf/security/advisories/GHSA-xjw8-8c5c-9r79',
    'CVE-2023-38286': 'https://github.com/p1n93r/SpringBootAdmin-thymeleaf-SSTI',
}


def relative(artifact, ext):
    return Path('org/thymeleaf') / artifact / VERSION / f'{artifact}-{VERSION}.{ext}'


def purl(artifact):
    return f'pkg:maven/org.thymeleaf/{artifact}@{VERSION}'


def adapter(boot):
    if boot.startswith('2.'):
        return 'thymeleaf-spring5'
    if boot.startswith(('3.', '4.')):
        return 'thymeleaf-spring6'
    raise ValueError('Unknown Spring generation')


def download(path):
    """Use only public Maven Central replicas. prepare() verifies bytes before staging."""
    sources = ('https://repo.maven.apache.org/maven2/',
               'https://maven-central.storage-download.googleapis.com/maven2/',
               'https://repo1.maven.org/maven2/')
    for index, source in enumerate(sources):
        try:
            return subprocess.check_output([
                'curl', '-q', '--fail', '--silent', '--show-error', '--connect-timeout', '10',
                '--max-time', '60', '--retry', '3', '--retry-max-time', '45', source + path.as_posix()])
        except subprocess.CalledProcessError as exc:
            # DNS, connect, partial body, HTTP failure, timeout or broken connection.
            # Never retry invalid certificates or a digest mismatch against another mirror.
            if exc.returncode not in (6, 7, 18, 22, 28, 52, 55, 56) or index == len(sources) - 1:
                raise
            print(f'Central download failed for {path.name}, trying the next public replica')


def prepare(cache, temp, artifact):
    """Only replace a disposable runner cache entry after checking both published files."""
    pins = PINS[artifact]
    folder = (cache / relative(artifact, 'jar')).parent
    if folder.resolve() != folder.absolute():
        raise ValueError('Unexpected cache symlink')
    files = {}
    for ext, expected in pins.items():
        path = relative(artifact, ext)
        cached = cache / path
        if cached.is_symlink():
            raise ValueError('Unexpected file symlink')
        if cached.is_file():
            data = cached.read_bytes()
            digest = sha256(data).hexdigest()
            if digest == expected:
                files[path.name] = data
                continue
            print(f'Unverified cache entry {path.name} {digest}')
        data = download(path)
        if sha256(data).hexdigest() != expected:
            raise ValueError(f'Unexpected Maven Central digest for {path.name}')
        files[path.name] = data
    if all((folder / name).is_file() and (folder / name).read_bytes() == data
           for name, data in files.items()):
        return
    folder.parent.mkdir(parents=True, exist_ok=True)
    stage = Path(tempfile.mkdtemp(dir=folder.parent, prefix='verified-'))
    for name, data in files.items():
        (stage / name).write_bytes(data)
    if folder.exists():
        backup = Path(tempfile.mkdtemp(dir=temp, prefix='unverified-')) / artifact
        shutil.move(folder, backup)
    stage.rename(folder)


def metadata_only(path):
    with ZipFile(path) as archive:
        return sorted(archive.namelist()) == [
            'META-INF/', 'META-INF/LICENSE.txt', 'META-INF/MANIFEST.MF', 'META-INF/NOTICE.txt']


def is_starter_match(rule, finding, target, ids):
    version = rule['package'].removeprefix(STARTER)
    if version not in {'2.3.12.RELEASE', '2.4.13', '2.5.15', '2.6.15', '2.7.18', '3.0.13'}:
        return False
    if rule['package'] != STARTER + version or rule['container'] != rule['package'] or rule['entry'] != '-':
        return False
    suffix = version.replace('.RELEASE', ':release') if version.endswith('.RELEASE') else version + ':*'
    product = f'cpe:2.3:a:thymeleaf:thymeleaf:{suffix}:*:*:*:*:*:*'
    native = f'cpe:2.3:a:vmware:spring_boot:{suffix}:*:*:*:*:*:*'
    if rule['cpe'] != product or len(ids) != 2 or set(ids) != {native, product}:
        return False
    advisory = ADVISORIES.get(finding['name'])
    if not advisory or finding.get('source') != 'NVD':
        return False
    end = (dict(versionEndIncluding='3.1.1') if finding['name'] == 'CVE-2023-38286'
           else dict(versionEndExcluding='3.1.4'))
    expected = dict(id='cpe:2.3:a:thymeleaf:thymeleaf:*:*:*:*:*:*:*:*', vulnerabilityIdMatched='true', **end)
    return (target == expected and any(r.get('url') == advisory for r in finding.get('references', []))
            and rule['implementations'] == f'org.thymeleaf:thymeleaf@{VERSION},org.thymeleaf:{adapter(version)}@{VERSION}')


def connected(starter, edges):
    binding = purl(adapter(starter.removeprefix(STARTER)))
    return binding in edges.get(starter, []) and purl('thymeleaf') in edges.get(binding, [])


def verify_implementations(deps, repository):
    boot = ET.parse(Path(__file__).resolve().parents[1] / 'pom.xml').findtext('{*}properties/{*}spring-boot.version')
    evidence = {}
    for artifact in ('thymeleaf', adapter(boot)):
        prefix = purl(artifact).partition('@')[0] + '@'
        matches = [d for d in deps if any(p['id'].startswith(prefix) for p in d.get('packages', []))]
        jar = repository / relative(artifact, 'jar')
        if len(matches) != 1 or jar.resolve() != jar or not jar.is_file():
            raise ValueError(f'Missing or ambiguous {artifact}')
        dep = matches[0]
        if (dep.get('isVirtual') is not False or dep.get('relatedDependencies')
                or dep.get('filePath') != str(jar) or dep.get('fileName') != jar.name
                or [p['id'] for p in dep['packages']] != [purl(artifact)]
                or dep.get('sha256') != PINS[artifact]['jar']):
            raise ValueError(f'Scanner did not verify the published {artifact} JAR')
        for ext, expected in PINS[artifact].items():
            path = repository / relative(artifact, ext)
            if path.resolve() != path or sha256(path.read_bytes()).hexdigest() != expected:
                raise ValueError(f'Unexpected {artifact} {ext} digest')
        evidence[purl(artifact)] = PINS[artifact]
    return evidence


def proven(starter, dependencies, deps, repository):
    edges = {row['ref']: row.get('dependsOn', []) for row in dependencies}
    if len(edges) != len(dependencies) or not connected(starter, edges):
        return False
    try:
        verify_implementations(deps, repository)
    except (ValueError, OSError):
        # Keep the original matches. The independent coverage step also rejects this inventory.
        return False
    return True


def record_implementations(directory):
    raw = (directory / 'dependency-check-report.json').read_bytes()
    evidence = verify_implementations(json.loads(raw)['dependencies'], Path.home() / '.m2/repository')
    record = dict(report_sha256=sha256(raw).hexdigest(), artifacts=evidence)
    (directory / 'thymeleaf-coverage.json').write_text(json.dumps(record, indent=2) + '\n')


if __name__ == '__main__':
    if os.environ.get('GITHUB_ACTIONS') != 'true' or os.environ.get('DDD4J_RUNNER_ENVIRONMENT') != 'github-hosted':
        raise SystemExit('Cache preparation is restricted to GitHub-hosted runners')
    line = ET.parse('pom.xml').findtext('{*}properties/{*}spring-boot.version')
    for component in ('thymeleaf', adapter(line)):
        prepare(Path.home() / '.m2/repository', Path(os.environ['RUNNER_TEMP']), component)
        print(f'Verified {component} {VERSION} against pinned Maven Central digests')
