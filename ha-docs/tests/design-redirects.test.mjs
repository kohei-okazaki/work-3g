import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import test from "node:test";
import { collectContentPages } from "../lib/content-inventory.mjs";
import { designRedirects } from "../lib/design-redirects.mjs";
import { documents } from "../lib/navigation.mjs";

const pages = collectContentPages();
const redirects = designRedirects(pages);
const oldBatchUrl = "/docs/design/03_batch/設計書_3.11.栄養情報JobSet/";
const oldNutritionUrl = "/docs/design/03_batch/設計書_3.13.栄養情報ファイル連携バッチ/";

test("旧サイトの公開 URL は転送先と通常ページを合わせて84件すべて維持する", async () => {
  const inventory = await readFile(new URL("../content/04_plans/1392/pages.md", import.meta.url), "utf8");
  const paths = [...inventory.matchAll(/^\| \x60(\/[^\x60]*)\x60 \|/gm)].map(match => match[1]);
  assert.equal(new Set(paths).size, 84);
  assert.deepEqual(
    [...redirects.keys(), "/", ...documents.map(page => page.to)].sort(),
    [...paths, oldBatchUrl, oldNutritionUrl].sort(),
  );
  for (const line of inventory.split("\n")) {
    const from = line.match(/^\| \x60(\/[^\x60]*)\x60 \|/)?.[1];
    if (!redirects.has(from)) continue;
    const [, file, folder] = line.match(/\(\.\.\/\.\.\/03_design\/([^)#]+\.md)(?:#([^)]+))?\)/);
    const page = pages.find(item => item.file === "03_design/" + decodeURIComponent(file));
    assert.ok(page, file);
    const [path, anchor] = redirects.get(from).split("#");
    assert.equal(path, page.to, from);
    if (folder) assert.equal(anchor, "_" + folder, from);
  }
});

test("統合した設計書 3.11 の URL は取込バッチの設計書 3.12 に転送する", () => {
  assert.equal(redirects.get(oldBatchUrl), "/docs/design/03_batch/設計書_3.12.栄養情報取込バッチ/");
  assert.ok(!pages.some(page => page.to === oldBatchUrl));
});

test("設計書 3.13 の旧 URL は日次栄養情報データ分析連携バッチへ転送する", () => {
  assert.equal(redirects.get(oldNutritionUrl), "/docs/design/03_batch/設計書_3.13.日次栄養情報データ分析連携バッチ/");
  assert.ok(!pages.some(page => page.to === oldNutritionUrl));
});

test("共通の設計書を参照する画面は該当する見出しに直接移動する", () => {
  for (const [path, anchor] of [
    ["top", "_32-top画面"],
    ["healthinfo/detail", "_32-健康情報詳細画面"],
    ["account/setting", "_34-ユーザ設定変更入力画面"],
  ]) {
    assert.equal(redirects.get("/healthinfoapp/dashboard/" + path).split("#")[1], anchor);
  }
});

test("設計書のファイル名が変わっても旧 URL から新しい記事に移動できる", () => {
  const old = redirects.get("/root/api/login");
  const edited = pages.map(page => page.to === old
    ? { ...page, file: page.file.replace("ログイン", "認証"), to: old.replace("ログイン", "認証") }
    : page);
  assert.equal(designRedirects(edited).get("/root/api/login"), old.replace("ログイン", "認証"));
});

test("旧 URL の転送先が消えたら生成を止める", () => {
  const remaining = pages.filter(page => page.to !== redirects.get("/root/api/login"));
  assert.throws(() => designRedirects(remaining), /転送先が見つかりません: \/root\/api\/login/);
});

test("同一の設計番号があるときは転送先を勝手に選ばない", () => {
  const duplicate = { file: "03_design/05_rootapi/設計書_5.1.1.別名.md", to: "/docs/design/別名/" };
  assert.throws(() => designRedirects([...pages, duplicate]), /設計番号が重複/);
});
