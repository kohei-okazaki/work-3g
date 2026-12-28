import { existsSync, lstatSync, mkdirSync, mkdtempSync, readdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { createMarkdownParser } from "@nuxtjs/mdc/runtime";
import { docsRoot } from "./content-inventory.mjs";
import { remarkContentLinks } from "./content-links.mjs";
import { directory, originalPath, source } from "./navigation.mjs";

// 解析済みの本文が Content のキャッシュにあっても、参照元と画像は毎回照合する。
export async function collectDesignImages(imageSources, root = docsRoot) {
  const images = new Map();
  if (!imageSources.size) return images;
  const origins = Object.fromEntries([...imageSources.keys()].map(file => ["docs/" + file, originalPath({ file })]));
  function onDesignImage(image) {
    const previous = images.get(image.url);
    if ((previous && previous.path !== image.path) || existsSync(join(root, "static", image.url))) {
      throw new Error("画像の出力先が重複しています: " + image.file + " → " + image.path + " → " + image.url);
    }
    images.set(image.url, image);
  }
  const parse = await createMarkdownParser({
    remark: { plugins: {
      "remark-mdc": false,
      contentLinks: { instance: remarkContentLinks, options: { origins, directory, source, paths: {}, onDesignImage } },
    } },
  });
  for (const [file, text] of imageSources) {
    await parse(text.replaceAll("\r\n", "\n"), { fileOptions: { id: "docs/" + file } });
  }
  return images;
}

export function readDesignImage(image, root = docsRoot) {
  const reference = image.file + " → " + image.path;
  let path = root;
  // Windows でも各階層で実際の名前を照合し、リンクやジャンクションをたどらない。
  const parts = ["content", ...image.path.split("/")];
  for (const [index, part] of parts.entries()) {
    if (!readdirSync(path).includes(part)) throw new Error("画像が見つかりません。大小文字も確認してください: " + reference);
    path = join(path, part);
    const stat = lstatSync(path);
    if (index === parts.length - 1 ? !stat.isFile() : !stat.isDirectory()) {
      throw new Error("画像の配置が不正です: " + reference);
    }
  }
  const bytes = readFileSync(path);
  if (!matchesFormat(path, bytes)) throw new Error("画像形式が拡張子と一致しません: " + reference);
  return bytes;
}

function matchesFormat(path, bytes) {
  if (path.endsWith(".png")) return bytes.subarray(0, 8).toString("hex") === "89504e470d0a1a0a";
  if (path.endsWith(".webp")) return bytes.toString("latin1", 0, 4) === "RIFF" && bytes.toString("latin1", 8, 12) === "WEBP";
  return /\.jpe?g$/.test(path) && bytes.subarray(0, 3).toString("hex") === "ffd8ff";
}

// モジュール設定後に Nuxt CLI が .nuxt を初期化するため、配信元はビルドごとに分離する。
export function stageDesignImages(images, root = docsRoot) {
  const dir = mkdtempSync(join(tmpdir(), "ha-docs-design-"));
  const dispose = () => rmSync(dir, { recursive: true, force: true });
  try {
    for (const image of images.values()) {
      const dest = join(dir, image.url);
      mkdirSync(dirname(dest), { recursive: true });
      writeFileSync(dest, readDesignImage(image, root), { flag: "wx" });
    }
    return { dir, dispose };
  } catch (error) {
    dispose();
    throw error;
  }
}
