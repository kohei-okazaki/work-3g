"""実際の起動シェルを使い、Compose だけを試験用コマンドに置き換える。"""

import fcntl
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


class NutritionJobSetTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        scripts = Path(__file__).resolve().parents[3] / "docker"
        for name in (
            "common.sh",
            "nutrition_import.sh",
            "nutrition_jobset.sh",
            "nutrition_export.sh",
        ):
            shutil.copyfile(scripts / name, self.root / name)
        (self.root / "const.txt").write_text(
            'BASE_DIR="$COMMON_SCRIPT_DIR"\nLOCK_DIR="$BASE_DIR"\nDOCKER_DIR=test\n'
        )
        self.key = "foods/import/20261222/20260327-mxt_kagsei-mext-000029402_02.xlsx"
        self.local = ["local", "20261222", "request", self.key]
        self.receipt = dict(
            requestId="request",
            targetDate="20261222",
            status="PUBLISHED",
            importId=41,
            publishedVersionId=7,
        )
        self.env = dict(
            os.environ,
            PATH=str(self.root) + ":/usr/bin:/bin",
            NUTRITION_OUTPUT_DIR=str(self.root / "out"),
            NUTRITION_RESULT_DIR=str(self.root / "results"),
        )
        docker = self.root / "docker"
        docker.write_text("""#!/bin/bash
set -eu
case "$*" in
  *job.name=nutritionImportBatchJob*)
    printf '%s\\n' "$@" > import-args
    printf '%s' "$RECEIPT" > "$NUTRITION_RESULT_DIR/request.json"
    exit "${IMPORT_RC:-0}" ;;
  *job.name=nutritionExportBatchJob*)
    printf '%s\\n' "$@" >> args
    exit "${EXPORT_RC:-0}" ;;
  *) exit 99 ;;
esac
""")
        docker.chmod(0o700)

    def jobset(self, *extra, raw=None, **overrides):
        self.env["RECEIPT"] = (
            raw if raw is not None else json.dumps(self.receipt | overrides)
        )
        return subprocess.run(
            ["bash", "nutrition_jobset.sh", *self.local, *extra],
            cwd=self.root,
            env=self.env,
            capture_output=True,
            check=False,
        ).returncode

    def test_key_input_and_retry_without_input_directory(self):
        self.assertEqual(self.jobset("40"), 0)
        args = (self.root / "import-args").read_text().splitlines()
        self.assertIn(f"{self.root}/results:/results", args)
        self.assertIn("objectKey=" + self.key, args)
        self.assertIn("retryOf=40", args)
        for name in ("filePath=", "bucketName=", "versionId=", "eventId=", ":/input"):
            self.assertNotIn(name, " ".join(args))

    def test_invalid_arguments_and_lock_stop_before_compose(self):
        for script in ("nutrition_import.sh", "nutrition_jobset.sh"):
            for args in (
                [],
                self.local[:-1],
                [*self.local[:-1], ""],
                [*self.local[:-1], "NuLl"],
                [*self.local[:-1], "v,extra"],
                [*self.local[:3], "/tmp/input.xlsx"],
                [*self.local[:3], "foods/import/20261223/main.xlsx"],
                [*self.local, "0"],
                [*self.local, "1", "2"],
            ):
                with self.subTest(script=script, args=args):
                    self.assertEqual(self.invoke(script, args), 1)
            with (self.root / "nutrition_import.sh.lock").open("w") as lock:
                fcntl.flock(lock, fcntl.LOCK_EX)
                self.assertEqual(self.invoke(script, self.local), 50)
        self.assertFalse((self.root / "import-args").exists())
        self.assertFalse((self.root / "args").exists())

    def test_dev_manual_run_and_retry(self):
        java = self.root / "java"
        java.write_text("#!/bin/bash\nprintf '%s\\n' \"$@\" > java-args\n")
        java.chmod(0o700)
        self.env["SPRING_PROFILES_ACTIVE"] = "dev"
        args = ["s3", *self.local[1:]]
        for extra in ([], ["40"]):
            self.assertEqual(self.invoke("nutrition_import.sh", args + extra), 0)
            actual = (self.root / "java-args").read_text().splitlines()
            self.assertEqual(
                actual[4:],
                ["targetDate=20261222", "requestId=request", "objectKey=" + self.key]
                + (["retryOf=40"] if extra else []),
            )
        for extra in (["event"], ["0"], ["40", "event"]):
            self.assertEqual(self.invoke("nutrition_import.sh", args + extra), 1)

    def invoke(self, script, args):
        return subprocess.run(
            ["bash", script, *args],
            cwd=self.root,
            env=self.env,
            capture_output=True,
            check=False,
        ).returncode

    def test_only_matching_publication_exports(self):
        for change in (
            {"requestId": "other"},
            {"targetDate": "20261223"},
            {"importId": 0},
            {"importId": 9007199254740992},
            {"publishedVersionId": True},
            {"status": "DUPLICATE"},
            {"status": "FAILED"},
        ):
            self.assertNotEqual(self.jobset(**change), 0)
        self.assertEqual(self.jobset(status="DUPLICATE", publishedVersionId=None), 0)
        self.env["IMPORT_RC"] = "1"
        self.assertNotEqual(self.jobset(), 0)
        self.assertFalse((self.root / "args").exists())

    def test_empty_or_unreadable_receipt_stops_after_import(self):
        for raw in ("", "{", "null", "[]", "{}"):
            with self.subTest(raw=raw):
                self.assertNotEqual(self.jobset(raw=raw), 0)
        self.assertFalse((self.root / "args").exists())

    def test_rejects_partial_or_forged_export_parameters(self):
        for args in (
            ["--importId", "0"],
            ["--importId", "41,other"],
            ["--importId", "41", "--publishedVersionId", "7"],
            [
                "--importId",
                "41",
                "--publishedVersionId",
                "7",
                "--targetDate",
                "../20261222",
            ],
        ):
            result = subprocess.run(
                ["bash", "nutrition_export.sh", *args],
                cwd=self.root,
                env=self.env,
                capture_output=True,
                check=False,
            )
            self.assertNotEqual(result.returncode, 0)
        self.assertFalse((self.root / "args").exists())

    def test_automatic_and_manual_arguments(self):
        self.assertEqual(self.jobset(), 0)
        args = (self.root / "args").read_text().splitlines()
        self.assertNotIn("-v", args)
        self.assertNotIn(":/output", " ".join(args))
        self.assertFalse((self.root / "out").exists())
        self.assertEqual(
            args[-3:], ["importId=41", "publishedVersionId=7", "targetDate=20261222"]
        )
        self.assertEqual(
            args.count("--spring.batch.job.name=nutritionExportBatchJob"), 1
        )
        subprocess.run(
            ["bash", "nutrition_export.sh", "--importId", "41"],
            cwd=self.root,
            env=self.env,
            check=True,
        )
        manual = (self.root / "args").read_text().splitlines()[len(args) :]
        self.assertEqual(manual[-1], "importId=41")
        self.assertNotIn("-v", manual)
        self.assertFalse((self.root / "out").exists())
        self.assertNotIn("publishedVersionId=7", manual)
        self.env["EXPORT_RC"] = "7"
        self.assertEqual(self.jobset(), 7)


if __name__ == "__main__":
    unittest.main()
