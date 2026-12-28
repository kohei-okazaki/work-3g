"""検証結果と変更内容の結び付け。外部サービスや開発用 DB は使わない。"""

import os
import time
from concurrent.futures import ThreadPoolExecutor
from unittest.mock import patch

import hooks
import verification as v
from test_hooks import Repository


class VerificationTest(Repository):
    def setUp(self):
        super().setUp()
        env = patch.dict(os.environ, CODEX_THREAD_ID="a", CODEX_TOOL_CALL_ID="tool")
        env.start()
        self.addCleanup(env.stop)
        self.call("UserPromptSubmit")
        self.source = self.write("ha-api/src/test/A.java")

    def start(self, *checks):
        return v.begin(self.root, self.state, checks or ["ha-api"])

    def finish(self, run, code=0):
        v.finish(self.root, self.state, run, code)

    def reports(self):
        for module in ("ha-api", *v.SHARED):
            for report in (
                "checkstyle-result.xml",
                "spotbugsXml.xml",
                "site/jacoco/jacoco.xml",
                "surefire-reports/TEST-AppArchitectureTest.xml",
            ):
                self.write(
                    f"{module}/target/{report}",
                    '<testsuite tests="2" errors="0" failures="0" skipped="0"/>',
                )

    def test_prose_cannot_override_missing(self):
        self.assertIn(
            "未実行", self.call("Stop", last_assistant_message="一般 API 全テスト成功")
        )

    def test_success_and_matching_post(self):
        run = self.start()
        self.reports()
        self.finish(run)
        self.assertFalse(
            self.call(
                "PostToolUse",
                tool_name="Bash",
                tool_use_id="tool",
                tool_input={"command": "PRIVATE"},
                tool_response={"exit_code": 0},
            )
        )
        self.assertFalse(self.call("Stop"))
        for f in self.state.rglob("*.json"):
            self.assertNotIn("PRIVATE", f.read_text())
            self.assertNotIn("A.java", f.read_text())

    def test_zero_without_reports(self):
        self.finish(self.start())
        self.assertIn("判定不能", self.call("Stop"))

    def test_failure(self):
        self.finish(self.start(), 37)
        self.assertIn("失敗", self.call("Stop", last_assistant_message="一般 API 成功"))

    def test_missing_tool(self):
        self.finish(self.start(), 127)
        self.assertIn("環境不足", self.call("Stop"))

    def test_not_finished(self):
        self.start()
        self.assertIn("実行中", self.call("Stop"))

    def test_cancelled(self):
        self.finish(self.start(), 130)
        self.assertIn("中断", self.call("Stop"))

    def test_same_mtime_and_size(self):
        run = self.start()
        self.reports()
        self.finish(run)
        stamp = self.source.stat()
        self.source.write_bytes(b"z")
        os.utime(self.source, ns=(stamp.st_atime_ns, stamp.st_mtime_ns))
        self.assertIn("再検証", self.call("Stop"))

    def test_during_verification(self):
        run = self.start()
        self.reports()
        self.source.write_bytes(b"new")
        self.finish(run)
        self.assertIn("再検証", self.call("Stop"))

    def test_no_unrelated_invalidation(self):
        run = self.start()
        self.reports()
        self.finish(run)
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        self.git("add", "ha-api/src")
        self.write("ha_track/api/util.py")
        message = self.call("Stop")
        self.assertIn("連携 API", message)
        self.assertNotIn("一般 API", message)

    def test_no_success_without_matching_tool(self):
        run = self.start()
        self.reports()
        self.finish(run)
        self.call("PostToolUse", tool_name="Bash", tool_use_id="different")
        self.assertIn("判定不能", self.call("Stop"))

    def test_stale_artifacts(self):
        self.reports()
        self.finish(self.start())
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        self.assertIn("判定不能", self.call("Stop"))

    def test_expired_success_in_active_session(self):
        run = self.start()
        self.reports()
        self.finish(run)
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        path = next(self.state.rglob("run-*.json"))
        data = v.read(path)
        data["started"] -= (v.RETENTION + 1) * 10**9
        v.save(path, data)
        self.assertIn("未実行", self.call("Stop"))
        old = time.time() - v.RETENTION - 1
        os.utime(path, (old, old))
        self.call("UserPromptSubmit", turn_id="new")
        self.assertFalse(path.exists())

    def test_missing_report_in_completed_record(self):
        run = self.start()
        self.reports()
        self.finish(run)
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        path = next(self.state.rglob("run-*.json"))
        data = v.read(path)
        data["reports"][next(iter(data["reports"]))] = None
        v.save(path, data)
        self.assertIn("判定不能", self.call("Stop"))

    def test_late_finish(self):
        old = self.start()
        self.finish(self.start(), 37)
        self.reports()
        self.finish(old)
        self.assertIn("失敗", self.call("Stop"))

    def test_other_session_and_branch(self):
        with patch.dict(os.environ, CODEX_THREAD_ID="other"):
            self.assertIsNone(self.start())
        self.git("checkout", "-qb", "new-branch")
        self.assertIn("HEAD", self.call("Stop"))

    def test_broken_record(self):
        self.finish(self.start(), 37)
        next(self.state.rglob("run-*.json")).write_bytes(b"{")
        self.assertIn("判定不能", self.call("Stop"))

    def test_recovery_after_corrupt_result(self):
        self.finish(self.start(), 37)
        next(self.state.rglob("run-*.json")).write_bytes(b"{")
        new = self.start()
        self.reports()
        self.finish(new)
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        self.assertFalse(self.call("Stop"))

    def test_parallel_writes(self):
        with ThreadPoolExecutor(max_workers=2) as pool:
            ids = list(pool.map(lambda _: self.start(), range(2)))
            list(pool.map(lambda key: self.finish(key, 37), ids))
        self.assertEqual(len(set(ids)), 2)
        self.assertIn("失敗", self.call("Stop"))

    def test_user_skip(self):
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit", prompt="今回は検証不要")
        self.source.write_bytes(b"new")
        with patch.dict(os.environ, WORK3G_HOOK_MODE="continue"):
            self.assertIn("未検証", self.call("Stop"))

    def test_continue_once(self):
        with patch.dict(os.environ, WORK3G_HOOK_MODE="continue"):
            event = {**self.event, "hook_event_name": "Stop", "stop_hook_active": False}
            self.assertEqual(
                hooks.handle(event, self.root, self.state)["decision"], "block"
            )
            self.assertFalse(self.call("Stop"))
            self.assertFalse(
                self.call("Stop", turn_id="continued", stop_hook_active=True)
            )

    def test_plan_only_if_explicit(self):
        self.event["turn_id"] = "2"
        self.write("ha-docs/content/04_plans/123/tasks.md", "- [ ] task")
        self.call("UserPromptSubmit", prompt="Issue #123 に対応")
        self.source.write_bytes(b"changed")
        self.assertIn("tasks.md", self.call("Stop"))

    def test_unknown_input(self):
        for key in ("../../x", "", "0" * 4096):
            with self.assertRaises(ValueError):
                v.finish(self.root, self.state, key, 0)

    def test_no_command_or_tool_output_as_proof(self):
        self.assertFalse(
            self.call(
                "PostToolUse",
                tool_name="Bash",
                tool_use_id="other",
                tool_response={"exit_code": 0, "output": "PASS java"},
            )
        )
        self.assertIn("未実行", self.call("Stop"))

    def test_no_double_continue_on_failure(self):
        self.finish(self.start(), 1)
        with patch.dict(os.environ, WORK3G_HOOK_MODE="continue"):
            self.assertIn("失敗", self.call("Stop"))

    def test_link_escape(self):
        with self.assertRaises(ValueError):
            v.safe_path(self.root, "../outside")
        outside = self.state.parent / "outside"
        outside.mkdir()
        linked = self.root / "linked"
        try:
            linked.symlink_to(outside, target_is_directory=True)
        except OSError as exc:
            if getattr(exc, "winerror", None) == 1314:
                self.skipTest("Windows でシンボリックリンクの権限なし")
            raise
        with self.assertRaises(ValueError):
            v.safe_path(self.root, "linked/file")
