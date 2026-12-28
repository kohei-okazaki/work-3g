import { spawnSync } from "node:child_process";
import { randomUUID } from "node:crypto";
import { existsSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { digest, docs, job, localFile, save } from "./targets.mjs";

// 引数は固定。選択条件をシェルに渡さず、ブラウザーとサーバーの生ログをレポートに残さない。
function launch(module, id) {
  const env = { ...process.env, HA_DOCS_RUN: id, HA_DOCS_CAPTURE: module };
  const options = { cwd: join(docs, ".."), env, stdio: "ignore", windowsHide: true };
  console.log(module + " のローカル結合試験を起動します。");
  if (module === "dashboard") {
    return spawnSync(process.execPath, [process.env.npm_execpath, "--prefix", "ha-dashboard", "run", "test:e2e"], options).status;
  }
  const args = ["-B", "-ntp", "-f", "ha-pom/pom.xml", "-pl", ":ha-root-api", "-am", "test",
    "-P", "local", "-Dgroups=integration", "-Dtest=RootSessionPlaywrightIT", "-Dsurefire.failIfNoSpecifiedTests=false"];
  if (process.platform === "win32") {
    return spawnSync("mvn " + args.join(" "), { ...options, shell: true }).status;
  }
  return spawnSync("mvn", args, options).status;
}

export function capture(root, rows, start = launch) {
  const id = randomUUID();
  const run = job(root, id);
  const ids = rows.map(row => row.id);
  save(localFile(run, "targets.json"), JSON.stringify(ids));
  // 中断した取得を前回の成功分と取り違えないよう、起動前に新しい実行へ切り替える。
  save(localFile(root, ".screenshots/current"), id);
  const modules = [...new Set(rows.filter(r => r.enabled).map(r => r.module))];
  const passed = [];
  for (const module of modules) {
    if (start(module, id) === 0) passed.push(module);
  }
  save(localFile(run, "complete.json"), JSON.stringify(passed));
  return run;
}

export function loadCapture(root, rows) {
  const id = readFileSync(localFile(root, ".screenshots/current"), "utf8");
  const run = job(root, id);
  const ids = JSON.parse(readFileSync(localFile(run, "targets.json"), "utf8"));
  return { run, rows: rows.filter(row => ids.includes(row.id)) };
}

export function captured(run, row, passed) {
  if (!row.enabled) return { status: "SKIPPED" };
  const failure = localFile(run, "failure/" + row.id);
  if (existsSync(failure)) {
    const reason = readFileSync(failure, "utf8").trim();
    const known = /^(?:setup|operation|ready|capture|route|safety|size|missing|login)(?: (?:dashboard|rootfront|capture)\.mjs:\d+)?$/;
    return { status: "FAILED", reason: known.test(reason) ? reason : "capture" };
  }
  const path = localFile(run, "actual/" + row.file);
  const hash = localFile(run, "success/" + row.id);
  if (!existsSync(path) || !existsSync(hash)) return { status: "FAILED", reason: "missing" };
  if (!passed.includes(row.module)) return { status: "FAILED", reason: "integration" };
  const bytes = readFileSync(path);
  if (digest(bytes) !== readFileSync(hash, "utf8")) return { status: "FAILED", reason: "modified" };
  return { status: "PASS", bytes };
}

function review(results, counts) {
  const lines = ["# 画面キャプチャの比較", "", "全" + results.length + "枚　" +
    Object.entries(counts).map(([key, count]) => key + " " + count).join("　"), ""];
  const details = results.filter(item => item.status !== "PASS" || item.changed);
  if (!details.length) return lines.join("\n") + "\n設定した条件で差分はありません。\n";
  lines.push("| 判定 | モジュール | 対象 | 画面名 | 差分率・失敗理由 | 画像 |", "| --- | --- | --- | --- | --- | --- |");
  for (const item of details) {
    const links = [["変更前", item.before], ["変更後", item.after], ["差分", item.diff]]
      .filter(([, path]) => path).map(([label, path]) => "[" + label + "](" + path + ")");
    const detail = item.reason ?? (item.changed ? (item.ratio * 100).toFixed(4) + "%（" + item.changed + " px）" : "—");
    lines.push("| " + [item.status, item.module, item.id, item.screenName, detail, links.join(" · ")].join(" | ") + " |");
  }
  return lines.join("\n") + "\n";
}

export function report(run, command, results) {
  const counts = { PASS: 0, CHANGED: 0, NEW: 0, FAILED: 0, SKIPPED: 0 };
  for (const row of results) {
    counts[row.status]++;
    if (row.status !== "PASS") console.log(row.status, row.module, row.id, row.screenName, row.reason ?? row.changed ?? "");
  }
  const summary = { command, total: results.length, ...counts };
  const file = localFile(run, command + ".json");
  save(file, JSON.stringify({ summary, results }, null, 2) + "\n");
  if (command === "check") save(localFile(run, "check.md"), review(results, counts));
  console.log(summary, file);
  return counts.FAILED ? 1 : command === "check" && (counts.CHANGED || counts.NEW) ? 2 : 0;
}

export function inspect(run, rows) {
  const path = localFile(run, "complete.json");
  const passed = existsSync(path) ? JSON.parse(readFileSync(path, "utf8")) : [];
  return rows.map(row => {
    const { id, module, featureId, screenName, device, file } = row;
    const { bytes, ...result } = captured(run, row, passed);
    return {
      row, bytes,
      info: { id, module, featureId, screenName, device, ...result, after: bytes ? "actual/" + file : null },
    };
  });
}
