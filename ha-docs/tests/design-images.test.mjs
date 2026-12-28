import assert from "node:assert/strict";
import { mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, symlinkSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import test from "node:test";
import { createMarkdownParser } from "@nuxtjs/mdc/runtime";
import { remarkContentLinks } from "../lib/content-links.mjs";
import { collectPublication, docsRoot } from "../lib/content-inventory.mjs";
import { collectDesignImages, readDesignImage, stageDesignImages } from "../lib/design-images.mjs";
import { contentEntries, directory, source } from "../lib/navigation.mjs";

const file = "03_design/01_dashboard/設計書_1.0.ログイン機能.md";
const src = "./images/1.0/login-pc.png";
const url = "/images/design/01_dashboard/1.0/login-pc.png";
const id = "docs/" + file;
const options = { origins: { [id]: "ha-docs/content/" + file }, paths: {}, directory, source };

function fixture(t) {
  const root = mkdtempSync(join(tmpdir(), "ha-docs-images-"));
  t.after(() => rmSync(root, { recursive: true, force: true }));
  function write(path, data) {
    const target = join(root, path);
    mkdirSync(dirname(target), { recursive: true });
    writeFileSync(target, data);
  }
  return { root, write };
}

test("標準の画像・参照形式を変換し、リンク内の画像、外部画像とコード例を区別する", async () => {
  const parse = await createMarkdownParser({
    remark: { plugins: { "remark-mdc": false, contentLinks: { instance: remarkContentLinks, options } } },
  });
  const { body } = await parse([
    '![ログイン（PC）](' + src + ' "画面")',
    "[![リンク内][login]](./例.md)",
    "![外部](https://example.org/a.png)",
    "[login]: " + src,
    "~~~md\n![例](./missing.png)\n~~~",
  ].join("\n\n"), { fileOptions: { id } });
  const [image, link, external] = body.children.filter(node => node.tag === "p").map(node => node.children[0]);
  assert.equal(image.tag, "article-image");
  assert.deepEqual(image.props, { src: url, alt: "ログイン（PC）", title: "画面" });
  assert.equal(link.tag, "a");
  assert.ok(link.props.href.startsWith(source));
  assert.equal(link.children[0].tag, "img");
  assert.equal(link.children[0].props.src, url);
  assert.equal(external.tag, "img");
  assert.equal(external.props.src, "https://example.org/a.png");
});

test("機能番号・ファイル名・拡張子・代替テキストを検査し、管理外や迂回パスを拒否する", () => {
  const transform = remarkContentLinks(options);
  function resolve(path, alt = "ログイン") {
    const image = { type: "image", url: path, alt };
    transform({ children: [image] }, { id });
    return image.url;
  }
  for (const ext of ["png", "jpg", "jpeg", "webp"]) {
    const name = "login-error-sp." + ext;
    assert.equal(resolve("images/1.0/" + name), "/images/design/01_dashboard/1.0/" + name);
  }
  for (const path of ["../login-pc.png", "/images/1.0/login-pc.png", "images/1.1/login-pc.png",
    "./images/1.0/../1.0/login-pc.png", "images/1.0/%2e%2e/secret.png", "images\\1.0\\login-pc.png",
    ...["a.png", "a-pc.svg", "a-pc.exe", "A-pc.png", "a--b-sp.jpg", "a-sp.PNG"].map(n => "images/1.0/" + n)]) {
    assert.throws(() => resolve(path), error => error.message.includes(file) && error.message.includes(path));
  }
  assert.throws(() => resolve(src, " "), /代替テキスト/);
});

test("公開一覧の全画像をキャッシュに依存せず検査する", async () => {
  const { imageSources } = collectPublication();
  const images = await collectDesignImages(imageSources);
  for (const image of images.values()) readDesignImage(image);
});

test("機能番号の枝番を保ち、同じファイル名でも設計書のフォルダごとに分ける", async t => {
  const { root, write } = fixture(t);
  const sources = new Map([
    ["03_design/01_dashboard/設計書_1.4.1.設定.md", "![設定](./images/1.4.1/edit-sp.webp)"],
    ["03_design/07_rootfront/設計書_7.2.編集.md", "![編集](./images/7.2/edit-sp.webp)\n\n![編集](./images/7.2/edit-pc.jpeg)"],
  ]);
  const images = await collectDesignImages(sources, root);
  assert.deepEqual([...images.keys()], [
    "/images/design/01_dashboard/1.4.1/edit-sp.webp",
    "/images/design/07_rootfront/7.2/edit-sp.webp",
    "/images/design/07_rootfront/7.2/edit-pc.jpeg",
  ]);
  for (const image of images.values()) {
    const header = image.path.endsWith(".webp") ? Buffer.from("RIFF....WEBP") : Buffer.from("ffd8ff", "hex");
    write("content/" + image.path, header);
    assert.deepEqual(readDesignImage(image, root), header);
  }
});

test("同じ参照をまとめ、他の機能・未使用画像・コード例と非掲載資料を配信しない", async t => {
  const { root, write } = fixture(t);
  for (const entry of contentEntries) write((entry.fromRoot ? "" : "content/") + entry.file, "# 入口");
  const markdown = "![ログイン](" + src + ")\n\n![再掲](" + src + ")\n\n" +
    "~~~md\n![例](./images/1.0/missing-sp.webp)\n~~~";
  write("content/" + file, markdown);
  const folder = "content/03_design/01_dashboard/";
  write(folder + "_draft/設計書_1.0.草稿.md", markdown);
  write(folder + "images/1.0/資料.md", markdown);
  const png = readFileSync(join(docsRoot, "static/wiki/eclipse-config2.png"));
  write(folder + src, png);
  write(folder + "images/1.0/unused-sp.png", png);
  write(folder + "images/1.1/login-pc.png", png);
  const { imageSources } = collectPublication(root);
  assert.deepEqual([...imageSources.keys()], [file]);
  const images = await collectDesignImages(imageSources, root);
  assert.deepEqual([...images.keys()], [url]);
  const assets = stageDesignImages(images, root);
  t.after(assets.dispose);
  const files = readdirSync(assets.dir, { recursive: true, withFileTypes: true }).filter(item => item.isFile());
  assert.equal(files.length, 1);
  assert.deepEqual(readFileSync(join(assets.dir, url)), png);
  write("static" + url, png);
  await assert.rejects(collectDesignImages(imageSources, root),
    error => error.message.includes("重複") && error.message.includes(file) && error.message.includes(url));
});

test("欠落、大小文字違い、画像以外のデータ、リンク経由の参照を原本名と画像パス付きで拒否する", async t => {
  const { root, write } = fixture(t);
  const images = await collectDesignImages(new Map([[file, "![ログイン](" + src + ")"]]), root);
  const image = images.get(url);
  const path = "content/" + image.path;
  const check = reason => assert.throws(() => readDesignImage(image, root),
    error => error.message.includes(reason) && error.message.includes(file) && error.message.includes(image.path));
  check("見つかりません");
  write(path.replace("login", "Login"), "test");
  check("大小文字");
  rmSync(join(root, path.replace("login", "Login")));
  write(path, "test");
  check("形式");
  rmSync(join(root, path));
  symlinkSync(root, join(root, path), "junction");
  check("配置");
});
