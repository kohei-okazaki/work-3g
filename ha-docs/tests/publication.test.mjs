import assert from "node:assert/strict";
import test from "node:test";
import { assertPublishable } from "../lib/publication.mjs";
import { remarkContentLinks } from "../lib/content-links.mjs";
import { source, directory } from "../lib/navigation.mjs";
import { highlightLanguages } from "../lib/content-inventory.mjs";

const id = "docs/01_requirements/例.md";

test("公開資料で使われた対応言語だけを重複なく追加する", () => {
  const text = ["~~~sql", "~~~", "```java [Example.java]", "```", "```SQL", "```", "```mermaid", "```", "```other"];
  assert.deepEqual(highlightLanguages(text.join("\n")), ["sql", "java"]);
});
const transform = remarkContentLinks({ origins: { [id]: "ha-docs/content/01_requirements/例.md" }, paths: {}, source, directory });

test("認証情報らしい値を含む原本は内容をログに出さず配信を止める", () => {
  for (const value of ["AKIA" + "0".repeat(16), "github_pat_" + "x".repeat(48),
    "-----BEGIN " + "PRIVATE KEY-----", "password = " + '"example-for-test-only"']) {
    assert.throws(() => assertPublishable(id, value),
      error => error.message.includes(id) && !error.message.includes(value));
  }
  assert.doesNotThrow(() => assertPublishable(id, "api_key: ${API_KEY}\nパスワードは設定に保存しない。"));
});

test("許可していない付加情報や図の設定を取り込まない", () => {
  for (const data of [{ internal: "メモ" }, { navigation: { title: "別名" } }, { search: "false" }]) {
    assert.throws(() => transform({ children: [] }, { id, data }), /Frontmatter/);
  }
  const diagram = value => transform({ children: [{ type: "code", lang: "mermaid", value }] }, { id, data: {} });
  assert.doesNotThrow(() => diagram("flowchart LR\n  A --> B"));
  for (const prefix of ["---\ntitle: 例\n---", "%%{init: {}}%%"]) {
    assert.throws(() => diagram(prefix + "\nflowchart LR"), /Mermaid/);
  }
});

test("外部参照は認証情報なしの HTTPS に限定し、拒否した URL を表示しない", () => {
  for (const type of ["link", "definition", "image"]) {
    for (const url of ["https://user@example.com/", "https://", "data:,text", "../%00.txt", "../%ZZ"]) {
      assert.throws(() => transform({ children: [{ type, url }] }, { id, data: {} }),
        e => e.message.includes("参照先") && !e.message.includes(url));
    }
  }
});
