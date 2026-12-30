"""公開サービスを呼ばず、各 CLI の出力と終了コードを組み合わせて検証する。"""

import io
import json
import subprocess
import tempfile
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path
from unittest.mock import patch

import security


class SecurityTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.output = Path(directory.name)
        self.enterContext(patch.object(security, "OUTPUT", self.output))
        self.console = self.enterContext(patch("sys.stdout", new_callable=io.StringIO))
        self.run_cli = self.enterContext(patch("security.subprocess.run"))
        security.advisory.cache_clear()

    def scan(self, *args):
        with patch("sys.argv", ["security.py", *args]):
            return security.main()

    def report(self, name):
        return json.loads((self.output / f"{name}.json").read_text(encoding="utf-8"))

    @staticmethod
    def result(code, data):
        return subprocess.CompletedProcess([], code, json.dumps(data), "private diagnostics")

    @staticmethod
    def npm_report(level):
        return {
            "auditReportVersion": 2,
            "metadata": {
                "dependencies": {"total": 15},
                "vulnerabilities": {
                    **{k: 0 for k in ["low", "moderate", "high", "critical"]},
                    level: 1,
                    "total": 1,
                },
            },
            "vulnerabilities": {
                "example": {
                    "severity": level,
                    "via": ["nested"],
                    "range": "<2",
                    "fixAvailable": True,
                }
            },
        }

    def test_npm_scans_both_locks_even_after_high(self):
        self.run_cli.side_effect = [
            self.result(1, self.npm_report("high")),
            self.result(0, self.npm_report("moderate")),
        ]
        self.assertEqual(1, self.scan("npm"))
        for module, call in zip(
            ("ha-root-front", "ha-docs"), self.run_cli.call_args_list, strict=True
        ):
            self.assertIn(module, call.args[0])
            self.assertIn("--include=dev", call.args[0])
            self.assertIn("--package-lock-only", call.args[0])
        self.assertEqual("fail", self.report("ha-root-front")["status"])
        self.assertEqual("warn", self.report("ha-docs")["status"])
        self.assertIsNotNone(ET.parse(self.output / "ha-root-front.xml").find("testcase/failure"))

    def test_npm_inconsistent_report_and_registry_error(self):
        self.run_cli.side_effect = [
            self.result(0, self.npm_report("critical")),
            self.result(1, {"error": "private diagnostics"}),
        ]
        self.assertEqual(2, self.scan("npm"))
        self.assertEqual("error", self.report("ha-root-front")["status"])
        self.assertNotIn("private", self.console.getvalue())
        for file in self.output.iterdir():
            self.assertNotIn("private", file.read_text(encoding="utf-8"))

    def test_pip_requirements_are_isolated_and_transitive(self):
        self.run_cli.return_value = self.result(
            0, {"dependencies": [{"name": "example", "version": "1", "vulns": []}]}
        )
        self.assertEqual(0, self.scan("python"))
        self.assertEqual(0, self.scan("tools"))
        calls = self.run_cli.call_args_list
        self.assertEqual(4, len(calls))
        expected = [
            ["ha_track/requirements-dev.txt", "ha_track/requirements.txt"],
            ["ha-calc-api/requirements-dev.txt"],
            ["ha-tools/db/requirements.txt"],
            ["ha-tools/ha-api-test/requirements.txt"],
        ]
        for files, call in zip(expected, calls, strict=True):
            cmd = call.args[0]
            self.assertIn("--strict", cmd)
            self.assertNotIn("--no-deps", cmd)
            self.assertEqual(
                [str(security.ROOT / file) for file in files],
                [cmd[i + 1] for i, arg in enumerate(cmd) if arg == "-r"],
            )

    def test_python_runtime_groups_do_not_overwrite_each_other(self):
        self.run_cli.return_value = self.result(
            0, {"dependencies": [{"name": "example", "version": "1", "vulns": []}]}
        )
        self.assertEqual(0, self.scan("ha_track"))
        self.assertEqual({"ha_track.json", "ha_track.xml"}, {p.name for p in self.output.iterdir()})
        self.run_cli.return_value = self.result(2, {})
        self.assertEqual(2, self.scan("ha-calc-api"))
        self.assertEqual(2, self.run_cli.call_count)
        self.assertEqual("pass", self.report("ha_track")["status"])
        self.assertEqual("error", self.report("ha-calc-api")["status"])
        self.assertIsNotNone(ET.parse(self.output / "ha-calc-api.xml").find("testcase/error"))

    def test_pip_severity_and_aliases(self):
        def package(identifier, aliases):
            return {
                "name": "example",
                "version": "1",
                "vulns": [{"id": identifier, "aliases": aliases, "fix_versions": []}],
            }

        def response(url, timeout):
            if "ghsa_id=" in url:
                return io.StringIO('[{"ghsa_id":"GHSA-abcd-abcd-abcd","severity":"medium"}]')
            return io.StringIO('[{"cve_id":"CVE-2025-1234","severity":"critical"}]')

        self.run_cli.side_effect = [
            self.result(1, {"dependencies": [package("PYSEC-1", ["GHSA-abcd-abcd-abcd"])]}),
            self.result(
                1, {"dependencies": [package("CVE-2025-1234", []), package("PYSEC-2", [])]}
            ),
        ]
        with patch("security.urlopen", side_effect=response):
            self.assertEqual(1, self.scan("tools"))
        self.assertEqual("warn", self.report("ha-tools-db")["status"])
        findings = self.report("ha-tools-ha-api-test")["findings"]
        self.assertEqual(["critical", "unknown"], [item["severity"] for item in findings])

    def test_advisory_outage_is_not_zero_findings(self):
        package = {
            "name": "example",
            "version": "1",
            "vulns": [{"id": "CVE-2025-1234", "aliases": [], "fix_versions": []}],
        }
        self.run_cli.return_value = self.result(1, {"dependencies": [package]})
        with patch("security.urlopen", side_effect=TimeoutError("private")):
            self.assertEqual(2, self.scan("python"))
        for name in security.MODULES["python"]:
            self.assertEqual("TimeoutError", self.report(name)["error"])
        self.assertNotIn("private", self.console.getvalue())

    def test_pip_skipped_or_abnormal_exit_is_error(self):
        self.run_cli.side_effect = [
            self.result(0, {"dependencies": [{"skip_reason": "not found"}]}),
            self.result(1, {"dependencies": [{"name": "ok", "version": "1", "vulns": []}]}),
        ]
        self.assertEqual(2, self.scan("python"))
        for name in security.MODULES["python"]:
            self.assertEqual("error", self.report(name)["status"])

    def test_trivy_image_levels_and_exit(self):
        vuln = {"PkgName": "example", "InstalledVersion": "1", "VulnerabilityID": "CVE-1"}
        for level, status in [
            ("LOW", 0),
            ("MEDIUM", 0),
            ("HIGH", 1),
            ("CRITICAL", 1),
            ("UNKNOWN", 1),
        ]:
            result = {"Class": "os-pkgs", "Vulnerabilities": [{**vuln, "Severity": level}]}
            self.run_cli.return_value = self.result(10, {"SchemaVersion": 2, "Results": [result]})
            self.assertEqual(status, self.scan("image", "example:test"))
            self.assertIn("--image-src=docker", self.run_cli.call_args.args[0])
        self.run_cli.return_value = self.result(1, {"SchemaVersion": 2, "Results": [result]})
        self.assertEqual(2, self.scan("image", "example:test"))

    def test_config_excludes_state_and_skips_successes(self):
        root = self.output / "ha-infra/terraform/example"
        (root / ".terraform").mkdir(parents=True)
        for filename in ("main.tf", "terraform.tfvars", "a.tfstate", ".terraform/remote.tf"):
            (root / filename).touch()

        def inspect(cmd, **kwargs):
            self.assertEqual(["main.tf"], [p.name for p in Path(cmd[-1]).rglob("*")])
            result = {
                "Target": "main.tf",
                "Misconfigurations": [
                    {"Status": "PASS", "ID": "unused", "Severity": "HIGH"},
                    {"Status": "FAIL", "ID": "rule", "Severity": "LOW", "Message": "private"},
                ],
            }
            return self.result(10, {"SchemaVersion": 2, "Results": [result]})

        self.run_cli.side_effect = inspect
        with patch.object(security, "ROOT", self.output):
            findings = security.iac("example")
        self.assertEqual(
            [{"id": "rule", "severity": "low", "file": "main.tf", "line": None}], findings
        )

    def test_empty_invalid_or_missing_tool_is_never_clean(self):
        self.run_cli.side_effect = [
            self.result(0, {"SchemaVersion": 2, "Results": []}),
            subprocess.CompletedProcess([], 1, "invalid", "private"),
            FileNotFoundError("private"),
        ]
        for _ in range(3):
            self.assertEqual(2, self.scan("image", "test:local"))
            self.assertIsNotNone(ET.parse(self.output / "image.xml").find("testcase/error"))
        self.assertNotIn("private", self.console.getvalue())


if __name__ == "__main__":
    unittest.main()
