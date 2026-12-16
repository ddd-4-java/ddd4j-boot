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
        self.report_dir = self.root / "quality reports"
        self.report = self.report_dir / "cve/dependency-check-report.json"
        self.trace = self.root / "invocation"
        wrapper = self.root / "mvnw"
        wrapper.write_text("""#!/usr/bin/env bash
set -eu
printf '%s\\n' "$JAVA_HOME" "$(command -v java)" "$@" > invocation
[[ "$NVD_API_KEY" == "offline-cve-test-value" ]]
for arg in "$@"; do
  case "$arg" in
    -DoutputDirectory=*) output="${arg#*=}" ;;
  esac
done
case "${TEST_RESULT:-ok}" in
  no-report) exit 0 ;;
  empty) : > "$output/dependency-check-report.json" ;;
  *) echo '{}' > "$output/dependency-check-report.json" ;;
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
                    "org.owasp:dependency-check-maven:12.2.2:aggregate"):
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
        for outcome in ("no-report", "empty", "blocked"):
            with self.subTest(outcome=outcome):
                self.report.parent.mkdir(parents=True, exist_ok=True)
                self.report.write_text("stale", encoding="utf-8")
                result = self.scan(current, TEST_RESULT=outcome)
                self.assertNotEqual(0, result.returncode)
                self.assertNotIn("[PASS]", result.stdout)
                self.assertTrue(self.trace.exists())
