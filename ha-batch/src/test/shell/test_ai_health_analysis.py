"""定期分析の起動引数、排他、終了値を本物のシェルと模擬 Compose で確認する。"""

import fcntl
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import unittest


class AiHealthAnalysisTest(unittest.TestCase):
    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        scripts = Path(__file__).resolve().parents[3] / "docker"
        for script in ("common.sh", "ai_health_analysis.sh"):
            shutil.copyfile(scripts / script, self.root / script)
        (self.root / "const.txt").write_text(
            'BASE_DIR="$COMMON_SCRIPT_DIR"\nLOCK_DIR="$BASE_DIR"\nDOCKER_DIR=test\n'
        )
        self.env = dict(os.environ, PATH=str(self.root) + ":/usr/bin:/bin")
        self.calls = self.root / "calls"
        docker = self.root / "docker"
        docker.write_text(r"""#!/bin/bash
set -eu
[[ $1 == compose && $2 == --project-directory && $3 == "$PWD" ]]
[[ $4 == -f && $5 == "$PWD/test/docker-compose.yml" ]]
[[ $6 == run && $7 == --rm && $8 == ha-batch && $# == 12 ]]
[[ $9 == --spring.batch.job.name=aiHealthAnalysisBatchJob ]]
[[ ${12} == run.id=?* ]]
printf '%s %s %s\n' "${10}" "${11}" "${12}" >> calls
exit "${JOB_EXIT:-0}"
""")
        docker.chmod(0o700)

    def invoke(self, *args):
        return subprocess.run(
            ["bash", "ai_health_analysis.sh", *args],
            cwd=self.root,
            env=self.env,
            capture_output=True,
            text=True,
            check=False,
        )

    def test_starts_one_job_with_fresh_run_id(self):
        for mode in ("WEEKLY", "MONTHLY", "WEEKLY"):
            result = self.invoke(mode, "20240229")
            self.assertEqual(0, result.returncode, result.stderr)
            self.assertIn("START ai_health_analysis.sh", result.stdout)
            self.assertIn("END ai_health_analysis.sh", result.stdout)
        calls = [line.split() for line in self.calls.read_text().splitlines()]
        self.assertEqual(
            ["analysisType=WEEKLY", "analysisType=MONTHLY", "analysisType=WEEKLY"],
            [row[0] for row in calls],
        )
        self.assertEqual({"d=20240229"}, {row[1] for row in calls})
        self.assertEqual(3, len({row[2] for row in calls}))

    def test_invalid_arguments_never_invoke_compose(self):
        for args in (
            [], ["WEEKLY"], ["weekly", "20240229"], ["DAILY", "20240229"],
            ["WEEKLY", ""], ["MONTHLY", "20240229Z"], ["WEEKLY", "20230229"],
            ["WEEKLY", "99991231"], ["MONTHLY", "20240229", "override"],
        ):
            with self.subTest(args=args):
                self.assertEqual(1, self.invoke(*args).returncode)
        self.assertFalse(self.calls.exists())

    def test_shared_lock_blocks_both_modes(self):
        with (self.root / "ai_health_analysis.lock").open("w") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX)
            for mode in ("WEEKLY", "MONTHLY"):
                self.assertEqual(50, self.invoke(mode, "20240229").returncode)
        self.assertFalse(self.calls.exists())

    def test_propagates_job_failure(self):
        self.env["JOB_EXIT"] = "7"
        result = self.invoke("WEEKLY", "20240229")
        self.assertEqual(7, result.returncode)
        self.assertIn("aiHealthAnalysisBatchJob failed with exit code 7", result.stderr)
        self.assertNotIn("END ai_health_analysis.sh", result.stdout)
