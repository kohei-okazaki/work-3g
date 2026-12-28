import assert from "node:assert/strict";
import test from "node:test";
import { articleTitle, articleMetadata, prepareArticle } from "../lib/content-metadata.mjs";
import { articleMenu, menuArticles, menuTrail } from "../lib/menu.mjs";
import { createFullTextSearch, highlightParts } from "../lib/search.mjs";
import { edit, githubUrl, repository, source } from "../lib/navigation.mjs";

const page = {
  to: "/docs/design/01_example/02_設計/", file: "03_design/01_example/02_設計.md",
  section: "詳細設計", title: "設計", icon: "mdi-file",
};

test("明示タイトル、最初の H1、ファイル名の順で補完し、見出しの ID と導入段落を保持する", () => {
  const h1 = { type: "heading", depth: 1, children: [{ value: "本文" }] };
  const tree = { children: [h1, { ...h1, children: [{ value: "別の章" }] }] };
  assert.equal(articleTitle(tree, { title: "指定" }, page.file), "指定");
  assert.equal(articleTitle(tree, { title: " " }, page.file), "本文");
  assert.equal(articleTitle({ children: [] }, {}, page.file), "02_設計");
  const nodes = [["h1", { id: "本文" }, "本文"], ["p", {}, "概要"], ["h2", {}, "内容"]];
  const doc = { body: { value: nodes }, meta: {}, description: "概要" };
  prepareArticle(doc);
  assert.equal(nodes[0][0], "p");
  assert.deepEqual(doc.meta, { headingId: "本文", hasIntro: true });
});

test("連番と数値順、指定順、任意の更新日、検索可否とタグが反映される", () => {
  const item = articleMetadata(page, {});
  assert.equal(item.category, "詳細設計");
  assert.equal(item.order, 2);
  assert.equal(item.search, true);
  assert.equal(item.updatedAt, undefined);
  assert.equal(articleMetadata(page, { updatedAt: "2026-02-30" }).updatedAt, undefined);
  const explicit = { category: "共通", order: 1, tags: ["仕様"], icon: "mdi-book", search: false, updatedAt: "2026-12-24" };
  const first = articleMetadata(page, explicit);
  for (const [key, value] of Object.entries(explicit)) assert.deepEqual(first[key], value);
  assert.ok(first.sortKey < item.sortKey);
  assert.ok(item.sortKey < articleMetadata({ ...page, file: page.file.replace("02_", "10_") }, {}).sortKey);
  assert.throws(() => articleMetadata(page, { search: "false" }));
});

test("階層メニューではページのないフォルダと README の重複を一覧から除く", () => {
  const index = { title: "要件", path: "/docs/requirements" };
  const tree = articleMenu([{ path: "/docs", children: [{ ...index, children: [
    index, { path: index.path + "/例", page: false, title: "例", children: [
      { path: index.path + "/例/詳細", title: "詳細" },
    ] },
  ] }] }]);
  const url = "/docs/requirements/例/詳細/";
  assert.deepEqual(menuArticles(tree).map(item => item.to), ["/docs/requirements/", url]);
  assert.deepEqual(menuTrail(tree, url).map(item => item.title), ["要件定義", "例", "詳細"]);
  assert.deepEqual(menuTrail(tree, "/docs/missing/"), []);
});

test("本文・見出しと既存 Vue を横断し、検索から除外された原本はパスでも表示しない", () => {
  const other = { ...page, to: "/docs/design/索引/", title: "索引", file: "03_design/索引.md" };
  const hidden = { ...page, to: "/docs/design/非表示/", file: "03_design/非表示.md", title: "非表示" };
  const section = { id: page.to.slice(0, -1) + "#登録-1", title: "API-FR-003 登録", titles: ["仕様"],
    category: "共通機能", tags: ["申請処理"], content: "月次健康情報集計と Spring Security" };
  const search = createFullTextSearch([other, page, hidden], [
    { ...section, id: page.to.slice(0, -1), title: "仕様", titles: [], content: "" },
    { ...section, id: "/docs/design/索引", title: "索引", titles: [], tags: [], content: "API-FR-003" }, section,
  ]);
  assert.deepEqual(search("api-fr-003").map(hit => decodeURI(hit.to)), [page.to + "#登録-1", other.to]);
  assert.match(search("健康情報 SPRING")[0].snippet, /月次健康情報集計/);
  assert.equal(search("申請処理 共通機能")[0].title, "仕様");
  assert.equal(search(page.file)[0].title, "仕様");
  assert.equal(search(page.file)[0].category, "共通機能");
  assert.ok(search("DB定義").some(hit => hit.to === "/db"));
  assert.deepEqual(search("非表示"), []);
  assert.deepEqual(search(" "), []);
  assert.deepEqual(highlightParts("<ＡＰＩ>健康情報", "api 健康").filter(p => p.match).map(p => p.text), ["API", "健康"]);
});

test("GitHub 閲覧・編集は同じブランチでファイル名だけをセグメントごとに符号化する", () => {
  assert.equal(edit, source.replace("/blob/", "/edit/"));
  for (const base of [source, edit]) {
    assert.ok(base.startsWith(repository + "/"));
    const path = "ha-docs/content/見出し #1%[例]?.md";
    const url = new URL(githubUrl(path, base));
    assert.equal(url.search + url.hash, "");
    assert.equal(decodeURIComponent(url.href), base + path);
  }
});
