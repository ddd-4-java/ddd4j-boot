"""在不访问宿主 Docker 数据的情况下复现启动脚本清理超时。"""
import runpy
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import Mock, patch


class CatalogCleanupTest(unittest.TestCase):
    def setUp(self):
        self.scripts = Path(__file__).resolve().parents[1] / "ddd4j-boot-samples"
        self.catalog = runpy.run_path(str(self.scripts / "verify-catalog.py"))
        self.process = Mock(pid=7744)
        self.process.poll.return_value = None

    def test_timeout_stops_only_the_current_attempt_and_still_fails(self):
        self.process.wait.side_effect = [subprocess.TimeoutExpired("bash", 60), 0]
        cid = "a" * 64
        with patch("os.killpg") as kill, patch("subprocess.check_output", return_value=cid + "\n") as find, \
                patch("subprocess.run") as stop, self.assertRaisesRegex(RuntimeError, "清理超时"):
            self.catalog["stop"](self.process, "b" * 32)
        kill.assert_called_once()
        self.assertIn("label=io.ddd4j.boot.catalog=" + "b" * 32, find.call_args.args[0])
        self.assertEqual(["docker", "stop", "--time", "10", cid], stop.call_args.args[0])
        self.assertIn('io.ddd4j.boot.catalog=${CATALOG_RUN_ID:-manual}', (self.scripts / "run-catalog.sh").read_text())

    def test_ambiguous_matches_are_never_stopped(self):
        self.process.wait.side_effect = [subprocess.TimeoutExpired("bash", 60), 0]
        with patch("os.killpg"), patch("subprocess.check_output", return_value=("a" * 64 + "\n") * 2), \
                patch("subprocess.run") as stop, self.assertRaisesRegex(RuntimeError, "无法唯一"):
            self.catalog["stop"](self.process, "d" * 32)
        stop.assert_not_called()

    def test_shell_creates_sql_under_the_owned_directory(self):
        script = (self.scripts / "run-catalog.sh").read_text()
        command = next(line for line in script.splitlines() if line.startswith("scratch="))
        with tempfile.TemporaryDirectory() as root:
            result = subprocess.check_output(
                ["bash", "-c", command + '\nprintf "%s" "$scratch"'], env={"TMPDIR": root}, text=True)
            directory = Path(result)
            try:
                self.assertEqual(Path(root).resolve(), directory.parent.resolve())
            finally:
                directory.rmdir()

    def test_normal_shutdown_does_not_query_containers(self):
        self.process.wait.return_value = 0
        with patch("subprocess.check_output") as find, patch("subprocess.run") as stop:
            self.catalog["stop"](self.process, "c" * 32)
        find.assert_not_called()
        stop.assert_not_called()

    def test_each_attempt_has_private_files_and_a_distinct_label(self):
        labels = []

        def launch(*args, **kwargs):
            env = kwargs["env"]
            self.assertEqual(kwargs["cwd"], env["TMPDIR"])
            self.assertTrue(Path(env["TMPDIR"]).is_dir())
            self.assertRegex(env["CATALOG_RUN_ID"], r"^[0-9a-f]{32}$")
            labels.append(env["CATALOG_RUN_ID"])
            return self.process

        with patch("subprocess.Popen", side_effect=launch), patch.dict(
                self.catalog["run"].__globals__, wait_for_port=Mock(return_value=1), verify=Mock()):
            for _ in range(2):
                self.catalog["run"]("jpa", "shiro")
        self.assertEqual(2, len(set(labels)))
