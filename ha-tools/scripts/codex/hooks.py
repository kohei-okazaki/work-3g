"""Codex コマンド Hook の入口。判定とユーザーへの短い通知のみを行う。"""

import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

# -I 起動でも、このファイルと同じディレクトリのモジュールだけを追加する。
sys.path.insert(0, str(Path(__file__).resolve().parent))
import verification as v
import documentation as docs

ROOT = Path(__file__).resolve().parents[3]
ERRORS = (
    OSError,
    ValueError,
    KeyError,
    TypeError,
    IndexError,
    AttributeError,
    subprocess.SubprocessError,
    RecursionError,
)


def warn(message):
    return {"systemMessage": message}


def submit(root, state, folder, turn, prompt):
    # Windows はワークスペースの ACL を継承する。0o700 は別トークンの検証プロセスを遮断する。
    state.mkdir(parents=True, mode=0o777 if os.name == "nt" else 0o700, exist_ok=True)
    v.prune(state, folder)
    folder.mkdir(mode=0o777 if os.name == "nt" else 0o700, exist_ok=True)
    current = {"turn": turn, "created": time.time(), "head": None}
    try:
        head, files = v.snapshot(root)
        current.update(
            head=head,
            baseline={v.digest(path): stamp for path, stamp in files.items()},
            design=docs.baseline(root, files),
        )
    except ERRORS:
        current["head"] = None
    plan = docs.explicit_plan(prompt)
    current.update(
        plan=plan if plan and v.safe_path(root, docs.PLANS + plan).is_dir() else "",
        feature=bool(re.search("機能追加|仕様変更を伴う|仕様を変更|新機能", prompt)),
        skip=bool(
            re.search(
                r"(検証|テスト)(?:の実行)?(?:は|を)?(?:不要|しないで|省略|しなくて|しない)|skip (?:tests|verification)",
                prompt,
                re.I,
            )
        ),
    )
    v.save(folder / "current.json", current)
    return {}


def post_tool(folder, event, turn):
    # コマンドやログ本文を読まず、今回のツール呼出しに紐づいた記録だけを確認する。
    tool = event.get("tool_use_id")
    if (
        event.get("tool_name") != "Bash"
        or not isinstance(tool, str)
        or not tool
        or not folder.is_dir()
    ):
        return {}
    response = event.get("tool_response")
    if (
        isinstance(response, dict)
        and response.get("session_id") is not None
        and response.get("exit_code") is None
    ):
        return {}
    for path in folder.glob(f"run-{v.digest(tool)[:16]}*.json"):
        try:
            data = v.read(path)
        except ValueError:
            # 破損は Stop の results で報告する。同じツールの後続記録は照合を続ける。
            continue
        if data["tool"] != v.digest(tool) or data["turn"] != turn:
            continue
        if data["status"] == "実行中":
            # 完了記録のないプロセスをシェルの終了だけで成功扱いしない。
            continue
        if not data.get("observed"):
            data["observed"] = True
            v.save(path, data)
    return {}


def summarize(results):
    groups = {}
    for check, status in sorted(results.items()):
        if status == "成功":
            continue
        label = v.LABELS.get(check, check)
        if check.startswith("audit-"):
            label = "脆弱性検査 " + check[6:]
        groups.setdefault(status, []).append(label)
    return [
        status + "（" + "、".join(labels) + "）" for status, labels in groups.items()
    ]


def stop(root, folder, turn, event):
    slot = folder / "current.json"
    done = folder / "done.json"
    folder.mkdir(mode=0o777 if os.name == "nt" else 0o700, parents=True, exist_ok=True)
    try:
        previous = v.read(done) if done.exists() else {}
    except ValueError:
        # 直前の継続回数が不明な場合は今回も警告に限定する。
        previous = {"invalid": True}
    if previous.get("turn") == turn:
        return {}
    if not slot.exists() or (current := v.read(slot))["turn"] != turn:
        v.save(done, {"turn": turn})
        return warn("対象ターンの開始状態を確認できません。")
    try:
        slot.replace(done)
    except FileNotFoundError:
        return {}
    if not current["head"]:
        return warn("開始時の Git 差分を確認できません。")
    head, files = v.snapshot(root)
    if head != current["head"]:
        return warn("Git HEAD またはブランチが変わり、検証範囲を確認できません。")
    changes = {
        p: s is not None
        for p, s in files.items()
        if current["baseline"].get(v.digest(p), "absent") != s
    }
    checks = set().union(*(v.required(path) for path in changes))
    if not checks and not any(docs.candidate(path) for path in changes):
        return {}
    results = v.results(folder, head, files, checks)
    items = summarize(results)
    if current["skip"] and items:
        items.insert(0, "指示により未検証")
    notes = docs.notices(root, changes, current)
    if notes:
        items.append("設計・計画の確認（" + "、".join(notes) + "）")
    if not items:
        return {}
    if results and any(status != "成功" for status in results.values()):
        items.append("code-change-verification 参照")
    message = "。".join(items) + "。"
    # 別 turn_id の継続でも、同じ変更に対しては再要求しない。
    key = v.digest(json.dumps(v.fingerprints(files, checks), sort_keys=True))
    can_continue = (
        os.getenv("WORK3G_HOOK_MODE") == "continue"
        and not current["skip"]
        and event.get("stop_hook_active") is False
        and previous.get("continued") != key
        and not previous.get("invalid")
        and set(results.values()) <= {"未実行", "再検証", "成功"}
        and any(s != "成功" for s in results.values())
    )
    if can_continue:
        v.save(done, {"turn": turn, "continued": key})
        return {
            "decision": "block",
            "reason": "不足した検証だけを確認してください。"
            + "。".join(summarize(results)),
        }
    return warn(message)


def handle(event, root, state):
    name = event.get("hook_event_name")
    if name not in ("UserPromptSubmit", "Stop", "PostToolUse") or event.get(
        "stop_hook_active"
    ):
        return {}
    session, turn = event.get("session_id"), event.get("turn_id")
    if not all(isinstance(k, str) and 0 < len(k) <= 256 for k in (session, turn)):
        return warn("ターンを確認できません。")
    folder = v.session_dir(state, session)
    turn = v.digest(turn)
    try:
        if name == "UserPromptSubmit":
            return submit(root, state, folder, turn, event.get("prompt", ""))
        if name == "PostToolUse":
            return post_tool(folder, event, turn)
        return stop(root, folder, turn, event)
    except subprocess.SubprocessError:
        return warn("Git の差分を確認できません。")
    except ERRORS:
        return warn("検証の判定不能。Hook の入力・一時状態を確認してください。")


if __name__ == "__main__":
    try:
        raw = sys.stdin.buffer.read(v.LIMIT + 1)
        if len(raw) > v.LIMIT:
            raise ValueError("input limit")
        data = json.loads(raw)
        output = handle(data, ROOT, v.safe_path(ROOT, v.STATE))
    except ERRORS:
        output = warn("Hook の入力・一時状態を確認できません。")
    print(json.dumps(output))
