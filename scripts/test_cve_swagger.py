"""Keep the UI on the sample classpath, with both production bundles scanned."""
import unittest
from pathlib import Path
import xml.etree.ElementTree as ET


SAMPLES = Path(__file__).resolve().parents[1] / 'ddd4j-boot-samples'
MODULE = 'ddd4j-boot-sample-swagger-ui'


class SwaggerResourceTest(unittest.TestCase):
    def test_each_documentation_consumer_replaces_only_the_old_webjar(self):
        consumers = set()
        for path in SAMPLES.glob('*/pom.xml'):
            dependencies = ET.parse(path).findall('./{*}dependencies/{*}dependency')
            ids = [dep.findtext('{*}artifactId') for dep in dependencies]
            for name, dep in zip(ids, dependencies):
                if name in ('springdoc-openapi-ui', 'springdoc-openapi-starter-webmvc-ui',
                            'knife4j-openapi3-spring-boot-starter', 'knife4j-openapi3-webflux-spring-boot-starter'):
                    exclusions = [(item.findtext('{*}groupId'), item.findtext('{*}artifactId'))
                                  for item in dep.findall('./{*}exclusions/{*}exclusion')]
                    self.assertIn(('org.webjars', 'swagger-ui'), exclusions, path)
                    self.assertEqual(1, ids.count(MODULE), path)
                    consumers.add(path)
        self.assertEqual(11, len(consumers))

    def test_pinned_assets_and_scan_hashes(self):
        from swagger_resources import BUNDLES, check_files, check_scan
        check_files()
        deps = [dict(fileName=name, sha256=sha) for name, sha in BUNDLES.items()]
        check_scan(deps)
        for invalid in (deps[:1], [*deps, dict(fileName='swagger-ui-bundle.js', sha256='other')]):
            with self.assertRaises(ValueError):
                check_scan(invalid)

    def test_versionless_spring_resource_mapping(self):
        from swagger_resources import META
        self.assertEqual('swagger-ui.version=5.36.0', (META / 'resources/webjars-locator.properties')
                         .read_text().strip())

    def test_sbom_must_retain_all_edges_and_reject_old_webjar(self):
        from swagger_resources import add_components, check_graph, UI, PURIFY
        key = 'pkg:maven/io.ddd4j.boot/' + MODULE + '@test'
        components, graph = {key: {'bom-ref': key}}, {key: set()}
        add_components(components, graph, key)
        graph.update({str(i): {key} for i in range(11)})
        bom = {'components': list(components.values()),
               'dependencies': [{'ref': ref, 'dependsOn': list(deps)} for ref, deps in graph.items()]}
        check_graph(bom)
        bom['components'].append({'bom-ref': 'pkg:maven/org.webjars/swagger-ui@5.36.0'})
        with self.assertRaises(ValueError):
            check_graph(bom)
        bom['components'].pop()
        node = next(d for d in bom['dependencies'] if d['ref'] == UI)
        node['dependsOn'].remove(PURIFY)
        with self.assertRaises(ValueError):
            check_graph(bom)
