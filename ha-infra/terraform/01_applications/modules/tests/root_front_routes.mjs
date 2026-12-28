// terraform test -verbose -json のローカルモック出力と Nuxt の dev 生成物を照合する。
import assert from "node:assert/strict";
import { readFileSync, readdirSync, existsSync } from "node:fs";
import { join, sep } from "node:path";
import { createInterface } from "node:readline";
import { runInNewContext } from "node:vm";

const publicDir = process.argv[2] ?? "ha-root-front/.output/public";
let resources;
let status;
for await (const line of createInterface({ input: process.stdin })) {
  const event = JSON.parse(line);
  if (event["@testrun"] === "publish_root_front" && event.test_state) {
    resources = event.test_state.root_module.resources;
  }
  if (event.test_summary) status = event.test_summary.status;
}
assert.equal(status, "pass", "Terraform のモックテストを先に実行してください");
const resource = (type) => resources.find((r) => r.type === type && r.name === "root_front").values;
const handler = runInNewContext(resource("aws_cloudfront_function").code + "\nhandler");
const bucket = resource("aws_s3_bucket").arn;
const grants = JSON.parse(resource("aws_s3_bucket_policy").policy).Statement[0].Resource;
const host = "root.dev.example.com";
function request(uri, hostname = host) {
  return handler({
    request: { uri, headers: { host: { value: hostname } }, querystring: { page: { value: "2" } } },
  });
}

// 生成された各ページの直リンク、末尾スラッシュ、再読込を検証する。
const files = readdirSync(publicDir, { recursive: true }).map((file) => "/" + file.split(sep).join("/"));
const pages = files.filter((path) => path.endsWith("/index.html"));
const routes = new Map(pages.map((path) => [path.slice(0, -"/index.html".length) || "/", path]));
for (const path of ["/", "/login", "/account", "/user/entry"]) assert(routes.has(path), path);
routes.set("/user/edit/42", "/index.html");
for (const [route, file] of routes) {
  const html = readFileSync(join(publicDir, file), "utf8");
  assert.match(html, /<script[^>]+src="\/_nuxt\//, file);
  assert(grants.includes(bucket + file), file);
  for (const uri of route === "/" ? [route] : [route, route + "/"]) {
    assert.equal(request(uri).uri, file, uri);
    assert.equal(request(uri).querystring.page.value, "2");
    assert.equal(request(file).uri, file);
  }
}

const assets = files.filter((file) => file.startsWith("/_nuxt/") && /\.[^/]+$/.test(file));
assert(grants.includes(bucket + "/_nuxt/*"));
assert(grants.includes(bucket + "/favicon.ico"));
assert(assets.includes("/_nuxt/builds/latest.json"));
assert(assets.some((file) => file.endsWith(".js")));
assert(assets.some((file) => file.endsWith(".css")));
for (const uri of assets) {
  assert.equal(request(uri).uri, uri);
  if (!uri.startsWith("/_nuxt/builds/")) {
    assert.match(uri, /[./][\w-]{8,}\.[\w]+$/, "長期キャッシュ対象のファイル名を確認してください " + uri);
  }
}

// 存在しない資材、未知の URL、アクセス拒否されたキーを SPA に置換しない。
for (const uri of ["/_nuxt/missing.js", "/_nuxt/missing.css", "/login/missing.css",
  "/user/edit/42.js", "/user/edit/42/extra", "/user/edit/invalid", "/unknown", "/private/data"]) {
  assert(!existsSync(join(publicDir, uri)));
  assert.equal(request(uri).uri, uri);
}
assert.equal(request("/", "example.cloudfront.net").statusCode, 403);
assert.equal(resource("aws_cloudfront_distribution").custom_error_response.length, 0);
console.log(`PASS ${routes.size} routes, ${assets.length} assets, unknown paths and host restrictions`);
