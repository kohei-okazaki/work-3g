import { docs, options, select, targets } from "./targets.mjs";
import { capture, inspect, loadCapture, report } from "./run.mjs";

async function main([command, ...args]) {
  const filter = options(args);
  const all = targets();
  if (command === "capture") {
    const rows = select(all, filter);
    const run = capture(docs, rows);
    return report(run, command, inspect(run, rows).map(item => item.info));
  }
  if (command !== "check" && command !== "update") throw new Error("操作を確認してください。");
  const { run, rows } = loadCapture(docs, all);
  const selection = select(rows, filter);
  const { compare } = await import("./compare.mjs");
  const results = await compare(docs, run, selection, filter.threshold, command === "update");
  return report(run, command, results);
}

try {
  process.exitCode = await main(process.argv.slice(2));
} catch (error) {
  // パスやプロセス起動時の入力をそのまま出さない。
  console.error(error.code === "ENOENT" ? "取得結果または実行環境がありません。先に capture を実行してください。" :
    /^[一-龠ぁ-んァ-ヴ]/.test(error.message) ? error.message : "実行に失敗しました。設定と検証環境を確認してください。");
  process.exitCode = 1;
}
