import assert from "node:assert/strict";
import { readdir } from "node:fs/promises";
import { fileURLToPath } from "node:url";
import test from "node:test";
import { loadNuxt } from "nuxt/kit";
import nuxt from "../nuxt.config.ts";
import { articleUrl, createSearch, directory, findDocument, searchDocs, source } from "../lib/navigation.mjs";
import { validateContentUrls } from "../lib/content-inventory.mjs";

const rootDir = fileURLToPath(new URL("../", import.meta.url));
const { contentPages } = nuxt.appConfig;

test("Nuxt Content は既存の SPA で Node.js 組み込みの SQLite を使う", () => {
  assert.equal(nuxt.ssr, false);
  assert.ok(nuxt.modules.includes("@nuxt/content"));
  assert.equal(nuxt.content.experimental.sqliteConnector, "native");
  assert.equal(typeof process.getBuiltinModule("node:sqlite").DatabaseSync, "function");
});

test("生成する各記事を検索と直接アクセスで同じ Markdown 原本に解決する", () => {
  const expected = [
    ["要件定義", "/docs/requirements/", "01_requirements/README.md"],
    ["基本設計", "/docs/basic-design/", "02_basic-design/README.md"],
    ["機能一覧", "/docs/design/機能一覧/", "03_design/機能一覧.md"],
  ];
  assert.deepEqual(nuxt.prerender.routes, [...contentPages.map(page => page.to), ...Object.keys(nuxt.routeRules), "/docs-navigation.json", "/docs-search.bin"]);
  assert.equal(new Set(nuxt.prerender.routes).size, contentPages.length + 66 + 2);
  for (const [alias, { redirect }] of Object.entries(nuxt.routeRules)) {
    const target = decodeURI(redirect.split("#")[0]);
    assert.ok(contentPages.find(page => page.to === target)?.aliases?.includes(alias), alias);
  }
  for (const [term, url, file] of expected) {
    assert.equal(searchDocs(term)[0].to, url);
    for (const path of [url, encodeURI(url), encodeURI(url.slice(0, -1))]) {
      assert.equal(findDocument(path, contentPages).file, file);
    }
  }
  for (const path of ["/docs/", "/docs/missing", "/docs/%", "/docs/design/機能一覧.md", "/docs/plans/"]) {
    assert.equal(findDocument(path, contentPages), undefined);
  }
});

test("静的配信用のリンクは日本語とアンカーを保持し、掲載外は GitHub の原本を指す", () => {
  const plugin = nuxt.content.build.markdown.remarkPlugins.contentLinks;
  const transform = plugin.instance(plugin.options);
  function resolve(url) {
    const link = { type: "link", url };
    transform({ children: [{ children: [link] }] }, { id: "docs/01_requirements/README.md" });
    return link.url;
  }
  assert.equal(resolve("../03_design/機能一覧.md"), "/docs/design/機能一覧/");
  assert.equal(resolve("../03_design/機能一覧.md#03_batch"), "/docs/design/機能一覧/#_03_batch");
  assert.equal(resolve("../02_basic-design/README.md#目的別の入口"), "/docs/basic-design/#目的別の入口");
  assert.equal(resolve("./00_system/用語集.md"), "/docs/requirements/00_system/用語集/");
  assert.equal(resolve("../03_design/03_batch/設計書_3.4.AWS%20SQS取込バッチ.md"),
    "/docs/design/03_batch/設計書_3.4.AWS SQS取込バッチ/");
  assert.equal(resolve("../04_plans/1391/plan.md"), "/docs/plans/1391/plan/");
  assert.equal(resolve("../04_plans/1391/tasks.md"), source + "ha-docs/content/04_plans/1391/tasks.md");
  assert.equal(resolve("../04_plans/1439/migration.md"), "/docs/operations/migration/");
  assert.equal(resolve("../../verification.md"), "/docs/operations/verification/");
  assert.equal(resolve("../../food-import.md#障害時の判断"), "/docs/operations/food-import/#障害時の判断");
  assert.equal(resolve("../../pages/"), directory + "ha-docs/pages/");
  assert.equal(resolve("../../db/DB.xlsx"), source + "ha-docs/db/DB.xlsx");
  assert.equal(resolve("../03_design/06_trackapi/openapi.yaml"), source + "ha-docs/content/03_design/06_trackapi/openapi.yaml");
  assert.equal(resolve("../../db/ddl/WORKOUT.sql"), source + "ha-docs/db/ddl/WORKOUT.sql");
  assert.equal(resolve("#調査基準"), "#調査基準");
  assert.equal(resolve("https://example.com/"), "https://example.com/");
  for (const url of ["javascript:alert(1)", "//example.com/", "../../../../outside.md", "%2e%2e/../../../outside.md"]) {
    assert.throws(() => resolve(url), /参照先/);
  }
});

test("画像は GitHub の原本、改行と折りたたみは Markdown の要素に変換する", () => {
  const plugin = nuxt.content.build.markdown.remarkPlugins.contentLinks;
  const tree = { children: [
    { type: "html", value: "<details>\n<summary>図の説明</summary>" },
    { type: "image", url: "例%20%231.png" },
    { type: "html", value: "<br />" },
    { type: "html", value: "<ID>" },
    { type: "html", value: "</details>" },
  ] };
  plugin.instance(plugin.options)(tree, { id: "docs/01_requirements/README.md" });
  const [details] = tree.children;
  assert.equal(details.data.hName, "details");
  const [label, image, br, literal] = details.children;
  assert.equal(label.data.hName, "summary");
  assert.equal(image.url, source.replace("/blob/", "/raw/") + "ha-docs/content/01_requirements/%E4%BE%8B%20%231.png");
  assert.equal(br.type, "break");
  assert.equal(literal.type, "text");
});

test("要件・設計の全原本と個別に許可した計画・検証・運用手順だけを取り込む", async () => {
  // Content は Nuxt モジュールの初期化時に Zod の変換器を登録する。
  const instance = await loadNuxt({ cwd: rootDir, dev: false });
  const config = await import("../content.config.ts").then(module => module.default).finally(() => instance.close());
  assert.deepEqual(Object.keys(config.collections), ["docs"]);
  const { type, source } = config.collections.docs;
  assert.equal(type, "page");

  // Content 自身のファイル解決を通し、意図しない資料や重複の混入を検出する。
  const files = [];
  for (const entry of source) {
    await entry.prepare({ rootDir });
    files.push(...await entry.getKeys());
  }
  const originals = (await readdir(new URL("../content/", import.meta.url), { recursive: true }))
    .map(file => file.replaceAll("\\", "/"))
    .filter(file => /^(01_requirements|02_basic-design|03_design)\/.*\.md$/.test(file))
    .filter(file => !/^03_design\/(?:.*\/)?images\//i.test(file))
    .filter(file => !file.split("/").some(name => /^[._~]/.test(name) || name.includes(".tmp.")));
  const expected = [...originals, "04_plans/1391/plan.md", "04_plans/1439/migration.md", "verification.md", "food-import.md"].sort();
  assert.deepEqual(files.sort(), expected);
  assert.deepEqual(contentPages.map(page => page.file).sort(), expected);
  assert.ok(originals.length >= 93);
});

test("階層を維持し、README と同名記事、大小文字・Unicode の URL 衝突を拒否する", () => {
  const to = file => articleUrl("/docs/design/", file);
  assert.equal(to("01_sample/01_テスト.md"), "/docs/design/01_sample/01_テスト/");
  assert.equal(to("01_sample/README.md"), "/docs/design/01_sample/");
  for (const files of [["foo.md", "foo/README.md"], ["FOO.md", "foo.md"], ["ガ.md", "カ\u3099.md"]]) {
    assert.throws(() => validateContentUrls(files.map(file => ({ file, to: to(file) }))), /重複/);
  }
});

test("Content の既定パスを公開 URL と一致させ、未登録の原本を拒否する", () => {
  function resolve(file) {
    const content = { path: "/03_design" };
    nuxt.hooks["content:file:afterParse"]({ collection: { name: "docs" }, file: { id: "docs/" + file }, content });
    return content.path;
  }
  for (const page of contentPages) assert.equal(resolve(page.file), page.to.slice(0, -1));
  assert.throws(() => resolve("04_plans/1391/tasks.md"), /未登録/);
});

test("追加した各原本は既存検索・日本語 URL と対応し、同名の要件書を区別できる", () => {
  const search = createSearch(contentPages);
  const requirements = contentPages.filter(page => page.file.endsWith("/要件定義書.md"));
  assert.ok(requirements.length >= 6);
  for (const page of contentPages) {
    assert.equal(findDocument(encodeURI(page.to), contentPages).file, page.file);
    assert.ok(search(page.file).some(item => item.to === page.to), page.file);
  }
  assert.equal(search("用語集")[0].to, "/docs/requirements/00_system/用語集/");
  assert.equal(search("要件トレーサビリティ")[0].to, "/docs/requirements/要件トレーサビリティ/");
  assert.equal(search("実行環境と運用")[0].to, "/docs/basic-design/09_infrastructure/実行環境と運用/");
  assert.equal(search("実装計画")[0].to, "/docs/plans/1391/plan/");
  assert.equal(search("品質検証")[0].to, "/docs/operations/verification/");
  assert.equal(search("食品成分表の更新")[0].to, "/docs/operations/food-import/");
  assert.equal(search("開発環境の移行手順")[0].to, "/docs/operations/migration/");
  for (const file of ["plan", "tasks", "java", "python", "frontend", "infra", "result"]) {
    assert.deepEqual(search(`04_plans/1439/${file}.md`), []);
  }
  assert.deepEqual(search("04_plans/1379/tasks.md"), []);
  assert.deepEqual(search("04_plans/1391/tasks.md"), []);
});
