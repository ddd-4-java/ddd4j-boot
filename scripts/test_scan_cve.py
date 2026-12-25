"""离线验证 CVE 脚本的 Java 选择、发布门禁参数及错误传播。"""

from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


SCRIPT = Path(__file__).with_name("scan-cve.sh")
SENTINEL = "offline-cve-test-value"


class ScanCveTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name).resolve()
        (self.root / "scripts").mkdir()
        shutil.copyfile(SCRIPT, self.root / "scripts/scan-cve.sh")
        # Shell fixture isolates Maven invocation. IdentityTest checks the real coverage logic.
        (self.root / "scripts/cve_identity.py").write_text(
            "import sys\nassert sys.argv[1] == 'coverage'\n")
        dependencies = self.root / "scripts/dependencies"
        dependencies.mkdir()
        shutil.copy(SCRIPT.parent / "dependencies/check_dependencies.py", dependencies)
        self.report_dir = self.root / "quality reports"
        self.report = self.report_dir / "cve/dependency-check-report.json"
        self.trace = self.root / "invocation"
        wrapper = self.root / "mvnw"
        wrapper.write_text("""#!/usr/bin/env bash
set -eu
[[ "${MAVEN_OPTS:-}" == *"-Danalyzer.dependencybundling.enabled=false"* ]] || exit 45
printf '%s\\n' "$JAVA_HOME" "$(command -v java)" "$@" > invocation
if [[ "$*" == *"-DautoUpdate=false"* ]]; then
  [[ -z "${NVD_API_KEY:-}" ]]
  [[ "$*" == *"-DfailBuildOnCVSS=7"* && "$*" == *"-DfailBuildOnUnusedSuppressionRule=true"* ]]
else
  [[ "$NVD_API_KEY" == "offline-cve-test-value" ]]
fi
for arg in "$@"; do
  case "$arg" in
    -DoutputDirectory=*) output="${arg#*=}" ;;
  esac
done
echo attempt >> attempts
case "${TEST_RESULT:-ok}" in
  transient|persistent)
    if [[ "$TEST_RESULT" == persistent || ! -f retried ]]; then
      touch retried
      echo "NVD Returned Status Code: ${TEST_STATUS:-503}" >&2
      exit 31
    fi ;;
  threshold|engine-error)
    if [[ "$output" == */cve ]]; then
      echo "raw" > "$output/dependency-check-report.json"
      echo "[ERROR] Failed to execute goal org.owasp:dependency-check-maven:13.1.0:aggregate"
      if [[ "$TEST_RESULT" == threshold ]]; then
        echo "[ERROR] CVSS score greater than or equal to '7.0'"
      fi
      exit 1
    fi
    exit "${SECOND_EXIT:-0}" ;;
  forbidden) echo "NVD Returned Status Code: 403" >&2; exit 32 ;;
  finding) echo "NVD Returned Status Code: ${TEST_STATUS:-503}" >&2; echo '{}' > "$output/dependency-check-report.json"; exit 19 ;;
esac
case "${TEST_RESULT:-ok}" in
  no-report) exit 0 ;;
  empty) : > "$output/dependency-check-report.json" ;;
  empty-json) echo '{}' > "$output/dependency-check-report.json" ;;
  *) echo '{"scanInfo":{"engineVersion":"13.1.0","dataSource":[{"name":"NVD API Last Modified","timestamp":"2026-12-19T00:00:00Z"}]},"dependencies":[{"fileName":"a.jar"}]}' > "$output/dependency-check-report.json" ;;
esac
if [[ "${TEST_RESULT:-ok}" == "blocked" ]]; then exit 19; fi
""", encoding="utf-8")
        wrapper.chmod(0o755)

    def jdk(self, version):
        home = self.root / ("jdk " + version)
        java = home / "bin/java"
        java.parent.mkdir(parents=True, exist_ok=True)
        java.write_text(
            "#!/usr/bin/env bash\n"
            "test \"$1\" = -version || exit 22\n"
            "echo 'Picked up JAVA_TOOL_OPTIONS: test' >&2\n"
            f"echo 'openjdk version \"{version}\"' >&2\n",
            encoding="utf-8")
        java.chmod(0o755)
        return str(home)

    def scan(self, current, **options):
        env = {
            "PATH": current + "/bin:/usr/bin:/bin",
            "JAVA_HOME": current,
            "DDD4J_REPORT_DIR": str(self.report_dir),
            "DDD4J_ENABLE_CVE_SCAN": "true",
            "NVD_API_KEY": SENTINEL,
            **options,
        }
        result = subprocess.run(["bash", "scripts/scan-cve.sh"], cwd=self.root, env=env,
                                capture_output=True, text=True, timeout=10)
        self.assertNotIn(SENTINEL, result.stdout + result.stderr)
        if self.trace.exists():
            self.assertNotIn(SENTINEL, self.trace.read_text(encoding="utf-8"))
        return result

    def test_scan_uses_release_profile_and_environment_variable(self):
        result = self.scan(self.jdk("17.0.12"))
        self.assertEqual(0, result.returncode, result.stderr)
        args = self.trace.read_text(encoding="utf-8").splitlines()[2:]
        for arg in ("-Pddd4j-release-cve", "-DnvdApiKeyEnvironmentVariable=NVD_API_KEY",
                    "-DfailBuildOnCVSS=7", "-Dformat=ALL",
                    "-DoutputDirectory=" + str(self.report.parent),
                    "org.owasp:dependency-check-maven:13.1.0:aggregate"):
            self.assertIn(arg, args)
        self.assertFalse(any(a.startswith("-DnvdApiKey=") for a in args))

    def test_java8_prefers_explicit_scanner_home(self):
        chosen = self.jdk("17.0.13")
        result = self.scan(self.jdk("1.8.0_432"), DDD4J_CVE_JAVA_HOME=chosen,
                           JAVA_HOME_17_X64=self.jdk("17.0.12"))
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([chosen, chosen + "/bin/java"], self.trace.read_text().splitlines()[:2])

    def test_java8_uses_runner_jdk_if_no_explicit_home(self):
        chosen = self.jdk("17.0.12")
        result = self.scan(self.jdk("1.8.0_432"), JAVA_HOME_17_X64=chosen)
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertEqual([chosen, chosen + "/bin/java"], self.trace.read_text().splitlines()[:2])

    def test_java8_rejects_missing_or_unsupported_scanner_jdk(self):
        current = self.jdk("1.8.0_432")
        for home in ("", str(self.root / "missing"), current):
            with self.subTest(home=home):
                result = self.scan(current, DDD4J_CVE_JAVA_HOME=home)
                self.assertNotEqual(0, result.returncode)
                self.assertFalse(self.trace.exists())

    def test_java17_and_java21_keep_current_jdk(self):
        for version in ("17.0.12", "21.0.4"):
            with self.subTest(version=version):
                current = self.jdk(version)
                result = self.scan(current, DDD4J_CVE_JAVA_HOME=self.jdk("17.0.13"))
                self.assertEqual(0, result.returncode, result.stderr)
                self.assertEqual([current, current + "/bin/java"], self.trace.read_text().splitlines()[:2])

    def test_disabled_or_missing_key_never_invokes_maven(self):
        current = self.jdk("1.8.0_432")
        self.assertEqual(0, self.scan(current, DDD4J_ENABLE_CVE_SCAN="false", NVD_API_KEY="").returncode)
        self.assertNotEqual(0, self.scan(current, NVD_API_KEY="").returncode)
        self.assertFalse(self.trace.exists())

    def test_failures_and_stale_or_empty_reports_cannot_pass(self):
        current = self.jdk("17.0.12")
        for outcome in ("no-report", "empty", "empty-json", "blocked"):
            with self.subTest(outcome=outcome):
                self.report.parent.mkdir(parents=True, exist_ok=True)
                self.report.write_text("stale", encoding="utf-8")
                result = self.scan(current, TEST_RESULT=outcome)
                self.assertNotEqual(0, result.returncode)
                self.assertNotIn("[PASS]", result.stdout)
                self.assertTrue(self.trace.exists())

    def test_explicit_cache_and_delay_reach_wrapper(self):
        directory = self.root / "NVD data"
        result = self.scan(self.jdk("17.0.12"), DDD4J_CVE_DATA_DIRECTORY=str(directory))
        self.assertEqual(0, result.returncode, result.stderr)
        args = self.trace.read_text().splitlines()
        self.assertIn("-DdataDirectory=" + str(directory), args)
        self.assertIn("-DnvdApiDelay=16000", args)
        self.assertTrue(directory.is_dir())

    def test_only_reportless_transient_nvd_failures_retry_once(self):
        home = self.jdk("17.0.12")
        delay = Path(home) / "bin/sleep"
        delay.write_text("#!/bin/sh\necho \"$1\" >> delays\n", encoding="utf-8")
        delay.chmod(0o755)
        for status in ("503", "522"):
            (self.root / "retried").unlink(missing_ok=True)
            for outcome, expected, count in [
                    ("transient", 0, 2), ("persistent", 31, 2),
                    ("forbidden", 32, 1), ("finding", 19, 1), ("blocked", 19, 1)]:
                with self.subTest(status=status, outcome=outcome):
                    attempts = self.root / "attempts"
                    attempts.write_text("")
                    result = self.scan(home, TEST_RESULT=outcome, TEST_STATUS=status,
                                       DDD4J_CVE_DATA_DIRECTORY=str(self.root / "data"))
                    self.assertEqual(expected, result.returncode, result.stderr)
                    self.assertEqual(count, len(attempts.read_text().splitlines()))
        self.assertEqual(["60"] * 4, (self.root / "delays").read_text().splitlines())

    def test_only_threshold_failure_can_trigger_separate_scan(self):
        stub = self.root / "scripts/cve_identity.py"
        stub.write_text("""import sys
from pathlib import Path
dest = Path(sys.argv[2]) / 'cve-reviewed'
if sys.argv[1] == 'coverage':
    sys.exit(0)
if sys.argv[1] == 'prepare':
    dest.mkdir(exist_ok=True)
    (dest / 'exact.xml').write_text('fixture')
else:
    assert sys.argv[1] == 'verify'
    (dest / 'verified').touch()
""")
        home = self.jdk("17.0.12")
        self.assertNotEqual(0, self.scan(home, TEST_RESULT="engine-error").returncode)
        self.assertFalse((self.report_dir / "cve-reviewed/exact.xml").exists())
        for code in (0, 17):
            with self.subTest(code=code):
                result = self.scan(home, TEST_RESULT="threshold", SECOND_EXIT=str(code),
                                   DDD4J_CVE_DATA_DIRECTORY=str(self.root / "nvd"))
                self.assertEqual(code, result.returncode, result.stderr)
                self.assertEqual("raw", self.report.read_text().strip())
                reviewed = self.report_dir / "cve-reviewed"
                self.assertTrue((reviewed / "verified").exists())
                self.assertIn("-DsuppressionFiles=" + str(reviewed / "exact.xml"), self.trace.read_text())
                self.assertIn("-Dodc.outputDirectory=" + str(reviewed), self.trace.read_text())

    def test_runtime_coverage_failure_cannot_pass_or_trigger_review(self):
        (self.root / "scripts/cve_identity.py").write_text("raise SystemExit(41)\n")
        for outcome in ("ok", "threshold"):
            result = self.scan(self.jdk("17.0.12"), TEST_RESULT=outcome)
            self.assertEqual(41, result.returncode)
            self.assertNotIn("[PASS]", result.stdout)
            self.assertFalse((self.report_dir / "cve-reviewed").exists())
