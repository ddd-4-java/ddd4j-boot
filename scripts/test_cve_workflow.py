"""验证许可证失败不会阻断 CVE 取证，扫描凭据只提供给扫描进程。"""
from pathlib import Path
import unittest


WORKFLOW = Path(__file__).resolve().parents[1] / ".github/workflows/verify.yml"


class CveWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.workflow = WORKFLOW.read_text(encoding="utf-8")
        self.job = self.workflow.split("\n  supply-chain-reports:\n", 1)[1].split(
            "\n  infrastructure-integration:\n", 1)[0]
        self.steps = self.job.split("\n      - name: ")

    def step(self, name):
        step, = [item for item in self.steps if item.startswith(name + "\n")]
        return step

    def test_spring_floor_survives_license_failure_and_does_not_skip_nvd(self):
        step = self.step("Check Spring release baselines")
        self.assertLess(self.steps.index(self.step("Enforce published dependency license policy")),
                        self.steps.index(step))
        self.assertLess(self.steps.index(step), self.steps.index(self.step("Run NVD CVE scan")))
        self.assertIn("if: ${{ !cancelled() && steps.reactor_install.outcome == 'success' }}", step)
        self.assertIn('python3 -B scripts/verify_spring_release.py --sbom "$DDD4J_REPORT_DIR/sbom/ddd4j-sbom.json"', step)
        self.assertNotIn("||", step)

    def test_license_failure_does_not_skip_scan(self):
        scan, = [item for item in self.steps if "./scripts/scan-cve.sh" in item]
        policy = self.step("Enforce published dependency license policy")
        self.assertIn("run: ./scripts/verify-license-policy.sh\n", policy + "\n")
        self.assertIn("id: reactor_install", self.step("Install reactor artifacts for plugin resolution"))
        self.assertLess(self.steps.index(policy), self.steps.index(scan))
        self.assertIn("if: ${{ !cancelled() && steps.reactor_install.outcome == 'success' }}\n", scan)
        self.assertIn("DDD4J_ENABLE_CVE_SCAN: 'true'", scan)
        self.assertIn("run: ./scripts/scan-cve.sh\n", scan + "\n")
        self.assertNotIn("continue-on-error", self.job)

    def test_scanner_and_cache_share_the_same_directory(self):
        directory = "${{ runner.temp }}/dependency-check-data"
        scan = self.step("Run NVD CVE scan")
        self.assertIn("DDD4J_CVE_DATA_DIRECTORY: " + directory, scan)
        self.assertNotIn("MAVEN_ARGS:", scan)
        self.assertIn("nvd-13.1.0-", self.step("Save Dependency-Check data"))
        self.assertIn("13.1.0", self.step("Require a populated CVE report"))
        for action in ("Restore", "Save"):
            self.assertIn("path: " + directory, self.step(action + " Dependency-Check data"))

    def test_only_scanner_receives_key(self):
        secret = "NVD_API_KEY: ${{ secrets.NVD_API_KEY }}"
        self.assertEqual(1, self.workflow.count(secret))
        scan, = [item for item in self.steps if "./scripts/scan-cve.sh" in item]
        self.assertIn(secret, scan)
        self.assertNotIn("env.NVD_API_KEY", self.job)

    def test_evidence_survives_either_gate_failing(self):
        archive = self.step("Archive release quality reports")
        self.assertIn("if: ${{ always() }}", archive)
        self.assertIn("if-no-files-found: error", archive)
        self.assertIn("path: target/release-quality", archive)
        self.assertIn("!cancelled()", self.step("Verify reports did not write generated files to source control"))
        self.assertIn("dependency-check-report.json", self.job)
        self.assertIn("steps.cve.outcome", self.job)

    def test_comparison_cannot_replace_or_overwrite_the_original_scan(self):
        compare = self.step("Compare Dependency-Check 12.2.2")
        self.assertIn("steps.cve_report.outcome == 'success'", compare)
        self.assertIn("github.event_name == 'push'", compare)
        self.assertIn("[odc-compare]", compare)
        self.assertNotIn("secrets.", compare)
        self.assertIn("dependency-check-maven:12.2.2:aggregate", compare)
        self.assertIn("-DautoUpdate=false", compare)
        self.assertIn("-DfailBuildOnCVSS=7", compare)
        self.assertIn('cp -R "$RUNNER_TEMP/dependency-check-data" "$copy"', compare)
        self.assertIn('-DdataDirectory="$copy"', compare)
        self.assertIn('DDD4J_REPORT_DIR/comparison-12.2.2', compare)
        self.assertLess(self.steps.index(self.step("Save Dependency-Check data")), self.steps.index(compare))
        self.assertLess(self.steps.index(compare), self.steps.index(self.step("Archive release quality reports")))


if __name__ == "__main__":
    unittest.main()
