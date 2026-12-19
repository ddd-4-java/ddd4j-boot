"""发布检查必须读取解析结果，禁止按 BOM 属性推断。"""
import unittest
from verify_spring_release import check


def inventory(framework="7.0.12", boot="4.1.4"):
    return {"bomFormat": "CycloneDX", "components": [
        {"group": "org.springframework", "name": name, "version": framework}
        for name in ("spring-core", "spring-beans", "spring-web")
    ] + [{"group": "org.springframework.boot", "name": "spring-boot", "version": boot}]}


class SpringReleaseTests(unittest.TestCase):
    def test_patched_versions(self):
        for boot, framework in (("2.7.36", "5.3.51"), ("3.4.19", "6.2.21"),
                                ("3.5.18", "6.2.21"), ("4.0.11", "7.0.12"), ("4.1.4", "7.0.12")):
            self.assertEqual([], check(inventory(framework, boot), boot))

    def test_boot_42_requires_framework_71_and_rejects_legacy_starter(self):
        self.assertEqual([], check(inventory("7.1.1", "4.2.1"), "4.2.1"))
        for version in ("7.0.12", "7.1.1-RC1", "7.2.0"):
            self.assertTrue(check(inventory(version, "4.2.1"), "4.2.1"))
        self.assertTrue(check(inventory("7.1.1", "4.2.1-RC1"), "4.2.1-RC1"))
        for boot, framework in (("4.0.11", "7.0.12"), ("4.1.4", "7.0.12"), ("4.2.1", "7.1.1")):
            data = inventory(framework, boot)
            data["components"].append({"group": "org.springframework.boot",
                                       "name": "spring-boot-starter-aop",
                                       "scope": "excluded", "version": boot})
            self.assertTrue(check(data, boot), boot)

    def test_december_patches_are_required_independently(self):
        for old, boot, framework, fixed in (("4.0.10", "4.0.11", "7.0.11", "7.0.12"),
                                            ("4.1.3", "4.1.4", "7.0.11", "7.0.12"),
                                            ("4.2.0", "4.2.1", "7.1.0", "7.1.1")):
            self.assertTrue(check(inventory(fixed, old), old))
            self.assertTrue(check(inventory(framework, boot), boot))

    def test_unpatched_on_either_axis(self):
        self.assertTrue(check(inventory("6.2.20", "3.5.18"), "3.5.18"))
        self.assertTrue(check(inventory("6.2.21", "3.5.16"), "3.5.16"))
        self.assertTrue(check(inventory("7.0.9", "4.0.11"), "4.0.11"))

    def test_mixed_modules_or_mismatched_line(self):
        data = inventory()
        data["components"].append({"group": "org.springframework", "name": "spring-oxm", "version": "7.0.8"})
        self.assertTrue(check(data, "4.1.4"))
        self.assertTrue(check(inventory(), "3.4.19"))
        self.assertTrue(check(inventory("7.0.12", "3.4.19"), "3.4.19"))
        data = inventory()
        data["components"].append({"group": "org.springframework.boot",
                                   "name": "spring-boot-starter-aop", "version": "3.1.0"})
        self.assertTrue(check(data, "4.1.4"))

    def test_unlisted_or_prerelease(self):
        for boot in ("3.3.13", "2.3.12.RELEASE", "4.1.4-RC1", "4.1.4-SNAPSHOT"):
            self.assertTrue(check(inventory(boot=boot), boot))
        for version in ("7.0.12-SNAPSHOT", "7.0.12-rc1", "", None):
            self.assertTrue(check(inventory(version), "4.1.4"))

    def test_missing_or_malformed_inventory(self):
        for data in ({}, {"bomFormat": "CycloneDX", "components": []}, {"components": [{}]}):
            self.assertTrue(check(data, "4.1.4"))
        data = inventory()
        data["components"].pop(1)
        self.assertTrue(check(data, "4.1.4"))

    def test_test_only_component_cannot_satisfy_runtime_inventory(self):
        for module in ("spring-boot", "spring-core", "spring-beans"):
            data = inventory()
            next(c for c in data["components"] if c["name"] == module)["scope"] = "excluded"
            self.assertTrue(check(data, "4.1.4"), module)

    def test_excluded_old_patch_is_still_checked(self):
        data = inventory()
        data["components"].append({"group": "org.springframework", "name": "spring-test",
                                   "version": "7.0.9", "scope": "excluded"})
        self.assertTrue(check(data, "4.1.4"))
