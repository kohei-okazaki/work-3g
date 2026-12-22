"""実際の検証入口と架空のツールを使った、ネットワーク不要の回帰テスト。"""

import json
import os
from pathlib import Path
import shutil
import subprocess
import unittest

import documentation
import hooks
import verification as v
from test_hooks import Repository


class DesignTest(Repository):
    def setUp(self):
        super().setUp()
        self.call("UserPromptSubmit")

    def test_openapi_and_detail(self):
        self.write(
            "ha-root-api/src/main/java/auth/request/LoginApiRequest.java",
            "private String name;",
        )
        self.write("ha-docs/content/03_design/02_api/openapi.yaml")
        self.write("ha-docs/content/04_plans/123/plan.md")
        message = self.call("Stop", last_assistant_message="成功！仕様変更なし")
        self.assertIn("管理 API OpenAPI", message)
        self.assertIn("管理 API 詳細設計", message)
        self.assertNotIn("tasks.md", message)

    def test_matching_documents(self):
        self.write("ha-api/src/main/java/controller/X.java", '@GetMapping("/sample")')
        self.write("ha-docs/content/03_design/02_api/openapi.yaml")
        self.write("ha-docs/content/03_design/02_api/設計書_2.1.登録.md")
        self.assertNotIn("設計", self.call("Stop"))

    def test_format_comment_internal_change(self):
        path = "ha-api/src/main/java/controller/X.java"
        self.write(path, '@GetMapping("/sample")\nprivate void helper() {}')
        self.git("add", path)
        self.commit()
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit")
        self.write(
            path, '// comment\n@GetMapping( "/sample" )\nprivate void internal() {}'
        )
        self.assertNotIn("設計", self.call("Stop"))

    def test_screens(self):
        self.write(
            "ha-dashboard/src/main/resources/templates/login/index.html",
            '<form action="/x"></form>',
        )
        self.write(
            "ha-docs/content/03_design/01_dashboard/設計書_1.1.健康情報登録機能.md"
        )
        self.write("ha-root-front/pages/news/index.vue", "<v-btn>new</v-btn>")
        self.assertIn("設計・計画の確認（Dashboard、管理 UI）", self.call("Stop"))

    def test_db_batch_aws_architecture(self):
        for path, text in (
            (
                "ha-db/src/main/resources/db/migration/V2.sql",
                "ALTER TABLE sample ADD x int;",
            ),
            ("ha-batch/src/main/java/HealthCheckConfig.java", "job.start(step)"),
            (
                "ha-infra/terraform/01_applications/modules/sample.tf",
                'resource "x" "y" {}',
            ),
            ("ha-api/pom.xml", "<artifactId>sample</artifactId>"),
            (".agents/guidelines/glossary.md", "term"),
        ):
            self.write(path, text)
        message = self.call("Stop")
        for area in ("DB 定義", "バッチ", "AWS 構成", "依存構成", "業務用語"):
            self.assertIn(area, message)

    def test_plan_not_guessed(self):
        self.assertFalse(documentation.explicit_plan("#123 #124"))
        self.assertFalse(documentation.explicit_plan("04_plans/../../"))
        self.assertEqual(
            documentation.explicit_plan("04_plans/123-phase2/"), "123-phase2"
        )

    def test_missing_tasks_in_existing_plan(self):
        self.write("ha-docs/content/04_plans/123/plan.md")
        self.event["turn_id"] = "2"
        self.call("UserPromptSubmit", prompt="Issue #123")
        self.write("ha-api/src/test/A.java")
        self.assertIn("tasks.md", self.call("Stop"))

    def test_worktree(self):
        other = self.root.parent / "other"
        self.git("worktree", "add", "--detach", str(other), "HEAD")
        self.assertIn(
            "確認できません",
            hooks.handle(
                {**self.event, "hook_event_name": "Stop"}, other, other / v.STATE
            )["systemMessage"],
        )


@unittest.skipIf(os.name == "nt", "Bash の入口は WSL2 で実行する")
class FlowTest(Repository):
    def setUp(self):
        super().setUp()
        self.state = self.root / v.STATE
        self.write(".gitignore", "target/\n")
        src = Path(hooks.__file__).parent
        for item in ("common.sh", "frontend.sh", "diagnostics.awk"):
            shutil.copyfile(
                src.parent / "verification" / item, self.write(v.SCRIPTS + item)
            )
        shutil.copyfile(
            src / "verification.py",
            self.write("ha-tools/scripts/codex/verification.py"),
        )
        self.npm = self.write(
            "bin/npm",
            """#!/usr/bin/env bash
set -eu
echo PRIVATE
if [[ $4 == typecheck && -n ${FAIL_CHECK:-} ]]; then exit 37; fi
if [[ $4 == test:coverage ]]; then
  mkdir -p ha-root-front/{reports,coverage}
  echo '<testsuites tests="3" failures="0" errors="0" skipped="0"/>' >ha-root-front/reports/junit.xml
  echo '<coverage/>' >ha-root-front/coverage/cobertura-coverage.xml
fi
""",
        )
        self.npm.chmod(0o755)
        self.call("UserPromptSubmit")
        self.write("ha-root-front/components/Button.vue")

    def execute(self, enabled, fail=False):
        env = dict(
            os.environ,
            PATH=str(self.npm.parent) + ":" + os.environ["PATH"],
            CODEX_THREAD_ID="a" if enabled else "",
            CODEX_TOOL_CALL_ID="tool",
            CI="",
            CODEBUILD_BUILD_ID="",
            FAIL_CHECK="1" if fail else "",
        )
        return subprocess.run(
            ["bash", v.SCRIPTS + "frontend.sh"],
            cwd=self.root,
            capture_output=True,
            env=env,
        )

    def test_enabled_disabled(self):
        disabled = self.execute(False)
        self.assertEqual(disabled.returncode, 0)
        self.assertFalse(list(self.state.rglob("run-*.json")))
        enabled = self.execute(True)
        self.assertEqual(
            (enabled.returncode, enabled.stdout, enabled.stderr),
            (0, disabled.stdout, b""),
        )
        self.call("PostToolUse", tool_name="Bash", tool_use_id="tool")
        record = json.loads(next(self.state.rglob("run-*.json")).read_bytes())
        self.assertTrue(record["observed"])
        self.assertNotIn("PRIVATE", str(record))
        self.assertFalse(self.call("Stop"))

    def test_status_preserved(self):
        for enabled in (False, True):
            proc = self.execute(enabled, True)
            self.assertEqual(proc.returncode, 37)
            self.assertIn(b"FAIL typecheck", proc.stderr)
        self.assertIn("失敗 typecheck exit 37", self.call("Stop"))
