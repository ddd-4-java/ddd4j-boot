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
