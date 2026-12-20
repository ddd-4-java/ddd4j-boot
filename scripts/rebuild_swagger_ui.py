"""Rebuild the sample's Swagger UI from the upstream tag with Node 24.18.0 and npm 12.2.0."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import tarfile
import tempfile
from urllib.request import urlopen


SOURCE = 'https://codeload.github.com/swagger-api/swagger-ui/tar.gz/refs/tags/v5.36.0'
SOURCE_SHA256 = 'b37bd2e8946014d372f3d1cf5f9b5ead0f64f45121c8de825d58d8996d4834d7'
INTEGRITY = 'sha512-9fRTM0QJhaSDzR2y4Ym59AW3J3wvNIsQrFQmDilCsExEA/Daks2t5UXh75tE38PB7v8S2/3+JP1UT89Zo9YvEg=='
MODULE = Path(__file__).resolve().parents[1] / 'ddd4j-boot-samples/ddd4j-boot-sample-swagger-ui'
META = MODULE / 'src/main/resources/META-INF'


def build(source):
    lock = source / 'package-lock.json'
    packages = json.loads(lock.read_bytes())
    entry = packages['packages']['node_modules/dompurify']
    if entry['version'] != '3.4.17':
        raise ValueError('Unexpected upstream DOMPurify')
    entry.update(version='3.5.1', resolved='https://registry.npmjs.org/dompurify/-/dompurify-3.5.1.tgz',
                 integrity=INTEGRITY)
    lock.write_text(json.dumps(packages), encoding='utf-8')
    # Pin build metadata independently of the checkout and local clock.
    config = source / 'webpack/_config-builder.js'
    config.write_text(config.read_text().replace(
        'new Date().toUTCString()', 'new Date("2026-11-23T00:00:00Z").toUTCString()').replace(
        'const gitInfo = getRepoInfo()', 'const gitInfo = {hash: "v5.36.0+dompurify.3.5.1", dirty: true}'))
    subprocess.run(['npm', 'ci', '--ignore-scripts', '--no-audit', '--no-fund', '--fetch-retries=2',
                    '--registry=https://registry.npmjs.org'], cwd=source, check=True)
    for script in ('build:bundle', 'build:es:bundle'):
        subprocess.run(['npm', 'run', script], cwd=source, check=True)


def export(source, write):
    assets = {META / 'resources/webjars/swagger-ui/5.36.0' / p.name: p for p in (source / 'dist').iterdir()
              if p.is_file() and not p.name.startswith('log.')}
    for path in ('LICENSE', 'NOTICE', 'node_modules/dompurify/LICENSE', 'node_modules/dompurify/LICENSE-MPL'):
        prefix = 'DOMPurify-' if '/' in path else 'SwaggerUI-'
        assets[META / 'licenses' / (prefix + Path(path).name)] = source / path
    # Spring's LiteWebJarsResourceResolver reads version metadata independently of Maven coordinates.
    assets[META / 'resources/webjars-locator.properties'] = None
    for target, original in sorted(assets.items()):
        data = original.read_bytes() if original else b'swagger-ui.version=5.36.0\n'
        if 'LICENSE' in target.name:
            # Keep the full notices, normalizing trailing spaces in license text only.
            data = b'\n'.join(line.rstrip() for line in data.split(b'\n'))
        if write:
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(data)
        if target.read_bytes() != data:
            raise ValueError(f'Rebuild differs from {target.name}')
        print(hashlib.sha256(data).hexdigest(), target.relative_to(META))


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--archive', type=Path, help='Local v5.36.0 source tar.gz')
    parser.add_argument('--write', action='store_true', help='Replace checked-in assets instead of comparing')
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as work:
        archive = Path(work) / 'upstream.tar.gz'
        if args.archive:
            archive.write_bytes(args.archive.read_bytes())
        else:
            with urlopen(SOURCE, timeout=120) as response:
                archive.write_bytes(response.read())
        if hashlib.sha256(archive.read_bytes()).hexdigest() != SOURCE_SHA256:
            raise SystemExit('Unexpected Swagger UI archive')
        with tarfile.open(archive) as tar:
            tar.extractall(work, filter='data')
        directory = Path(work) / 'swagger-ui-5.36.0'
        build(directory)
        export(directory, args.write)
