"""Check source, packaged, SBOM and Dependency-Check identities for the sample UI."""
from hashlib import sha256
import json
from pathlib import Path
from zipfile import ZipFile


NAME = 'ddd4j-boot-sample-swagger-ui'
MODULE = Path(__file__).resolve().parents[1] / 'ddd4j-boot-samples' / NAME
META = MODULE / 'src/main/resources/META-INF'
WEB = 'resources/webjars/swagger-ui/5.36.0/'
UI = 'pkg:npm/swagger-ui-dist@5.36.0'
PURIFY = 'pkg:npm/dompurify@3.5.1'
MANIFEST = 'cbaa2f4a1eec4750bddf704b11cfdd724217e1021a58d16dd481784c7913fc31'
BUNDLES = {
    'swagger-ui-bundle.js': '7b99eed1fe5939af90800ae356713690f2d1658ac42b355355d543acc0c51ae6',
    'swagger-ui-es-bundle.js': 'ea2972cf429d436f0b88e4b796df3984c8248d7e7b473b9bc6d24fdc3483c188',
}


def check_files():
    manifest = (MODULE / 'SHA256SUMS').read_bytes()
    if sha256(manifest).hexdigest() != MANIFEST:
        raise ValueError('Unexpected Swagger UI manifest')
    expected = {path: digest for digest, path in (line.split() for line in manifest.decode().splitlines())}
    actual = {p.relative_to(META).as_posix(): sha256(p.read_bytes()).hexdigest()
              for p in META.rglob('*') if p.is_file()}
    if actual != expected:
        raise ValueError('Changed UI assets or license notices')
    for name, digest in BUNDLES.items():
        file = META / WEB / name
        if (expected[WEB + name] != digest or b'DOMPurify.version="3.5.1"' not in file.read_bytes()
                or b'DOMPurify 3.5.1' not in file.with_suffix('.js.LICENSE.txt').read_bytes()):
            raise ValueError(f'Unexpected DOMPurify payload: {name}')
    return expected


def check_scan(deps):
    for name, digest in BUNDLES.items():
        hashes = {d.get('sha256') for d in deps if d.get('fileName', '').split(': ')[-1] == name}
        if hashes != {digest}:
            raise ValueError(f'Absent or conflicting Swagger UI scan digest: {name}')


def add_components(components, edges, sample):
    """Identify both bundled packages separately from the local Maven wrapper."""
    check_files()
    for ref, name, version in ((UI, 'swagger-ui-dist', '5.36.0'), (PURIFY, 'dompurify', '3.5.1')):
        components[ref] = {
            'type': 'library', 'bom-ref': ref, 'purl': ref, 'group': 'npm', 'name': name,
            'version': version, 'scope': 'required', 'licenses': [{'license': {'id': 'Apache-2.0'}}],
            'properties': [{'name': 'ddd4j:embedded:' + file + ':sha256', 'value': digest}
                           for file, digest in BUNDLES.items()],
        }
    components[UI]['pedigree'] = {'notes': 'Rebuilt from v5.36.0 with DOMPurify 3.5.1'}
    edges[sample].add(UI)
    edges[UI] = {PURIFY}
    edges[PURIFY] = set()


def check_graph(bom):
    edges = {node['ref']: node['dependsOn'] for node in bom['dependencies']}
    refs = {c['bom-ref'] for c in bom['components']}
    samples = [ref for ref in refs if ref.startswith('pkg:maven/io.ddd4j.boot/' + NAME + '@')]
    if (len(samples) != 1 or not {UI, PURIFY} <= refs or UI not in edges[samples[0]]
            or edges[UI] != [PURIFY] or any(r.startswith('pkg:maven/org.webjars/swagger-ui@') for r in refs)
            or sum(samples[0] in children for children in edges.values()) != 11):
        raise ValueError('Incomplete sample UI graph or old WebJar still resolved')


def verify_resources(directory):
    expected = check_files()
    jars = [p for p in (MODULE / 'target').glob(NAME + '-*.jar')
            if not p.name.endswith(('-sources.jar', '-javadoc.jar', '-tests.jar'))]
    if len(jars) != 1:
        raise ValueError('Require one packaged Swagger UI resource JAR')
    with ZipFile(jars[0]) as jar:
        entries = [p for p in jar.namelist() if not p.endswith('/')
                   and p.startswith(('META-INF/licenses/', 'META-INF/resources/'))]
        if sorted(entries) != sorted('META-INF/' + p for p in expected):
            raise ValueError('Duplicate, missing or unexpected packaged Swagger UI files')
        for entry in entries:
            if sha256(jar.read(entry)).hexdigest() != expected[entry.removeprefix('META-INF/')]:
                raise ValueError(f'Packaged UI differs from manifest: {entry}')
    check_graph(json.loads((directory.parent / 'sbom/ddd4j-sbom.json').read_bytes()))
    report = (directory / 'dependency-check-report.json').read_bytes()
    check_scan(json.loads(report)['dependencies'])
    evidence = dict(report_sha256=sha256(report).hexdigest(), jar_sha256=sha256(jars[0].read_bytes()).hexdigest(),
                    manifest_sha256=MANIFEST, bundles=BUNDLES, components=[UI, PURIFY])
    (directory / 'swagger-coverage.json').write_text(json.dumps(evidence, indent=2) + '\n')
