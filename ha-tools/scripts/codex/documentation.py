"""仕様に関係する宣言の変更だけを手掛かりにする。文書の内容を自動更新しない。"""

import re
import subprocess

import verification as v

DESIGN = "ha-docs/content/03_design/"
PLANS = "ha-docs/content/04_plans/"
API_DOCS = {v.LABELS[module]: path for path, module in v.CONTRACTS.items()}
BATCH = {
    "HealthInfoFileRegistConfig.java": "0",
    "HealthCheckConfig.java": "1",
    "MonthlyHealthInfoSummaryConfig.java": "2",
    "HealthInfoMigrateConfig.java": "3",
    "AwsSqsImportConfig.java": "4",
    "DailyHealthInfoConfig.java": "6",
    "DailyUserConfig.java": "7",
    "DailyApiLogConfig.java": "8",
    "DailyBatchLogConfig.java": "9",
    "DataPurgeConfig.java": "10",
}
# 画面のディレクトリと設計書番号。別機能の資料では通知を抑止しない。
DASHBOARD = {
    "login": 0,
    "healthinfo": 1,
    "healthinforeference": 2,
    "healthinfofile": 3,
    "dashboard-user": 4,
    "caloriecalc": 5,
    "news": 6,
    "recovery": 7,
    "breathingcapacity": 8,
    "inquiry": 9,
}
ADMIN = {
    "index.vue": 9,
    "login": 1,
    "user": 2,
    "dashboard-user": 3,
    "apidata": 4,
    "healthinfo": 5,
    "news": 6,
    "note": 7,
    "inquiry": 10,
    "job": 11,
}


def design_for(path: str, area: str) -> tuple[str, str] | None:
    """要否を確認する対象と、対応する資料のパスまたは接頭辞。"""
    if path.startswith("ha-db/src/main/resources/db/migration/") and path.endswith(
        ".sql"
    ):
        return "DB 定義", "ha-docs/db/DB.xlsx"
    if path.startswith("ha-dashboard/src/main/resources/templates/") and path.endswith(
        ".html"
    ):
        screen = path.split("/")[5]
        if "/dashboard-user/recovery/" in path:
            screen = "recovery"
        if screen in DASHBOARD:
            return area, DESIGN + f"01_dashboard/設計書_1.{DASHBOARD[screen]}."
    if path.startswith("ha-root-front/pages/") and path.endswith(".vue"):
        screen = path.split("/")[2]
        if screen in ADMIN:
            return area, DESIGN + f"05_rootapi/設計書_5.{ADMIN[screen]}."
    if path.startswith("ha-business/src/main/") and re.search(
        "/(request|response)/", path
    ):
        for package, api in (
            ("healthinfoapp", "一般 API"),
            ("node", "計算 API"),
            ("track", "連携 API"),
        ):
            if f"/api/{package}/" in path:
                return api, API_DOCS[api]
    if (
        (
            area in ("管理 API", "一般 API")
            and "/src/main/" in path
            and re.search(r"/(controller|request|response)/.*\.java$", path)
        )
        or path
        in (
            "ha_track/api/views.py",
            "ha_track/api/serializers.py",
            "ha_track/ha_track/urls.py",
        )
        or (path.startswith("ha-calc-api/lambda/") and path.endswith(".py"))
    ):
        return area, API_DOCS[area]
    if path.startswith("ha-batch/src/main/") and path.endswith("Config.java"):
        return "バッチ", DESIGN + "03_batch/設計書_3." + BATCH.get(
            path.split("/")[-1], "11"
        ) + "."
    if path.startswith("ha-infra/terraform/") and path.endswith(".tf"):
        return "AWS 構成・運用", "ha-infra/terraform/README.md"
    if path == "ha-calc-api/template.yaml":
        return "AWS 構成・運用", "ha-calc-api/README.md"
    if path.endswith("/pom.xml"):
        return "依存構成", "ARCHITECTURE.md"
    if path == ".agents/guidelines/glossary.md":
        return "業務用語", "ha-docs/content/01_requirements/00_system/用語集.md"
    if path == "ha-docs/db/DB.xlsx":
        return "DB マイグレーション", "ha-db/src/main/resources/db/migration/"
    return None


def candidate(path):
    return design_for(path, v.LABELS.get(path.partition("/")[0], ""))


def signature(path, raw):
    if path.endswith(".xlsx"):
        return v.digest(raw.hex())
    text = raw.decode("utf-8", "replace")
    text = re.sub(r"/\*.*?\*/|<!--.*?-->", "", text, flags=re.S)
    if path.endswith(("html", ".vue")):
        text = re.sub(
            r"<(?:script|style)\b.*?</(?:script|style)>", "", text, flags=re.S
        )
        tokens = re.findall(
            r"<(?:form|input|button|select|textarea|v-[\w-]+)\b[^>]*>|(?:action|href|th:field)=[^> ]+",
            text,
        )
    else:
        pattern = r"@(?:\w*Mapping|Request|Json|Path|Valid|Not|Size)|(?:private|public|protected)\s+(?!static)\w[^()]*;|^public record"
        if path.endswith(".py"):
            pattern = r"^def |^class |path\(|\.Field\(|Field\(|request\.|event[\[.]|return [{]|[\"'][\w-]+[\"']\s*:"
        elif path.endswith(".sql"):
            pattern = r"(?i)^(create|alter|drop|rename|add|modify|change|constraint|primary|unique)\b|^\w+\s+(?:varchar|decimal|int|bigint|date|timestamp)"
        elif path.endswith("Config.java") and path.startswith("ha-batch/"):
            pattern = r"@Bean|\.start\(|\.next\(|\.chunk\(|JobBuilder|StepBuilder"
        elif path.endswith("pom.xml"):
            pattern = r"<(module|artifactId|groupId|scope)>"
        elif path.endswith((".tf", ".yaml")):
            pattern = r"^(resource|module|variable|output|data|provider)\b|^\w+\s*[:=]"
        elif path.endswith(".md"):
            pattern = r"."
        tokens = [
            line
            for raw_line in text.splitlines()
            if (line := raw_line.strip())
            and not line.startswith(("//", "#", "--"))
            and re.search(pattern, line)
        ]
    return v.digest(re.sub(r"\s+", "", "".join(tokens)))


def baseline(root, files):
    return {
        v.digest(path): signature(path, v.safe_path(root, path).read_bytes())
        for path, stamp in files.items()
        if stamp and candidate(path)
    }


def explicit_plan(prompt):
    ids = set(re.findall(r"(?:issues/|#|Issue\s+)([0-9]{1,9})\b", prompt, re.I))
    ids.update(re.findall(r"04_plans/([a-zA-Z0-9][\w-]{0,63})(?:/|\s|$)", prompt))
    return ids.pop() if len(ids) == 1 else ""


def plan_checks(root, plan, changes):
    if not isinstance(plan, str) or not re.fullmatch(r"[a-zA-Z0-9][\w-]{0,63}", plan):
        return []
    folder = PLANS + plan + "/"
    if not v.safe_path(root, folder).is_dir():
        return []
    tasks = v.safe_path(root, folder + "tasks.md")
    has_plan = any(
        v.safe_path(root, folder + name).is_file() for name in ("spec.md", "plan.md")
    )
    notes = []
    if tasks.is_file() and tasks.stat().st_size <= v.LIMIT:
        text = tasks.read_text(encoding="utf-8")
        if not changes.get(folder + "tasks.md"):
            notes.append("tasks.md の進捗・検証結果")
        elif not re.search(r"検証|テスト|確認結果|未実施", text):
            notes.append("tasks.md の検証結果")
        if re.search(r"^\s*(?:[-*]|\d+\.)\s+\[ \]", text, re.M):
            notes.append("未完了項目")
    elif has_plan:
        notes.append("tasks.md の進捗・検証結果")
    if notes and has_plan:
        notes.append("受入条件・計画との差")
    return notes


def notices(root, changes, current):
    updated = {path for path, exists in changes.items() if exists}
    notes = set()
    for path, exists in changes.items():
        target = candidate(path)
        if not target:
            continue
        label, doc = target
        before = current["design"].get(v.digest(path))
        if before is None and v.digest(path) not in current["baseline"]:
            # 新規ファイルは HEAD に存在しない。Git 引数は固定のパス指定に限定する。
            try:
                old = v.git(root, "show", "--no-textconv", "HEAD:" + path)
            except subprocess.CalledProcessError:
                old = b""
            before = signature(path, old)
        after = signature(path, v.safe_path(root, path).read_bytes() if exists else b"")
        if before == after:
            continue
        if label in API_DOCS:
            if doc not in updated:
                notes.add(label + " OpenAPI")
            if not any(
                p.startswith(doc.rsplit("/", 1)[0] + "/設計書_") and p.endswith(".md")
                for p in updated
            ):
                notes.add(label + " 詳細設計")
        elif not any(
            p == doc or (doc.endswith((".", "/")) and p.startswith(doc))
            for p in updated
        ):
            notes.add(label)
    if current.get("feature") and not any(
        p.startswith("ha-docs/content/01_requirements/")
        and "要件トレーサビリティ" not in p
        for p in updated
    ):
        notes.add("要件定義")
    if (
        current.get("feature")
        and "ha-docs/content/01_requirements/要件トレーサビリティ.md" not in updated
    ):
        notes.add("要件トレーサビリティ")
    return sorted(notes) + plan_checks(root, current.get("plan", ""), changes)
