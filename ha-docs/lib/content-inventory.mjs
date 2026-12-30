import { lstatSync, readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { marked } from "marked";
import { articleUrl, contentEntries, contentSections } from "./navigation.mjs";
import { assertPublishable } from "./publication.mjs";

export const docsRoot = fileURLToPath(new URL("../", import.meta.url));

// Wiki に渡すのは技術スタック表の名称と採用版だけ。設計本文や管理元のリンクは含めない。
export function technologyVersions() {
  const file = "ARCHITECTURE.md";
  const markdown = readFileSync(join(docsRoot, "..", file), "utf8");
  const table = marked.lexer(markdown).find(token => token.type === "table"
    && token.header[1]?.text === "技術・ライブラリ" && token.header[2]?.text === "採用バージョン");
  if (!table?.rows.length) throw new Error(file + " の技術スタック表がありません");
  const versions = {};
  for (const [, name, version] of table.rows) {
    if (!name.text || !version.text || Object.hasOwn(versions, name.text)) {
      throw new Error(file + " の技術名の重複または空欄を確認してください");
    }
    versions[name.text] = version.text;
  }
  assertPublishable(file, JSON.stringify(versions));
  return versions;
}

const supported = new Set([
  "java", "python", "py", "js", "javascript", "ts", "typescript", "vue", "html", "css", "sql",
  "xml", "json", "yaml", "yml", "bash", "sh", "shell", "powershell", "terraform", "hcl", "markdown", "md", "csv",
]);

export function highlightLanguages(text) {
  const langs = new Set();
  for (const [, name] of text.matchAll(/^[\t >]*(?:`{3,}|~{3,})[ \t]*([\w-]+)/gm)) {
    const lang = name.toLowerCase();
    if (supported.has(lang)) langs.add(lang);
  }
  return [...langs];
}

function* markdownFiles(parent, folder, prefix = "") {
  for (const entry of readdirSync(parent, { withFileTypes: true })) {
    const name = entry.name;
    if (/^[._~]/.test(name) || name.includes(".tmp.")) continue;
    if (entry.isDirectory()) {
      if (folder === "03_design" && name.toLowerCase() === "images") continue;
      yield* markdownFiles(join(parent, name), folder, prefix + name + "/");
    } else if (entry.isFile() && name.endsWith(".md")) {
      yield prefix + name;
    }
  }
}

// ビルド時に列挙し、本文は Content のみが配信する。
export function collectContentPages(root = docsRoot) {
  return collectPublication(root).pages;
}

export function collectPublication(root = docsRoot) {
  const articles = [];
  const languages = new Set();
  const imageSources = new Map();
  function readArticle(file, path) {
    const text = readFileSync(path, "utf8");
    assertPublishable(file, text);
    if (file.startsWith("03_design/") && text.includes("![")) imageSources.set(file, text);
    for (const lang of highlightLanguages(text)) languages.add(lang);
    return text;
  }
  const content = join(root, "content");
  if (!lstatSync(content).isDirectory()) throw new Error("content の配置を確認してください");
  for (const page of contentEntries) {
    let path = page.fromRoot ? root : content;
    const parts = page.file.split("/");
    for (const part of parts.slice(0, -1)) {
      path = join(path, part);
      if (!lstatSync(path).isDirectory()) throw new Error("原本の配置を確認してください: " + page.file);
    }
    path = join(path, parts.at(-1));
    if (!lstatSync(path).isFile()) throw new Error(`原本が通常のファイルではありません: ${page.file}`);
    readArticle(page.file, path);
  }
  for (const { folder, index, base, title, icon } of contentSections) {
    const dir = join(root, "content", folder);
    const entry = contentEntries.find(page => page.file === folder + "/" + index);
    for (const path of markdownFiles(dir, folder)) {
      if (path === index) continue;
      const file = folder + "/" + path;
      // include は glob なので、パターンとして解釈される名前は許可しない。
      if (/[?*{}[\]#!%\\]/.test(path)) {
        throw new Error(`公開パスに使用できないファイル名です: ${file}`);
      }
      const text = readArticle(file, join(dir, path));
      const heading = text.match(/^# +(.+)$/m)?.[1].trim();
      articles.push({
        file, to: articleUrl(base, path), parent: entry.to, section: title, icon,
        title: heading || path.split("/").at(-1).slice(0, -3),
      });
    }
  }
  const pages = [...contentEntries, ...articles];
  validateContentUrls(pages);
  pages.sort((a, b) => a.file.localeCompare(b.file, "ja"));
  return { pages, languages: [...languages].sort(), imageSources };
}

export function validateContentUrls(pages) {
  const urls = new Map();
  for (const page of pages) {
    const key = page.to.toLowerCase().normalize("NFC");
    if (urls.has(key)) {
      throw new Error(`公開 URL が重複しています: ${urls.get(key)} / ${page.file}`);
    }
    urls.set(key, page.file);
  }
}
