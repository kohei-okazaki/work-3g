"""実際の起動シェルを使い、Compose だけを試験用コマンドに置き換える。"""

import fcntl
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


class NutritionBatchTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        scripts = Path(__file__).resolve().parents[3] / "docker"
        for script in scripts.glob("*.sh"):
            shutil.copyfile(script, self.root / script.name)
        (self.root / "const.txt").write_text(
            'BASE_DIR="$COMMON_SCRIPT_DIR"\nLOCK_DIR="$BASE_DIR"\nDOCKER_DIR=test\n'
        )
        self.env = dict(os.environ, PATH=str(self.root) + ":/usr/bin:/bin")
        self.daily = [
            "dailyHealthInfoJob",
            "dailyUserJob",
            "dailyApiLogJob",
            "dailyBatchLogJob",
            "dailyNutritionJob",
        ]
        docker = self.root / "docker"
        docker.write_text(r"""#!/bin/bash
set -eu
[[ $1 == compose && $2 == --project-directory && $3 == "$PWD" ]]
[[ $4 == -f && $5 == "$PWD/test/docker-compose.yml" ]]
[[ $6 == run && $7 == --rm && $8 == ha-batch && $9 == --spring.batch.job.name=* ]]
if [[ ${9#*=} == nutritionImportBatchJob ]]; then
  [[ $# == 10 && ${10} == run.id=?* ]]
else
  [[ $# == 11 && ${10} == d=20261222 && ${11} == run.id=?* ]]
fi
printf '%s %s\n' "${9#*=}" "${!#}" >> calls
if [[ ${9#*=} == "${FAIL_JOB:-}" ]]; then exit 7; fi
""")
        docker.chmod(0o700)

    def invoke(self, script, *args):
        return subprocess.run(
            ["bash", script + ".sh", *args],
            cwd=self.root,
            env=self.env,
            capture_output=True,
            text=True,
            check=False,
        )

    def calls(self):
        return [
            line.split()[0] for line in (self.root / "calls").read_text().splitlines()
        ]

    def test_import_has_no_export_and_generates_fresh_ids(self):
        for _ in range(3):
            result = self.invoke("nutrition_import")
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertIn("START nutrition_import.sh", result.stdout)
            self.assertIn("END nutrition_import.sh", result.stdout)
        self.assertEqual(self.calls(), ["nutritionImportBatchJob"] * 3)
        self.assertEqual(len(set((self.root / "calls").read_text().splitlines())), 3)

    def test_invalid_date_and_legacy_arguments_stop_before_compose(self):
        for script in ("nutrition_import", "daily_analysis_nutrition", "daily_analysis_jobset"):
            for args in (
                ["20261222"] if script == "nutrition_import" else [],
                [""],
                ["2026122"],
                ["20260229"],
                ["../20261222"],
                ["--export", "20261222"],
                ["20261222", "41"],
                ["local", "20261222", "id", "key"],
                ["--importId", "41"],
            ):
                with self.subTest(script=script, args=args):
                    self.assertEqual(self.invoke(script, *args).returncode, 1)
        self.assertFalse((self.root / "calls").exists())

    def test_lock_contention(self):
        for script in ("nutrition_import", "daily_analysis_nutrition"):
            with (self.root / (script + ".sh.lock")).open("w") as lock:
                fcntl.flock(lock, fcntl.LOCK_EX)
                args = () if script == "nutrition_import" else ("20261222",)
                self.assertEqual(self.invoke(script, *args).returncode, 50)
        self.assertFalse((self.root / "calls").exists())

    def test_import_propagates_failure_without_export(self):
        self.env["FAIL_JOB"] = "nutritionImportBatchJob"
        result = self.invoke("nutrition_import")
        self.assertEqual(result.returncode, 7, result.stderr)
        self.assertIn("nutritionImportBatchJob failed with exit code 7", result.stderr)
        self.assertNotIn("END nutrition_import.sh", result.stdout)
        self.assertEqual(self.calls(), ["nutritionImportBatchJob"])

    def test_daily_runs_in_order(self):
        result = self.invoke("daily_analysis_jobset", "20261222")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.calls(), self.daily)
        self.assertIn("END ", result.stdout)

    def test_daily_children_report_failure_when_run_alone(self):
        scripts = (
            "daily_analysis_health_info",
            "daily_analysis_user",
            "daily_analysis_api_log",
            "daily_analysis_batch_log",
            "daily_analysis_nutrition",
        )
        for script, job in zip(scripts, self.daily, strict=True):
            with self.subTest(script=script):
                self.env["FAIL_JOB"] = job
                result = self.invoke(script, "20261222")
                self.assertEqual(result.returncode, 7, result.stderr)
                self.assertIn(f"[ERROR] {job} failed with exit code 7", result.stderr)
                self.assertNotIn(f"END {script}.sh", result.stdout)
        self.assertEqual(self.calls(), self.daily)

    def test_daily_stops_at_failed_child_and_logs_status(self):
        for count, job in enumerate(self.daily, start=1):
            with self.subTest(job=job):
                (self.root / "calls").write_text("")
                self.env["FAIL_JOB"] = job
                result = self.invoke("daily_analysis_jobset", "20261222")
                self.assertEqual(result.returncode, 7, result.stderr)
                self.assertIn(job + " failed with exit code 7", result.stderr)
                self.assertNotIn("END daily_analysis_jobset.sh", result.stdout)
                self.assertEqual(self.calls(), self.daily[:count])

    def test_daily_nutrition_runs_independently(self):
        result = self.invoke("daily_analysis_nutrition", "20261222")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertEqual(self.calls(), [self.daily[-1]])
        self.assertIn("START daily_analysis_nutrition.sh", result.stdout)
        self.assertIn("END daily_analysis_nutrition.sh", result.stdout)


if __name__ == "__main__":
    unittest.main()
