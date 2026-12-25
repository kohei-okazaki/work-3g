import assert from "node:assert/strict";
import { readFile, readdir } from "node:fs/promises";
import { join, posix, relative } from "node:path";
import { fileURLToPath } from "node:url";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import { gunzipSync } from "node:zlib";
import { documents } from "../../lib/navigation.mjs";
import { collectContentPages } from "../../lib/content-inventory.mjs";
import { articleMenu, menuArticles } from "../../lib/menu.mjs";
import { assertPublishable } from "../../lib/publication.mjs";

const contentPages = collectContentPages();

// npm run generate の後に実行する。通常の単体テストは生成物に依存させない。
const root = new URL("../../.output/public/", import.meta.url);

test("配信先には画面と指定した静的資材だけを含め、ダンプの内容も検査する", async () => {
  const files = await readdir(root, { recursive: true, withFileTypes: true });
  const allowed = [
    /^(?:200|404|index)\.html$/, /\/index\.html$/,
    /^favicon\.(?:svg|ico)$/, /^wiki\/.+\.png$/,
    /^_nuxt\/[^/]+\.(?:js|css|woff2|wasm)$/,
    /^_nuxt\/builds\/(?:latest|meta\/[\w-]+)\.json$/,
    /^docs-navigation\.json$/, /^docs-search\.bin$/, /^__nuxt_content\/docs\/sql_dump\.txt$/,
  ];
  for (const file of files) {
    if (file.isDirectory()) continue;
    const path = relative(fileURLToPath(root), join(file.parentPath, file.name)).replaceAll("\\", "/");
    assert.ok(file.isFile() && allowed.some(rule => rule.test(path)), path);
    if (!/\.(?:html|js|css|json|txt|svg)$/.test(path)) continue;
    const text = await readFile(join(file.parentPath, file.name), "utf8");
    assertPublishable(path, path.endsWith(".txt") ? gunzipSync(Buffer.from(text, "base64")).toString() : text);
  }
});

test("既存ページと全 Markdown に静的配信用の index.html が一つずつある", async () => {
  const files = (await readdir(root, { recursive: true })).map(path => path.replaceAll("\\", "/"));
  const expected = ["/", ...documents.map(doc => doc.to), ...contentPages.map(doc => doc.to)];
  const entries = expected.map(url => posix.join(url.slice(1), "index.html"));
  assert.deepEqual(files.filter(file => /(^|\/)index\.html$/.test(file)).sort(), entries.sort());
  assert.ok(files.some(file => /^_nuxt\/sqlite3\..+\.wasm$/.test(file)));
  assert.equal(files.filter(file => /materialdesignicons-webfont\..+\.woff2$/.test(file)).length, 1);
  assert.deepEqual(files.filter(file => /\.(md|sqlite|db|xlsx|yaml|sql)$/i.test(file)), []);
});

test("配信データの原本は公開一覧と一致し、日本語の記事へリンクできる", async () => {
  const dump = await readFile(new URL("__nuxt_content/docs/sql_dump.txt", root), "utf8");
  const statements = JSON.parse(gunzipSync(Buffer.from(dump, "base64")).toString("utf8"));
  const articles = statements.filter(sql => sql.startsWith("INSERT INTO _content_docs "));
  const quote = value => "'" + value.replaceAll("'", "''") + "'";
  assert.equal(articles.length, contentPages.length);
  for (const page of contentPages) {
    const id = quote("docs/" + page.file);
    const article = articles.find(sql => sql.startsWith("INSERT INTO _content_docs VALUES (" + id + ","));
    assert.ok(article, page.file);
    assert.ok(article.includes(quote(page.to.slice(0, -1))), page.to);
  }
  const requirements = articles.find(sql => sql.includes("docs/01_requirements/README.md"));
  assert.ok(requirements.includes(encodeURI("/docs/design/機能一覧/")));
});

test("静的メニューと配信データの表示対象が一致し、記事内リンクと見出しを解決できる", async () => {
  const nav = JSON.parse(await readFile(new URL("docs-navigation.json", root), "utf8"));
  const menu = menuArticles(articleMenu(nav));
  const dump = await readFile(new URL("__nuxt_content/docs/sql_dump.txt", root), "utf8");
  const db = new DatabaseSync(":memory:");
  try {
    for (const sql of JSON.parse(gunzipSync(Buffer.from(dump, "base64")).toString())) db.exec(sql);
    const index = gunzipSync(await readFile(new URL("docs-search.bin", root))).toString();
    assertPublishable("docs-search.bin", index);
    const sections = JSON.parse(index);
    const searchable = db.prepare("SELECT path FROM _content_docs WHERE search = 1").all();
    assert.deepEqual(new Set(sections.map(section => section.id.split("#")[0])),
      new Set(searchable.map(row => row.path)));
    const rows = db.prepare("SELECT path, title, navigation, meta, body FROM _content_docs").all();
    const visible = rows.filter(row => row.navigation !== "false").map(row => row.path + "/");
    assert.deepEqual(menu.map(item => item.to).sort(), visible.sort());
    const ids = new Map();
    const links = [];
    for (const row of rows) {
      const path = row.path + "/";
      const anchors = new Set([JSON.parse(row.meta).headingId]);
      ids.set(path, anchors);
      function visit(node) {
        if (typeof node === "string") return;
        const [tag, attrs, ...children] = node;
        if (/^h[1-6]$/.test(tag)) anchors.add(attrs.id);
        if (tag === "a" && /^(?:#|\/docs\/)/.test(attrs.href)) links.push([path, decodeURI(attrs.href)]);
        children.forEach(visit);
      }
      JSON.parse(row.body).value.forEach(visit);
    }
    assert.ok(links.length > 0);
    for (const [from, href] of links) {
      const [target, hash] = href.split("#");
      const anchors = ids.get(target || from);
      assert.ok(anchors && (!hash || anchors.has(hash)), from + " → " + href);
    }
  } finally {
    db.close();
  }
});
