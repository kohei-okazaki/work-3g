import { posix } from "node:path";
import { articleTitle } from "./content-metadata.mjs";
import { githubUrl } from "./navigation.mjs";
import { checkFrontmatter } from "./publication.mjs";

// 数字で始まる見出しの ID は MDC が先頭に _ を付ける。
const contentAnchor = suffix => suffix.replace(/^#(?=\d)/, "#_");

// GitHub の開閉記法だけを構造化し、ほかの生 HTML はテキストのまま扱う。
export function foldDetails(nodes) {
  const output = [];
  const stack = [output];
  for (const node of nodes) {
    const html = node.type === "html" ? node.value.trim() : "";
    const start = html.match(/^<details( open)?>\s*(?:<summary>([^<>]*)<\/summary>)?$/i);
    if (start) {
      const children = [];
      const data = { hName: "details", hProperties: { open: !!start[1] } };
      stack.at(-1).push({ type: "blockquote", data, children });
      stack.push(children);
      if (start[2]) children.push(summary(start[2]));
    } else if (/^<\/details>$/i.test(html) && stack.length > 1) {
      stack.pop();
    } else {
      const label = html.match(/^<summary>([^<>]*)<\/summary>$/i);
      stack.at(-1).push(label && stack.length > 1 ? summary(label[1]) : node);
    }
  }
  return output;
}

function summary(value) {
  return { type: "paragraph", data: { hName: "summary" }, children: [{ type: "text", value }] };
}

function resolveLink(file, href, { paths, directory, source }) {
  const invalid = () => new Error("参照先を確認してください: " + file);
  if (/[\u0000-\u001f\\]/.test(href)) throw invalid();
  if (href.startsWith("#")) return contentAnchor(href);
  if (href.startsWith("https://")) {
    const url = URL.parse(href);
    if (!url || url.username || url.password) throw invalid();
    return href;
  }
  const [path, suffix = ""] = href.split(/([?#].*)/);
  let relative;
  try {
    relative = decodeURIComponent(path);
  } catch {
    throw invalid();
  }
  const target = posix.join(posix.dirname(file), relative);
  if (!relative || relative.startsWith("/") || relative.includes(":") || relative.includes("\\")
      || target === ".." || target.startsWith("../")) {
    throw invalid();
  }
  if (/[\u0000-\u001f]/.test(relative)) throw invalid();
  if (Object.hasOwn(paths, target)) return paths[target] + "/" + contentAnchor(suffix);
  const base = target.endsWith("/") ? directory : source;
  return githubUrl(target, base) + suffix;
}

// Content が相対 .md リンクから日本語のファイル名を取り除く前に解決する。
export function remarkContentLinks(options) {
  return (tree, file) => {
    if (!Object.hasOwn(options.origins, file.id)) return;
    if (file.data) {
      checkFrontmatter(file.id, file.data);
      file.data.title = articleTitle(tree, file.data, file.id);
    }
    tree.children = foldDetails(tree.children);
    function visit(node) {
      if (node.type === "code" && node.lang?.toLowerCase() === "mermaid"
          && (/^\s*---/.test(node.value) || /%%\s*\{/.test(node.value))) {
        throw new Error("Mermaid の設定はサイト側で管理します: " + file.id);
      }
      if (node.type === "link" || node.type === "definition") {
        node.url = resolveLink(options.origins[file.id], node.url, options);
      } else if (node.type === "image") {
        const url = resolveLink(options.origins[file.id], node.url, options);
        node.url = url.replace(options.source, options.source.replace("/blob/", "/raw/"));
      } else if (node.type === "html") {
        // 設計例の <ID> などを要素として解釈せず本文に残す。
        node.type = /^<br\s*\/?>$/i.test(node.value) ? "break" : "text";
      }
      node.children?.forEach(visit);
    }
    visit(tree);
  };
}
