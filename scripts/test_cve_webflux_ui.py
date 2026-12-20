"""Only the OpenAPI 3 starter should provide the WebFlux sample's doc.html."""
from pathlib import Path
import unittest
import xml.etree.ElementTree as ET


class WebFluxDocumentationTest(unittest.TestCase):
    def test_openapi_ui_is_not_shadowed_by_swagger_bootstrap_ui(self):
        samples = Path(__file__).resolve().parents[1] / "ddd4j-boot-samples"
        pom = ET.parse(samples / "ddd4j-boot-sample-starter-r2dbc-webflux/pom.xml")
        artifacts = [dep.findtext("{*}artifactId") for dep in pom.findall("./{*}dependencies/{*}dependency")]
        self.assertIn("knife4j-openapi3-webflux-spring-boot-starter", artifacts)
        self.assertNotIn("swagger-bootstrap-ui", artifacts)

    def test_swagger_ui_uses_the_updated_dompurify_bundle(self):
        pom = ET.parse(Path(__file__).resolve().parents[1] / "ddd4j-boot-samples/pom.xml")
        versions = [dep.findtext("{*}version") for dep in
                    pom.findall("./{*}dependencyManagement/{*}dependencies/{*}dependency")
                    if dep.findtext("{*}groupId") == "org.webjars"
                    and dep.findtext("{*}artifactId") == "swagger-ui"]
        self.assertEqual(1, len(versions))
        self.assertGreaterEqual(tuple(map(int, versions[0].split("."))), (5, 36, 0))
