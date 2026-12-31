import assert from "node:assert/strict";
import { readdir, readFile, stat } from "node:fs/promises";
import test from "node:test";
import {
  categories, createSearch, documents, findDocument, primaryLinks, relatedDocuments, searchDocs, sections, shortcuts,
} from "../lib/navigation.mjs";
import nuxt from "../nuxt.config.ts";
import { collectHeadings, currentHeading } from "../lib/headings.mjs";
import { readTheme, saveTheme } from "../lib/theme.mjs";

const { contentPages } = nuxt.appConfig;
const pages = new URL("../pages/", import.meta.url);

test("Wiki の採用版は技術スタックに存在し、画面の実行環境と管理画面のロックに一致する", async () => {
  const versions = nuxt.appConfig.technologyVersions;
  const libraries = await readFile(new URL("wiki/libraries/index.vue", pages), "utf8");
  const names = Array.from(libraries.matchAll(/name: "([^"]+)"/g), match => match[1]);
  assert.ok(names.includes("Spring Boot"));
  for (const name of names) assert.ok(versions[name], name);
  const json = async path => JSON.parse(await readFile(new URL(path, import.meta.url), "utf8"));
  for (const dir of ["ha-docs", "ha-root-front", "ha-dashboard"]) {
    const { engines } = await json(`../../${dir}/package.json`);
    assert.equal(versions["Node.js"], engines.node, dir);
    assert.equal(versions.npm, engines.npm, dir);
  }
  const { packages } = await json("../../ha-root-front/package-lock.json");
  for (const name of ["Nuxt", "Vue", "Vuetify", "Axios"]) {
    assert.equal(versions[name], packages["node_modules/" + name.toLowerCase()].version, name);
  }
});

test("エラーコード一覧とテーブル一覧は表内をスクロールしても列見出しを残す", async () => {
  for (const path of ["wiki/errorcode", "db/tables"]) {
    const source = await readFile(new URL(path + "/index.vue", pages), "utf8");
    assert.match(source, /<v-data-table\b[^>]*\sfixed-header(?=\s|>)/, path);
  }
  const css = await readFile(new URL("../assets/baseLayout.css", import.meta.url), "utf8");
  assert.match(css, /\.v-table--fixed-header\s*>\s*\.v-table__wrapper\s*\{[^}]*max-height:\s*[^;}]*dvh/);
});

test("すべての Vue ページを公開 URL で一度ずつ案内し、本文内のリンクも解決できる", async () => {
  const routes = new Set();
  const links = [];
  for (const name of await readdir(pages, { recursive: true })) {
    const file = name.replaceAll("\\", "/");
    if (!file.endsWith(".vue")) continue;
    const source = await readFile(new URL(file, pages), "utf8");
    const path = source.match(/definePageMeta\(\{ path: "([^"]+)"/)?.[1]
      ?? "/" + file.replace(/(^|\/)index\.vue$/, "");
    routes.add(path);
    for (const [, link] of source.matchAll(/(?:\b(?:href|to)=|\burl: )"(\/[^"]*)"/g)) {
      links.push(link);
    }
  }
  assert.ok(routes.delete("/docs/[...slug].vue"));
  assert.equal(routes.size, 19);
  // 旧サイトの84件に、統合した設計書 3.11 と改名した 3.13 の旧 URL を加える。
  assert.equal(new Set([...routes, ...Object.keys(nuxt.routeRules)]).size, 86);
  assert.deepEqual(["/", ...documents.map(item => item.to)].sort(), [...routes].sort());
  for (const item of contentPages) {
    assert.ok(!routes.has(item.to));
    routes.add(item.to);
  }
  for (const path of links) assert.ok(routes.has(path), path);
  assert.equal(findDocument("/wiki/errorCode/").title, "エラーコード一覧");
  assert.equal(findDocument("/root/api/account/edit"), undefined);
  assert.equal(findDocument("/db/select").section, "DB");
  assert.equal(findDocument("/unknown"), undefined);
});

test("8 カテゴリは実在するページかリポジトリの資料を指す", async () => {
  assert.deepEqual(categories.map(item => item.title), [
    "要件定義", "基本設計", "詳細設計", "実装計画", "運用・開発", "開発用リンク", "DB", "Wiki",
  ]);
  for (const [, path] of primaryLinks) assert.ok(findDocument(path.split("#")[0]), path);
  for (const item of [...categories, ...sections, ...shortcuts, ...sections.flatMap(relatedDocuments)]) {
    if (item.to.startsWith("/")) {
      assert.ok(findDocument(item.to.split("#")[0]), item.to);
    } else {
      const prefix = "https://github.com/kohei-okazaki/work-3g/";
      assert.ok(item.to.startsWith(prefix));
      const [, kind, path] = item.to.slice(prefix.length).match(/^(blob|tree)\/feature\/version1\.0\.0\/(.+)$/);
      const entry = await stat(new URL("../../" + path, import.meta.url));
      assert.ok(kind === "tree" ? entry.isDirectory() : entry.isFile(), path);
    }
  }
});

test("検索はカテゴリ・複数語・全角英数・パスに対応し、遷移先を重複させない", () => {
  assert.equal(searchDocs("基本設計")[0].title, "基本設計");
  assert.equal(searchDocs("設計書").length, 3);
  const search = createSearch(contentPages);
  for (const [term, number] of [
    ["ダッシュボード ログイン", "1.0"], ["バッチ処理 SQS", "3.4"],
    ["管理者サイト　ログインＡＰＩ", "5.1.1"], ["monthlysummary", "3.2"],
    ["/root/api/account/edit", "5.3.2"], ["連携API", "6.0"],
  ]) {
    assert.ok(search(term).some(hit => hit.to.includes("/設計書_" + number + ".")), term);
  }
  assert.equal(search("ＤＢ定義")[0].to, "/db");
  const urls = search("API").map(item => item.to);
  assert.ok(urls.every(url => !Object.hasOwn(nuxt.routeRules, url)));
  assert.equal(urls.length, new Set(urls).size);
  assert.deepEqual(searchDocs("   "), []);
  assert.deepEqual(searchDocs("存在しない検索語"), []);
});

test("目次は H2・H3 の順序、既存 ID を保ち、重複と空見出しを扱う", () => {
  const elements = ["概要", "明細", "明細", "  "].map((textContent, index) => ({
    textContent, tagName: index === 0 ? "H2" : "H3", id: index === 0 ? "intro" : "",
  }));
  const result = collectHeadings(elements);
  assert.deepEqual(result.map(h => [h.level, h.title]), [[2, "概要"], [3, "明細"], [3, "明細"]]);
  assert.equal(result[0].id, "intro");
  assert.equal(new Set(result.map(h => h.id)).size, 3);
  assert.deepEqual(collectHeadings(elements), result);
  assert.deepEqual(collectHeadings([]), []);
  assert.equal(currentHeading([-30, 85, 300], 85), 1);
  assert.equal(currentHeading([100, 400], 85), 0);
  assert.equal(currentHeading([], 85), -1);
});

test("初期テーマと保存した設定を復元し、保存を拒否された場合も閲覧できる", () => {
  const values = new Map();
  const browser = {
    localStorage: { getItem: key => values.get(key), setItem: (key, value) => values.set(key, value) },
    matchMedia: () => ({ matches: true }),
  };
  assert.equal(readTheme(browser), "dark");
  saveTheme(browser, "light");
  assert.equal(readTheme(browser), "light");
  browser.matchMedia = () => ({ matches: false });
  saveTheme(browser, "dark");
  assert.equal(readTheme(browser), "dark");
  values.set([...values.keys()][0], "invalid");
  assert.equal(readTheme(browser), "light");
  Object.defineProperty(browser, "localStorage", { get() { throw new Error("blocked"); } });
  assert.equal(saveTheme(browser, "dark"), false);
  assert.equal(readTheme(browser), "light");
});
