import { existsSync, lstatSync, mkdirSync, readFileSync, writeFileSync, renameSync } from "node:fs";
import { createHash, randomUUID } from "node:crypto";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";
import { devices, folders, screens, threshold } from "./config.mjs";

export const docs = fileURLToPath(new URL("../", import.meta.url));
const kebab = /^[a-z][a-z0-9]*(?:-[a-z0-9]+)*$/;
const feature = /^\d+(?:\.\d+)+$/;

export function targets(entries = screens) {
  const ids = new Set();
  const result = [];
  for (const screen of entries) {
    const { module, featureId, screenId, screenName, path, authentication, outputName, scenario, readySelector, enabled } = screen;
    if (!Object.hasOwn(folders, module) || !feature.test(featureId) ||
        !featureId.startsWith(module === "dashboard" ? "1." : "7.") ||
        !kebab.test(outputName) || screenId !== featureId + "/" + outputName ||
        !screenName?.trim() || !scenario?.trim() || !readySelector?.trim() ||
        !/^\/(?!\/)[\w/{}?=-]*$/.test(path) ||
        typeof authentication !== "boolean" || typeof enabled !== "boolean" ||
        ![undefined, true, false, "pc", "sp"].includes(screen.overlay) ||
        !Array.isArray(screen.devices) || !screen.devices.length) {
      throw new Error("画面設定が不正です: " + screenId);
    }
    for (const device of screen.devices) {
      const id = screenId + "-" + device;
      if (!Object.hasOwn(devices, device) || ids.has(id)) throw new Error("端末または出力名が不正です: " + id);
      ids.add(id);
      const file = folders[module] + "/images/" + id + ".png";
      const overlay = screen.overlay === true || screen.overlay === device;
      result.push({ ...screen, id, device, file, overlay });
    }
  }
  return result;
}

export function options(args) {
  const result = { threshold };
  const seen = new Set();
  for (const arg of args) {
    const [, key, value] = /^--(module|feature|device|screen|threshold)=(.+)$/.exec(arg) ?? [];
    if (!key || seen.has(key)) throw new Error("引数が不正または重複しています。");
    seen.add(key);
    if (key === "threshold") {
      if (!/^(0(\.\d+)?|1(\.0+)?)$/.test(value)) throw new Error("閾値は0〜1で指定してください。");
      result.threshold = Number(value);
    } else result[key] = value;
  }
  return result;
}

export function select(rows, { module, feature: number, device, screen }) {
  const selected = rows.filter(row =>
    (!module || module === row.module) && (!number || number === row.featureId) &&
    (!device || device === row.device) && (!screen || screen === row.outputName || screen === row.screenId));
  if (!selected.length) throw new Error("指定したキャプチャ対象がありません。");
  return selected;
}

// 登録済みパスだけを使用し、原本・作業先とも途中のリンクやジャンクションを拒否する。
export function localFile(root, relative) {
  let file = root;
  for (const part of relative.split("/")) {
    if (!part || part === "." || part === ".." || /[\\:]/.test(part)) throw new Error("パスが不正です。");
    file = join(file, part);
    const stat = lstatSync(file, { throwIfNoEntry: false });
    if (stat && !stat.isDirectory() && !stat.isFile()) throw new Error("リンクは使用できません。");
  }
  return file;
}

export function save(file, bytes) {
  mkdirSync(dirname(file), { recursive: true });
  const temp = file + "." + randomUUID() + ".tmp";
  writeFileSync(temp, bytes, { flag: "wx" });
  renameSync(temp, file);
}

export function digest(bytes) {
  return createHash("sha256").update(bytes).digest("hex");
}

export function job(root, id) {
  if (!/^[a-f0-9-]{36}$/.test(id)) throw new Error("撮影IDが不正です。");
  return localFile(root, ".screenshots/" + id);
}

export function baseline(root, row) {
  const path = localFile(root, "content/03_design/" + row.file);
  return { path, bytes: existsSync(path) ? readFileSync(path) : null };
}
