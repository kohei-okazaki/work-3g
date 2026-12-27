import assert from "node:assert/strict";
import { existsSync, readdirSync, readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import test from "node:test";
import { marked } from "marked";
import { docsRoot } from "../lib/content-inventory.mjs";

test("計画書を含む Markdown の相対リンク先がリポジトリ内に存在する", () => {
  const root = join(docsRoot, "content");
  const files = readdirSync(root, { recursive: true }).filter(file => file.endsWith(".md"))
    .map(file => join(root, file));
  files.push(join(docsRoot, "verification.md"), join(docsRoot, "food-import.md"));
  const missing = [];
  for (const file of files) {
    const tokens = marked.lexer(readFileSync(file, "utf8"));
    marked.walkTokens(tokens, token => {
      if (token.type !== "link" && token.type !== "image") return;
      const path = token.href.split(/[?#]/)[0];
      if (!path || /^(?:[a-z]+:|\/)/i.test(path)) return;
      if (!existsSync(join(dirname(file), decodeURIComponent(path)))) missing.push([file, path]);
    });
  }
  assert.deepEqual(missing, []);
});
