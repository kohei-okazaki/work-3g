"""検証の対象、入力、完了記録。スクリプトの合否判定やテスト実行は既存の入口に任せる。"""

import hashlib
import json
import os
from pathlib import Path
import re
import secrets
import stat
import shutil
import subprocess
import sys
import tempfile
import time

ROOT = Path(__file__).resolve().parents[3]
STATE = "target/codex-hooks-v1"
SCRIPTS = "ha-tools/scripts/verification/"
SHARED = ("ha-common", "ha-db", "ha-business")
JAVA = ("ha-api", "ha-dashboard", "ha-batch", "ha-root-api")
PYTHON = ("ha_track", "ha-calc-api")
STACKS = ("01_applications", "02_analytics")
FRONT = "ha-root-front"
APIS = dict(
    zip(
        ("02_api", "04_calcapi", "05_rootapi", "06_trackapi"),
        ("ha-api", "ha-calc-api", "ha-root-api", "ha_track"),
    )
)
CONTRACTS = {f"ha-docs/content/03_design/{d}/openapi.yaml": m for d, m in APIS.items()}
EXTRA = {
    "contract": ("ha-api",),
    "mysql": ("ha-db",),
    "playwright": ("ha-dashboard",),
    "front-e2e": (FRONT,),
    "audit-npm": (FRONT, "ha-docs"),
    "audit-python": PYTHON,
    "audit-tools": ("ha-tools",),
    "audit-iac": (*STACKS, "ha-calc-api"),
    "hooks": ("ha-tools/scripts/codex",),
    "scripts": ("ha-tools/scripts/verification",),
}
STANDARD = (*JAVA, *PYTHON, FRONT, *STACKS)
CHECKS = {*STANDARD, *EXTRA}
LABELS = {
    "ha-api": "一般 API",
    "ha-root-api": "管理 API",
    "ha-dashboard": "Dashboard",
    "ha-batch": "Batch",
    "ha_track": "連携 API",
    "ha-calc-api": "計算 API",
    FRONT: "管理 UI",
    "mysql": "MySQL 結合",
    "contract": "API 契約",
    "playwright": "Dashboard E2E",
    "front-e2e": "管理 UI E2E",
    "scripts": "検証スクリプト",
    "hooks": "ha-tools Hooks",
    "audit-image": "イメージ脆弱性検査",
    "manual": "個別検証",
    "ci": "CI",
}
LIMIT = 4 * 1024 * 1024
RETENTION = 7 * 86400


def required(path):
    """変更から必要な検証を決める。共通検証は対象を展開して和を取る。"""
    if path in CONTRACTS:
        api = CONTRACTS[path]
        return {api} | (
            {"contract"}
            if api == "ha-api"
            else {FRONT}
            if api == "ha-root-api"
            else set()
        )
    if path.endswith((".md", ".rst")) or path.startswith(
        ("ha-docs/content/", "ha-docs/db/")
    ):
        return set()
    module = path.partition("/")[0]
    if path.startswith(SCRIPTS):
        name = path[len(SCRIPTS) :]
        affected = {
            "java.sh": JAVA,
            "frontend.sh": (FRONT,),
            "python.sh": PYTHON,
            "terraform.sh": STACKS,
            "test.sh": (),
            "test_security.py": (),
            "security.py": (
                "audit-tools",
                "audit-npm",
                "audit-python",
                "audit-iac",
                "audit-image",
            ),
            "audit-python.sh": ("audit-tools", "audit-python"),
            "install-trivy.sh": ("audit-iac", "audit-image"),
        }
        return {"scripts", *affected.get(name, STANDARD)}
    if path.startswith(("ha-tools/scripts/codex/", ".codex/hooks.json")):
        return {"hooks"}
    if path.startswith(("ha-tools/config/", "ha-tools/ci/")) or module in (
        *SHARED,
        "ha-pom",
    ):
        checks = set(JAVA)
        if module == "ha-db" and ("/mapper/" in path or "/migration/" in path):
            checks.add("mysql")
        if path.startswith("ha-business/src/main/") and "/api/healthinfoapp/" in path:
            checks.add("contract")
        return checks
    if path.startswith(
        ("ha-infra/terraform/", ".agents/skills/terraform-development/scripts/")
    ):
        stack = path.split("/")[2]
        return ({stack} if stack in STACKS else set(STACKS)) | {"audit-iac"}
    if path.startswith(("ha-infra/ci/", "ha-infra/cd/", ".github/workflows/")):
        return {"ci"}
    if path.startswith("Dockerfile."):
        return {"audit-image"}
    checks = (
        {module}
        if module in STANDARD
        else {"manual"}
        if module in ("ha-tools", "ha-docs")
        else set()
    )
    if path.startswith(
        ("ha-dashboard/src/main/resources/templates/", "ha-dashboard/frontend/")
    ):
        checks.add("playwright")
    if path.startswith("ha-root-front/pages/"):
        checks.add("front-e2e")
    if path.startswith("ha-api/src/main/") and "/controller/" in path:
        checks.add("contract")
    if path == "ha-calc-api/template.yaml":
        checks.add("audit-iac")
    if module in (FRONT, "ha-docs") and path.endswith(
        ("/package.json", "/package-lock.json")
    ):
        checks.add("audit-npm")
    if re.search(r"/(requirements[^/]*\.txt|pyproject\.toml|uv\.lock)$", path):
        checks.add("audit-tools" if module == "ha-tools" else "audit-python")
    return checks


def digest(text):
    return hashlib.sha256(text.encode("utf8", "surrogateescape")).hexdigest()


def safe_path(root, relative):
    path = root / relative
    if not path.is_relative_to(root) or ".." in path.parts or path.resolve() != path:
        raise ValueError("invalid path")
    return path


def git(root, *args, **kw):
    exe = (
        "git.exe"
        if re.match(r"^/mnt/[a-z]/", str(root)) and shutil.which("git.exe")
        else "git"
    )
    return subprocess.run(
        [exe, "--no-optional-locks", *args],
        cwd=root,
        capture_output=True,
        timeout=1.25,
        check=True,
        **kw,
    ).stdout


def snapshot(root):
    """変更候補だけをハッシュ化。ステージ状態だけが変わっても入力は同一。"""
    raw = git(
        root,
        "status",
        "--porcelain=v2",
        "-z",
        "--branch",
        "--no-ahead-behind",
        "--untracked-files=all",
        "--no-renames",
    )
    head = []
    files = {}
    size = 0
    parents = set()
    for row in raw.decode("utf8", "surrogateescape").split("\0"):
        if row.startswith(("# branch.oid ", "# branch.head ")):
            head.append(row)
        elif row.startswith(("1 ", "? ", "u ")):
            path = row.split(" ", {"1": 8, "?": 1, "u": 10}[row[0]])[-1]
            if (
                path.startswith(("target/", ".env", "node_modules/"))
                or re.search(
                    r"/(target|node_modules|__pycache__|\.venv|\.terraform|\.env[^/]*)/",
                    path,
                )
                or Path(path).name.startswith(".env")
            ):
                continue
            file = root / path
            if file.parent not in parents:
                safe_path(root, file.parent)
                parents.add(file.parent)
            try:
                info = file.lstat()
                size += info.st_size
                if (
                    not stat.S_ISREG(info.st_mode)
                    or size > 64 * 1024 * 1024
                    or len(files) >= 3000
                ):
                    raise ValueError("snapshot limit")
                files[path] = hashlib.sha256(file.read_bytes()).hexdigest()
            except FileNotFoundError:
                files[path] = None
    if len(head) != 2:
        raise ValueError("HEAD")
    return digest("\0".join(head)), files


def fingerprints(files, checks):
    """同じモジュールと依存先の全差分を含める。作業開始前の変更も検証入力。"""
    groups = {key: [] for key in checks}
    for path, stamp in sorted(files.items()):
        if path.endswith((".md", ".rst")):
            continue
        affected = required(path)
        for key in groups:
            if (
                key in affected
                or (
                    not key.startswith("audit-")
                    and affected.intersection(EXTRA.get(key, ()))
                )
                or (
                    key == "mysql"
                    and path.partition("/")[0] in ("ha-common", "ha-db", "ha-pom")
                )
            ):
                groups[key].append((path, stamp))
    return {key: digest(json.dumps(rows)) for key, rows in groups.items()}


def save(path, data):
    with tempfile.NamedTemporaryFile(dir=path.parent, mode="w", delete=False) as tmp:
        json.dump(data, tmp, separators=(",", ":"))
    os.replace(tmp.name, path)


def read(path):
    if path.is_symlink() or path.stat().st_size > LIMIT:
        raise ValueError("invalid state")
    data = json.loads(path.read_bytes())
    if not isinstance(data, dict):
        raise ValueError("invalid state")
    return data


def session_dir(state, session):
    if not isinstance(session, str) or not 0 < len(session) <= 256:
        raise ValueError("invalid session")
    return safe_path(state, digest(session))


def prune(state, current):
    """生成した期限切れファイルだけを回収。読めない状態を成功にしない。"""
    cutoff = time.time() - RETENTION
    sessions = 0
    for folder in state.iterdir():
        if (
            not re.fullmatch("[a-f0-9]{64}", folder.name)
            or folder.is_symlink()
            or not folder.is_dir()
        ):
            continue
        if folder != current and folder.stat().st_mtime >= time.time() - 86400:
            sessions += 1
            continue
        count = 0
        for path in folder.iterdir():
            if (
                not re.fullmatch(r"(?:current|done|run-[0-9a-f]{32})\.json", path.name)
                or path.is_symlink()
            ):
                continue
            try:
                if path.stat().st_mtime < cutoff:
                    path.unlink(missing_ok=True)
                else:
                    count += 1
            except FileNotFoundError:
                continue
        if folder == current:
            continue
        if not count and not any(folder.iterdir()):
            folder.rmdir()
        else:
            sessions += 1
    if sessions >= 128:
        raise ValueError("session limit")


def begin(root, state, checks):
    session = os.getenv("CODEX_THREAD_ID")
    if not session or not checks or not set(checks) <= CHECKS:
        return None
    folder = session_dir(state, session)
    if not (folder / "current.json").exists():
        return None
    current = read(folder / "current.json")
    if current.get("closed") or time.time() - current["created"] > 86400:
        return None
    if len(list(folder.glob("run-*.json"))) >= 256:
        raise ValueError("record limit")
    head, files = snapshot(root)
    if head != current["head"]:
        return None
    key = digest(os.getenv("CODEX_TOOL_CALL_ID", ""))[:16] + secrets.token_hex(8)
    data = dict(
        turn=current["turn"],
        head=head,
        started=time.time_ns(),
        tool=digest(os.getenv("CODEX_TOOL_CALL_ID", "")),
        inputs=fingerprints(files, checks),
        reports=reports(root, checks),
        status="実行中",
    )
    save(folder / f"run-{key}.json", data)
    return key


def report_paths(key):
    if key in JAVA:
        for module in (*SHARED, key):
            for name in (
                "checkstyle-result.xml",
                "spotbugsXml.xml",
                "site/jacoco/jacoco.xml",
                "surefire-reports/TEST-*ArchitectureTest.xml",
            ):
                yield f"{module}/target/{name}"
    elif key in PYTHON:
        yield key + "/coverage.xml"
    elif key == FRONT:
        yield FRONT + "/reports/junit.xml"
        yield FRONT + "/coverage/cobertura-coverage.xml"
    elif key == "contract":
        yield "ha-api/target/surefire-reports/TEST-*HealthInfoOpenApiIntegrationTest.xml"
    elif key == "mysql":
        yield "ha-db/target/surefire-reports/TEST-*MapperMySqlTest.xml"
    elif key == "playwright":
        yield "ha-dashboard/target/playwright.xml"
    elif key == "front-e2e":
        yield "ha-root-front/reports/e2e.xml"
    elif key.startswith("audit-"):
        for module in {
            "audit-iac": (*STACKS, "cloudformation"),
            "audit-tools": ("ha-tools-db", "ha-tools-ha-api-test"),
        }.get(key, EXTRA[key]):
            yield f"target/security/{module}.json"


def reports(root, checks):
    """ファイルシステムの時刻精度に依存せず、開始前と同じ成果物を除外する。"""
    result = {}
    for pattern in {p for key in checks for p in report_paths(key)}:
        result[pattern] = None
        for path in root.glob(pattern):
            if not path.is_file() or path.resolve() != path:
                continue
            stat = path.stat()
            if not stat.st_size:
                continue
            if "surefire-reports" in pattern or pattern.endswith(
                ("junit.xml", "playwright.xml", "e2e.xml")
            ):
                with path.open("rb") as stream:
                    header = stream.read(4096)
                counts = {
                    k: int(n)
                    for k, n in re.findall(
                        rb'\b(tests|skipped|errors|failures)="(\d+)"', header
                    )
                }
                if (
                    counts.get(b"tests", 0) <= counts.get(b"skipped", 0)
                    or counts.get(b"errors", 0)
                    or counts.get(b"failures", 0)
                ):
                    continue
            result[pattern] = [stat.st_mtime_ns, stat.st_size, stat.st_ino]
            break
    return result


def safe_step(step):
    return (
        step
        if re.fullmatch(
            r"missing-tool|java|dashboard-audit|eslint|typecheck|vitest|"
            r"(ha_track|ha-calc-api)-(ruff|format|system|tests|coverage|xml)|"
            r"(01_applications|02_analytics)(-modules)?",
            step,
        )
        else ""
    )


def finish(root, state, key, code, step=""):
    if not re.fullmatch("[0-9a-f]{32}", key) or not 0 <= code <= 255:
        raise ValueError("invalid result")
    path = session_dir(state, os.environ["CODEX_THREAD_ID"]) / f"run-{key}.json"
    data = read(path)
    checks = data["inputs"].keys()
    if not checks or not set(checks) <= CHECKS or data["status"] != "実行中":
        raise ValueError("invalid record")
    head, files = snapshot(root)
    after = reports(root, checks) if not code else {}
    step = safe_step(step)
    if code in (126, 127) or step == "missing-tool":
        status = "環境不足"
    elif code in (130, 137, 143):
        status = "中断"
    elif code:
        status = "失敗"
    elif data["head"] != head or data["inputs"] != fingerprints(files, checks):
        status = "再検証"
    elif any(
        not value or value == data["reports"].get(path) for path, value in after.items()
    ):
        status = "判定不能"
    else:
        status = "成功"
    data.update(
        status=status, code=code, step=step, finished=time.time_ns(), reports=after
    )
    save(path, data)


def results(folder, head, files, checks):
    latest = {}
    damaged = 0
    current = fingerprints(files, checks)
    cutoff = time.time_ns() - RETENTION * 10**9
    for path in folder.glob("run-*.json"):
        try:
            data = read(path)
            if (
                not isinstance(data.get("inputs"), dict)
                or type(data.get("started")) is not int
                or not isinstance(data.get("head"), str)
                or "status" not in data
            ):
                raise ValueError("invalid record")
        except (ValueError, TypeError):
            # 破損前の成功を流用しない。再検証で作った新しい記録から復旧できる。
            damaged = max(damaged, path.lstat().st_mtime_ns)
            continue
        if data["head"] != head or data["started"] < cutoff:
            continue
        for key in checks.intersection(data["inputs"]):
            if key in latest and latest[key][0] >= data["started"]:
                continue
            status = data["status"]
            if status not in (
                "実行中",
                "環境不足",
                "中断",
                "失敗",
                "成功",
                "再検証",
                "判定不能",
            ):
                raise ValueError("invalid status")
            if status == "成功" and (
                data.get("code") != 0
                or data.get("finished", 0) < data["started"]
                or data.get("observed") is not True
                or any(not data["reports"].get(p) for p in report_paths(key))
            ):
                status = "判定不能"
            if data["inputs"][key] != current[key]:
                status = "再検証"
            if status in ("失敗", "環境不足", "中断") and type(data.get("code")) is int:
                status += f" {safe_step(data.get('step', ''))} exit {data['code']}"
            latest[key] = (data["started"], status)
    return {
        k: "判定不能"
        if damaged and latest.get(k, (0,))[0] <= damaged
        else latest.get(k, (0, "未実行" if k in CHECKS else "判定不能"))[1]
        for k in checks
    }


if __name__ == "__main__":
    try:
        state = safe_path(ROOT, STATE)
        if sys.argv[1] == "begin":
            print(begin(ROOT, state, sys.argv[2:]) or "")
        elif sys.argv[1] == "finish":
            finish(ROOT, state, sys.argv[2], int(sys.argv[3]), sys.argv[4])
        else:
            raise ValueError("usage")
    except (
        OSError,
        ValueError,
        KeyError,
        TypeError,
        IndexError,
        subprocess.SubprocessError,
    ):
        sys.exit(1)
