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

    def test_launcher_selects_the_executable_for_every_store_and_scenario(self):
        with tempfile.TemporaryDirectory() as root:
            script = Path(root) / "run-catalog.sh"
            script.write_text((self.scripts / script.name).read_text())
            for adapter in ("jpa", "mybatis", "mybatisplus", "r2dbc"):
                stack = "webflux" if adapter == "r2dbc" else "webmvc"
                for scenario in ("local", "cqrs", "shiro", "satoken"):
                    with self.subTest(adapter=adapter, scenario=scenario):
                        env = {}
                        if scenario in ("shiro", "satoken"):
                            env.update(CATALOG_READER_PASSWORD="r", CATALOG_WRITER_PASSWORD="w")
                        suffix = "" if scenario == "local" else "-" + scenario
                        module = f"ddd4j-boot-sample-{stack}{suffix}"
                        expected = Path(root) / module / "target" / (module + "-exec.jar")
                        result = subprocess.run(["bash", str(script), adapter, scenario], text=True,
                                                env=env, capture_output=True)
                        self.assertEqual(1, result.returncode)
                        self.assertIn(str(expected), result.stderr)

    def test_launcher_rejects_unknown_or_extra_arguments_before_accessing_docker(self):
        with tempfile.TemporaryDirectory() as root:
            script = Path(root) / "run-catalog.sh"
            script.write_text((self.scripts / script.name).read_text())
            for args in (("unknown",), ("r2dbc", "unknown"), ("jpa", "local", "unexpected")):
                with self.subTest(args=args):
                    result = subprocess.run(["bash", str(script), *args], env={}, capture_output=True)
                    self.assertEqual(2, result.returncode)

    def test_verifier_requires_eight_distinct_executables_and_matching_startup_logs(self):
        cases = self.catalog["CASES"]
        self.assertEqual(8, len(cases))
        modules = set()
        for adapter, scenario in cases:
            modules.add(self.catalog["module_name"](adapter, scenario))
            entry = self.catalog["application_name"](adapter, scenario)
            log = Mock()
            log.read_bytes.return_value = f"Tomcat started on port(s): 45121\nStarted {entry} in 6s".encode()
            self.assertEqual(45121, self.catalog["wait_for_port"](self.process, log, entry))
        self.assertEqual({f"ddd4j-boot-sample-{stack}{suffix}"
                          for stack in ("webmvc", "webflux")
                          for suffix in ("", "-cqrs", "-shiro", "-satoken")}, modules)
        log = Mock()
        log.read_bytes.return_value = b"Netty started on port 45121\nStarted ReactiveCatalogApplication in 6s"
        with self.assertRaisesRegex(RuntimeError, "入口"):
            self.catalog["wait_for_port"](self.process, log, "CatalogApplication")
