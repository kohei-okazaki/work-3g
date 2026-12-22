"""実データや Codex セッションを使わず、警告と Git の差分検出を確認する。"""

import json
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import hooks
import verification as v


class ReminderTest(unittest.TestCase):
    def check(self, *paths, report=""):
        checks = set().union(*(v.required(p) for p in paths))
        return " ".join(hooks.summarize(dict.fromkeys(checks, "未実行")))

    def test_verification_and_audit(self):
        message = self.check(
            "ha-common/src/main/X.java",
            "ha-business/src/main/Y.java",
            "ha-root-front/package-lock.json",
            "ha-root-front/pages/index.test.ts",
        )
        self.assertEqual(message.count("一般 API"), 1)
        self.assertTrue(set(v.JAVA) <= v.required("ha-common/src/main/X.java"))
        self.assertIn("管理 UI", message)
        self.assertIn("脆弱性", message)
        self.assertNotIn("設計", message)

    def test_report_per_area(self):
        changes = ["ha-api/src/test/Test.java", "ha-root-front/tests/a.spec.ts"]
        message = self.check(
            *changes, report="一般 API はテスト成功\n管理 UI は検証予定"
        )
        self.assertIn("一般 API", message)  # 回答の「成功」だけでは抑止しない
        self.assertIn("管理 UI", message)
        for name in ("一般 API", "管理 UI"):
            self.assertIn(name, self.check(*changes, report=None))

    def test_contract_and_design_are_independent(self):
        source = "ha-root-api/src/main/java/auth/request/LoginApiRequest.java"
        general = "ha-docs/content/03_design/02_api/openapi.yaml"
        admin = "ha-docs/content/03_design/05_rootapi/openapi.yaml"
        self.assertIn("契約", self.check(general))
        self.assertIn("管理 UI", self.check(admin))
        self.assertIn(
            "管理 API", self.check(source, general, report="管理 API テスト成功")
        )

    def test_scopes(self):
        for path, expected in [
            ("ha_track/api/serializers.py", "連携 API"),
            ("ha-calc-api/lambda/basic.py", "計算 API"),
            ("ha-business/src/main/java/api/healthinfoapp/request/X.java", "一般 API"),
            ("ha-api/src/main/java/controller/X.java", "一般 API"),
            ("ha-db/src/main/resources/db/migration/V1__x.sql", "MySQL 結合"),
            ("ha-tools/scripts/codex/hooks.py", "ha-tools"),
            ("ha-infra/ci/buildspec-java-ci.yml", "CI"),
            ("ha-infra/terraform/01_applications/modules/main.tf", "脆弱性"),
            ("Dockerfile.ha-api", "脆弱性"),
            ("ha-calc-api/template.yaml", "脆弱性"),
            ("ha_track/requirements-dev.txt", "脆弱性"),
        ]:
            with self.subTest(path=path):
                self.assertIn(expected, self.check(path))
        for path in ["ha-api/src/test/java/controller/X.java", "ha_track/api/util.py"]:
            self.assertNotIn("更新", self.check(path))


class Repository(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name) / "作業 tree"
        self.root.mkdir()
        self.state = Path(tmp.name) / "state"
        self.event = {"session_id": "a", "turn_id": "1", "prompt": "PRIVATE"}
        self.git("init", "-q")
        self.original = self.write("ha-batch/src/main/元 ファイル.java")
        self.git("add", ".")
        self.commit()

    def git(self, *args):
        subprocess.run(["git", *args], cwd=self.root, capture_output=True, check=True)

    def commit(self):
        self.git(
            "-c",
            "user.name=Test",
            "-c",
            "user.email=t@example.invalid",
            "commit",
            "-qm",
            "fixture",
        )

    def write(self, name, text="x"):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")
        return path

    def call(self, name, **fields):
        event = {**self.event, "hook_event_name": name, **fields}
        result = hooks.handle(event, self.root, self.state)
        self.assertLessEqual(set(result), {"systemMessage"})
        return result.get("systemMessage", "")


class TurnTest(Repository):
    def test_preexisting_changes_reedit_and_move(self):
        self.write("ha-root-front/pages/PRIVATE.vue")
        self.write("ha-api/src/test/A.java")
        self.git("add", "ha-api")
        self.assertFalse(self.call("UserPromptSubmit"))
        self.write("ha-docs/content/04_plans/1/spec.md")
        self.write("ha-api/README.md")
        self.assertFalse(self.call("Stop"))
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit")
        self.write("ha-api/src/test/A.java", "changed")
        self.original.rename(self.root / "ha-api/src/test/移動.java")
        self.git("add", "-A")
        message = self.call("Stop", last_assistant_message="PRIVATE")
        self.assertIn("一般 API", message)
        self.assertIn("Batch", message)
        self.assertNotIn("PRIVATE", message)
        for file in self.state.rglob("*.json"):
            self.assertNotIn(b"PRIVATE", file.read_bytes())

    def test_stop_once_and_sessions(self):
        self.call("UserPromptSubmit")
        self.write("ha_track/api/views.py")
        self.call("UserPromptSubmit", session_id="b")
        self.assertFalse(self.call("Stop", session_id="b"))
        self.assertIn("連携 API", self.call("Stop"))
        self.assertFalse(self.call("Stop"))
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit")
        self.write("ha_track/api/views.py", "changed")
        self.assertFalse(self.call("Stop", stop_hook_active=True))

    def test_no_baseline_head_change_and_timeout(self):
        self.state.mkdir()
        v.session_dir(self.state, "a").mkdir()
        self.assertIn("確認できません", self.call("Stop"))
        self.assertFalse(self.call("Stop"))
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit")
        self.write("ha-api/src/test/D.java")
        self.git("add", ".")
        self.commit()
        self.assertIn("HEAD", self.call("Stop"))
        self.event["turn_id"] = "3"
        self.call("UserPromptSubmit")
        with patch(
            "verification.subprocess.run",
            side_effect=subprocess.TimeoutExpired("PRIVATE", 1),
        ):
            message = self.call("Stop")
        self.assertIn("Git", message)
        self.assertNotIn("PRIVATE", message)

    def test_initial_git_error_is_reported_only_at_stop(self):
        with patch.dict("os.environ", GIT_DIR=str(self.root / "missing")):
            self.assertFalse(self.call("UserPromptSubmit"))
        self.assertIn("Git", self.call("Stop"))
        self.assertFalse(self.call("Stop"))

    def test_untracked_reedit_and_new_turn(self):
        path = "ha_track/api/serializers.py"
        self.write(path)
        self.call("UserPromptSubmit")
        self.assertIn("確認できません", self.call("Stop", turn_id="unrelated"))
        self.assertFalse(self.call("Stop", turn_id="unrelated"))
        self.write(path, "different")
        self.assertIn("連携 API", self.call("Stop"))
        self.assertFalse(self.call("Stop"))

    def test_stdin_and_git_failure(self):
        script = self.root / "ha-tools/scripts/codex/hooks.py"
        script.parent.mkdir(parents=True)
        for file in ("hooks.py", "documentation.py", "verification.py"):
            shutil.copyfile(
                Path(hooks.__file__).with_name(file), script.with_name(file)
            )
        for data in [b"{PRIVATE", b"[]", b'{"hook_event_name":"Stop"}']:
            result = subprocess.run(
                [sys.executable, "-IB", str(script)],
                cwd=self.root,
                input=data,
                capture_output=True,
                check=True,
            )
            self.assertEqual(result.stderr, b"")
            self.assertNotIn(b"PRIVATE", result.stdout)
            self.assertLessEqual(set(json.loads(result.stdout)), {"systemMessage"})
        self.call("UserPromptSubmit")
        with patch.dict("os.environ", GIT_DIR=str(self.root / "missing")):
            self.assertIn("Git", self.call("Stop"))


if __name__ == "__main__":
    unittest.main()
