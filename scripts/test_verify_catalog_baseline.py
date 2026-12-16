"""Spring Boot 2.x 商品示例的本地构件、执行报告和启动脚本回归。"""
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest
from unittest.mock import patch
from xml.etree import ElementTree as ET
from zipfile import ZipFile

import verify_catalog_baseline as baseline

VERSION = "2.5.x.test-SNAPSHOT"
PREFIX = "ddd4j-boot-sample-"
TRADE = "io/ddd4j/boot/sample/trade/"
PROVIDER = "io.ddd4j.boot.sample.trade.infrastructure.panache.PanacheTradeSession"
SPI = "META-INF/services/io.ddd4j.boot.sample.trade.infrastructure.CatalogDatabase$Adapter"


def component(samples, suffix, resources=None, version=VERSION, tests=False):
    artifact = PREFIX + suffix
    target = samples / artifact / "target"
    if suffix.startswith(("webmvc", "webflux")):
        jar = target / (artifact + ("-tests.jar" if tests else ".jar"))
        entry = baseline.SUITES[artifact][0] if tests else baseline.LAUNCHERS[artifact]
        resources = {entry.replace(".", "/") + ".class": suffix}
    else:
        jar = target / f"{artifact}-{VERSION}.jar"
    target.mkdir(parents=True, exist_ok=True)
    with ZipFile(jar, "w") as archive:
        archive.writestr(f"META-INF/maven/io.ddd4j.boot/{artifact}/pom.properties",
                         f"artifactId={artifact}\ngroupId=io.ddd4j.boot\nversion={version}\n")
        archive.writestr("META-INF/MANIFEST.MF", "Manifest-Version: 1.0\n")
        for name, data in (resources or {TRADE + "Example.class": suffix}).items():
            path = target / ("test-classes" if tests else "classes") / name
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(data, encoding="utf-8")
            archive.write(path, name)
    return jar


class CatalogBaselineTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.samples = Path(work.name)
        self.host(baseline.FLUX)

    def host(self, name):
        self.module = self.samples / name
        reports = self.module / "target/surefire-reports"
        reports.mkdir(parents=True, exist_ok=True)
        suite, methods, _ = baseline.SUITES[name]
        self.report = reports / ("TEST-" + suite + ".xml")
        self.suite = ET.Element("testsuite", name=suite, tests=str(len(methods)),
                                skipped="0", failures="0", errors="0")
        for method in methods:
            ET.SubElement(self.suite, "testcase", classname=suite, name=method)
        mvc = name.startswith(baseline.MVC)
        adapters = ["jpa", "mybatis", "mybatisplus"] if mvc else ["r2dbc"]
        libs = ["app", "client", "domain", "adapter-http", "bootstrap", "infrastructure-common"]
        if name not in (baseline.MVC, baseline.FLUX):
            libs.append("webmvc" if mvc else "webflux")
        if name in (baseline.MVC + "-shiro", baseline.MVC + "-satoken"):
            libs.append("webmvc-cqrs")
        self.deps = [component(self.samples, suffix) for suffix in libs + ["infrastructure-" + a for a in adapters]]
        self.plain = component(self.samples, name[len(PREFIX):])
        self.classpath = [self.module / "target/classes", self.module / "target/test-classes"] + self.deps
        if mvc:
            self.classpath.append(component(self.samples, "testkit"))
        if name not in (baseline.MVC, baseline.FLUX, baseline.FLUX + "-cqrs"):
            self.classpath.append(component(self.samples, "webmvc" if mvc else "webflux", tests=True))
        props = ET.SubElement(self.suite, "properties")
        self.property = ET.SubElement(props, "property", name="surefire.test.class.path")
        self.package(self.deps)

    def package(self, libs, start=None, payload=None):
        launch = baseline.LAUNCHERS[self.module.name]
        self.executable = self.module / "target" / (self.module.name + "-exec.jar")
        with ZipFile(self.executable, "w") as jar:
            jar.writestr("META-INF/MANIFEST.MF", f"Manifest-Version: 1.0\r\nStart-Class: {start or launch}\r\n")
            jar.writestr("BOOT-INF/classes/" + launch.replace(".", "/") + ".class",
                         payload or self.module.name[len(PREFIX):])
            for dep in libs:
                library = f"{dep.stem}-{VERSION}.jar" if dep.stem in baseline.SUITES else dep.name
                jar.write(dep, "BOOT-INF/lib/" + library)

    def verify(self):
        self.property.set("value", os.pathsep.join(map(str, self.classpath)))
        ET.ElementTree(self.suite).write(self.report)
        return baseline.verify_module(self.module, VERSION)

    def test_eight_launchers_have_independent_suites_and_reactor_modules(self):
        expected = [PREFIX + stack + variant for stack in ("webmvc", "webflux")
                    for variant in ("", "-cqrs", "-shiro", "-satoken")]
        self.assertEqual(expected, list(baseline.SUITES))
        self.assertEqual(8, len({suite for suite, _, _ in baseline.SUITES.values()}))
        reactor = ET.parse(baseline.SAMPLES / "pom.xml")
        modules = [m.text for path in ("{*}modules/{*}module", "{*}subprojects/{*}subproject")
                   for m in reactor.findall(path)]
        for module in expected:
            pom = ET.parse(baseline.SAMPLES / module / "pom.xml")
            plugin = pom.find("{*}build/{*}plugins/{*}plugin[{*}artifactId='spring-boot-maven-plugin']")
            self.assertEqual(baseline.LAUNCHERS[module], plugin.findtext("{*}configuration/{*}mainClass"))
            self.assertEqual("exec", plugin.findtext("{*}configuration/{*}classifier"))
        self.assertEqual(expected, [m for m in modules if m in expected])
        self.assertFalse(set(modules) & {PREFIX + "catalog", PREFIX + "catalog-webflux"})

    def test_matching_reports_and_runtime_jars(self):
        self.assertEqual((2, 7), self.verify())
        self.host(baseline.MVC)
        self.assertEqual((3, 9), self.verify())
        testkit = self.classpath.pop()
        with self.assertRaises(ValueError):
            self.verify()
        self.classpath.append(testkit)
        self.package(self.deps + [testkit])
        with self.assertRaises(ValueError):
            self.verify()

    def test_specialists_use_their_own_suites_and_only_their_stack(self):
        for name, tests, libraries in (
            (baseline.MVC + "-cqrs", 3, 10), (baseline.FLUX + "-cqrs", 1, 8),
            (baseline.MVC + "-shiro", 2, 11), (baseline.MVC + "-satoken", 2, 11),
            (baseline.FLUX + "-shiro", 2, 8), (baseline.FLUX + "-satoken", 2, 8),
        ):
            with self.subTest(name=name):
                self.host(name)
                self.assertEqual((tests, libraries), self.verify())
                self.suite.find("testcase").set("name", "unrelatedCase")
                with self.assertRaises(ValueError):
                    self.verify()

    def test_classifier_is_required_on_test_path_and_forbidden_in_application(self):
        self.host(baseline.MVC + "-shiro")
        fixture = self.classpath.pop()
        with self.assertRaises(ValueError):
            self.verify()
        self.classpath.append(fixture.parent / "test-classes")
        self.assertEqual((2, 11), self.verify())
        self.package(self.deps + [fixture])
        with self.assertRaises(ValueError):
            self.verify()
        self.package(self.deps)
        (fixture.parent / "test-classes" / "stale.class").write_bytes(b"old")
        with self.assertRaises(ValueError):
            self.verify()

    def test_wrong_start_class_or_stale_host_payload_cannot_pass(self):
        self.package(self.deps, start=baseline.LAUNCHERS[baseline.MVC])
        with self.assertRaises(ValueError):
            self.verify()
        self.package(self.deps, payload="older")
        with self.assertRaises(ValueError):
            self.verify()
        self.package(self.deps)
        (self.plain.parent / "classes" / "application.properties").write_bytes(b"new")
        with self.assertRaises(ValueError):
            self.verify()

    def test_surefire_additional_test_directory_is_not_another_runtime_library(self):
        self.classpath.append(self.module / "target/test-classes")
        self.assertEqual((2, 7), self.verify())
        self.classpath.append(self.module / "target/test-classes")
        with self.assertRaises(ValueError):
            self.verify()

    def test_missing_or_duplicated_host_directory_fails(self):
        classes = self.classpath.pop(0)
        with self.assertRaises(ValueError):
            self.verify()
        self.classpath.extend([classes, classes])
        with self.assertRaises(ValueError):
            self.verify()

    def test_nested_specialist_dependencies_use_maven_coordinates(self):
        self.host(baseline.MVC + "-satoken")
        with ZipFile(self.executable) as jar:
            self.assertIn("BOOT-INF/lib/" + baseline.MVC + "-cqrs-" + VERSION + ".jar", jar.namelist())
        self.assertEqual((2, 11), self.verify())
        with ZipFile(self.executable, "a") as jar:
            jar.writestr("BOOT-INF/lib/" + baseline.MVC + ".jar", b"stale")
        with self.assertRaises(ValueError):
            self.verify()

    def test_skipped_case_even_if_suite_counts_are_zero(self):
        ET.SubElement(self.suite.find("testcase"), "skipped")
        with self.assertRaises(ValueError):
            self.verify()

    def test_duplicate_does_not_replace_missing_case(self):
        first, second = self.suite.findall("testcase")
        second.set("name", first.get("name"))
        with self.assertRaises(ValueError):
            self.verify()

    def test_same_snapshot_version_with_changed_content(self):
        with ZipFile(self.deps[0], "a") as jar:
            jar.writestr("updated", "different")
        with self.assertRaises(ValueError):
            self.verify()

    def test_reactor_classes_must_match_all_jar_contents(self):
        classes = self.deps[0].parent / "classes"
        self.classpath[self.classpath.index(self.deps[0])] = classes
        self.assertEqual((2, 7), self.verify())
        extra = classes / "old.xml"
        extra.write_text("stale")
        with self.assertRaises(ValueError):
            self.verify()
        extra.unlink()
        (classes / TRADE / "Example.class").write_bytes(b"changed")
        with self.assertRaises(ValueError):
            self.verify()

    def test_same_name_in_local_repository_is_not_a_reactor_build(self):
        dep = self.deps[0]
        cached = self.samples / dep.name
        shutil.copyfile(dep, cached)
        self.classpath[self.classpath.index(dep)] = cached
        with self.assertRaises(ValueError):
            self.verify()

    def test_renamed_snapshot_has_wrong_maven_metadata(self):
        component(self.samples, "app", version="old")
        self.package(self.deps)
        with self.assertRaises(ValueError):
            self.verify()

    def test_missing_runtime_library(self):
        self.package(self.deps[:-1])
        with self.assertRaises(ValueError):
            self.verify()

    def test_stale_or_isolated_artifacts_are_forbidden(self):
        for name in ("ddd4j-sample-app-old.jar", PREFIX + "app-old.jar",
                     PREFIX + "infrastructure-panache-" + VERSION + ".jar", "quarkus-core-3.jar",
                     "cola-component-dto-5.0.0.jar", "swagger-annotations-jakarta-2.2.52.jar"):
            with self.subTest(name=name):
                extra = self.samples / name
                extra.write_bytes(b"obsolete")
                self.package(self.deps + [extra])
                with self.assertRaises(ValueError):
                    self.verify()
                self.package(self.deps)
                self.classpath.append(extra)
                with self.assertRaises(ValueError):
                    self.verify()
                self.classpath.pop()

    def test_launcher_extracts_only_local_sql_before_starting_services(self):
        script = self.samples / "run-catalog.sh"
        shutil.copyfile(baseline.SAMPLES / script.name, script)
        # 限定 PATH，只提供解包与清理命令，在生成临时口令前退出。
        commands = self.samples / "bin"
        commands.mkdir()
        for name in ("dirname", "mktemp", "unzip", "awk", "rm", "rmdir"):
            (commands / name).symlink_to(shutil.which(name))
        stop = commands / "openssl"
        stop.write_text("#!/bin/sh\nexit 62\n")
        stop.chmod(0o755)
        component(self.samples, "infrastructure-common", {
            "db/catalog-trade/V1_0_0__catalog_trade.sql": "create",
            "db/catalog-trade/V1_0_1__trade_order_payment_receipt.sql": "update",
        })
        self.package(self.deps)
        command = [shutil.which("bash"), str(script), "r2dbc"]
        env = {"PATH": str(commands)}
        self.assertEqual(62, subprocess.run(command, env=env, capture_output=True).returncode)
        old = self.samples / "ddd4j-sample-infrastructure-common-old.jar"
        old.write_bytes(b"obsolete")
        self.package(self.deps + [old])
        self.assertEqual(1, subprocess.run(command, env=env, capture_output=True).returncode)


class CatalogBuildTest(unittest.TestCase):
    def setUp(self):
        work = tempfile.TemporaryDirectory()
        self.addCleanup(work.cleanup)
        self.root = Path(work.name) / "boot"
        self.samples = self.root / "ddd4j-boot-samples"
        self.samples.mkdir(parents=True)
        (self.root / "pom.xml").write_text(f"<project><properties><revision>{VERSION}</revision>"
                                          "<ddd4j.version>2</ddd4j.version></properties></project>")
        self.resources = {SPI: PROVIDER, TRADE + "infrastructure/panache/repository/GoodsSpuRows.class": "goods",
                          TRADE + "infrastructure/panache/repository/TradeOrderRows.class": "orders", PROVIDER.replace(".", "/") + ".class": "provider"}
        for entity in ("GoodsSpu", "GoodsSku", "TradeOrder", "TradeOrderItem"):
            self.resources[TRADE + "infrastructure/panache/entity/" + entity + "Entity.class"] = entity
        panache = component(self.samples, "infrastructure-panache", self.resources)
        self.report = self.write_report(panache.parent, "infrastructure.panache.PanacheInfrastructureTest",
                                        ("discoversOnlyPanacheTradeSession", "mapsPanacheEntitiesAndRepositories"))
        for (module, suite), methods in baseline.TRADE_SUITES.items():
            self.write_report(self.samples / (PREFIX + module) / "target", suite, methods)

    @staticmethod
    def write_report(target, suite, methods):
        name = "io.ddd4j.boot.sample.trade." + suite
        root = ET.Element("testsuite", name=name, tests=str(len(methods)), skipped="0", failures="0", errors="0")
        for method in methods:
            ET.SubElement(root, "testcase", classname=name, name=method)
        report = target / "surefire-reports" / ("TEST-" + name + ".xml")
        report.parent.mkdir(parents=True, exist_ok=True)
        ET.ElementTree(root).write(report)
        return report

    def commands(self, *args):
        with patch.object(baseline, "ROOT", self.root), patch.object(baseline, "SAMPLES", self.samples), \
                patch("sys.argv", ["verify_catalog_baseline.py", *args]), patch("builtins.print"), patch("subprocess.run") as run, \
                patch.object(baseline, "verify_module", return_value=(2, 7)) as verify:
            baseline.main()
            self.assertEqual(8, verify.call_count)
            for module in baseline.SUITES:
                verify.assert_any_call(self.samples / module, VERSION)
            return [call.args[0] for call in run.call_args_list]

    def test_boot_build_is_independent_and_includes_panache(self):
        for args in ([], ["--boot-only"]):
            build, http = self.commands(*args)
            self.assertEqual([str(self.root / "mvnw"), "-B", "-ntp", "-pl",
                              ",".join(":" + name for name in [*baseline.SUITES, baseline.PANACHE]),
                              "-am", "clean", "package"], build)
            self.assertEqual(str(self.samples / "verify-catalog.py"), http[-1])

    def test_upstream_installs_only_matching_framework(self):
        source = self.root.parent / "ddd4j"
        source.mkdir()
        pom = source / "pom.xml"
        pom.write_text("<project><properties><revision>1</revision></properties></project>")
        with self.assertRaises(ValueError):
            self.commands("--upstream")
        pom.write_text("<project><properties><revision>2</revision></properties></project>")
        upstream, boot, _ = self.commands("--upstream", "--offline")
        self.assertEqual("install", upstream[-1])
        self.assertIn("-o", upstream)
        self.assertIn("-o", boot)
        self.assertNotIn("ddd4j-sample-", " ".join(upstream))
        modules = upstream[upstream.index("-pl") + 1].split(",")
        self.assertIn(":ddd4j-parent", modules)
        self.assertIn(":ddd4j-data-panache", modules)

    def test_required_trade_scenes_cannot_be_skipped_or_replaced(self):
        expected = {
            ("app", "app.integration.ReliableOrderEndToEndTest"): 8,
            ("bootstrap", "CatalogTradeTest"): 11,
            ("bootstrap", "R2dbcCatalogTest"): 5,
            ("infrastructure-jpa", "infrastructure.jpa.CatalogMaintenanceTest"): 1,
        }
        for (module, suite), count in expected.items():
            with self.subTest(suite=suite):
                report = (self.samples / (PREFIX + module) / "target/surefire-reports"
                          / ("TEST-io.ddd4j.boot.sample.trade." + suite + ".xml"))
                tree = ET.parse(report)
                self.assertGreaterEqual(len(tree.findall("testcase")), count)
                case = tree.find("testcase")
                skipped = ET.SubElement(case, "skipped")
                tree.write(report)
                with self.assertRaises(ValueError):
                    self.commands("--boot-only")
                case.remove(skipped)
                original = case.get("name")
                case.set("name", "unrelatedCase")
                tree.write(report)
                with self.assertRaises(ValueError):
                    self.commands("--boot-only")
                case.set("name", original)
                tree.write(report)

    def test_panache_mapping_test_cannot_be_skipped(self):
        suite = ET.parse(self.report)
        ET.SubElement(suite.findall("testcase")[1], "skipped")
        suite.write(self.report)
        with self.assertRaises(ValueError):
            self.commands("--boot-only")

    def test_panache_needs_repositories_provider_and_entities(self):
        for missing in (TRADE + "infrastructure/panache/repository/GoodsSpuRows.class",
                        TRADE + "infrastructure/panache/repository/TradeOrderRows.class", SPI, PROVIDER.replace(".", "/") + ".class",
                        TRADE + "infrastructure/panache/entity/TradeOrderEntity.class"):
            with self.subTest(missing=missing):
                resources = dict(self.resources)
                del resources[missing]
                component(self.samples, "infrastructure-panache", resources)
                with self.assertRaises(ValueError):
                    self.commands("--boot-only")
