// Both CodeBuild projects use the same checks. Only the deploy project writes to AWS.
import { execFileSync } from "node:child_process";
import { lstatSync, readdirSync, readFileSync } from "node:fs";
import { extname, join, sep } from "node:path";

const pages = ["account", "apidata", "healthinfo", "inquiry", "job", "login", "news", "note", "user/entry"];
const html = [...pages.map((page) => page + "/index.html"), "index.html"];
const types = {
  ".html": "text/html; charset=utf-8",
  ".ico": "image/x-icon",
  ".json": "application/json",
  ".js": "text/javascript",
  ".css": "text/css",
  ".ttf": "font/ttf",
  ".eot": "application/vnd.ms-fontobject",
  ".woff": "font/woff",
  ".woff2": "font/woff2",
};

function required(env, key, pattern) {
  const value = env[key];
  if (!value || !pattern.test(value)) throw new Error("Missing or invalid " + key);
  return value;
}

function checkOrigin(api, front) {
  const url = new URL(api);
  if (
    url.protocol !== "https:" || url.port || !url.hostname.startsWith("root-api.") ||
    api !== url.origin + "/api/root/" || front !== url.origin.replace("root-api.", "root.")
  ) {
    throw new Error("API_BASE_URL and ROOT_FRONT_URL must match the dev HTTPS endpoints");
  }
}

function siteFiles(dir, api) {
  if (!dir || !lstatSync(dir).isDirectory()) throw new Error("Missing public directory");
  const files = new Set();
  for (const name of readdirSync(dir, { recursive: true })) {
    const stat = lstatSync(join(dir, name));
    if (stat.isDirectory()) continue;
    if (!stat.isFile() || !stat.size) throw new Error("Invalid public file");
    files.add(name.split(sep).join("/"));
  }

  const latest = "_nuxt/builds/latest.json";
  const read = (key) => readFileSync(join(dir, key), "utf8");
  const { id } = JSON.parse(read(latest));
  if (typeof id !== "string" || !/^[\w-]+$/.test(id)) throw new Error("Invalid Nuxt build ID");
  const mutable = ["_nuxt/builds/meta/" + id + ".json", latest, "favicon.ico", ...html];
  for (const key of mutable) {
    if (!files.has(key)) throw new Error("Missing " + key);
  }
  for (const key of html) {
    const page = read(key);
    if (
      !page.includes('apiBaseURL:"' + api + '"') ||
      !page.includes('api_base_url:"' + api + '"') ||
      !page.includes('buildId:"' + id + '"') ||
      !/<script[^>]+src="\/_nuxt\//.test(page)
    ) {
      throw new Error("Wrong API, build ID or entry point in " + key);
    }
    for (const [, asset] of page.matchAll(/(?:src|href)="\/(_nuxt\/[^"]+)"/g)) {
      if (!files.has(asset)) throw new Error("Missing referenced asset in " + key);
    }
  }

  const assets = [];
  for (const key of files) {
    // Nuxt's fallback pages are not routes or OAC-readable objects.
    if (mutable.includes(key) || key === "200.html" || key === "404.html") continue;
    if (!/^_nuxt\/(?:[\w.-]+\.)?[\w-]{8,}\.(js|css|ttf|eot|woff2?)$/.test(key)) {
      throw new Error("Unexpected public file or unversioned asset");
    }
    assets.push(key);
  }
  if (!assets.some((key) => key.endsWith(".js")) || !assets.some((key) => key.endsWith(".css"))) {
    throw new Error("Missing Nuxt assets");
  }
  return { assets, mutable };
}

function aws(...args) {
  const output = execFileSync("aws", [...args, "--output", "json", "--no-cli-pager"], { encoding: "utf8" });
  return output ? JSON.parse(output) : {};
}

export function deploy(env, run = aws) {
  checkOrigin(env.API_BASE_URL, env.ROOT_FRONT_URL);
  const bucket = required(env, "ROOT_FRONT_BUCKET_NAME", /^[a-z0-9][a-z0-9-]*-root-front-[a-z0-9-]+$/);
  const kms = required(env, "ROOT_FRONT_KMS_KEY_ARN", /^arn:aws:kms:ap-northeast-1:\d{12}:key\/[a-f0-9]{8}(?:-[a-f0-9]{4}){3}-[a-f0-9]{12}$/);
  const distribution = required(env, "ROOT_FRONT_DISTRIBUTION_ID", /^E[A-Z0-9]+$/);
  const release = required(env, "FRONT_RELEASE_ID", /^[\w-]{1,100}$/);
  const dir = env.CODEBUILD_SRC_DIR_FrontSite;
  const { assets, mutable } = siteFiles(dir, env.API_BASE_URL);

  function upload(key, cache) {
    run("s3api", "put-object", "--bucket", bucket, "--key", key, "--body", join(dir, key),
      "--content-type", types[extname(key)], "--cache-control", cache,
      "--server-side-encryption", "aws:kms", "--ssekms-key-id", kms, "--expected-bucket-owner", kms.split(":")[4]);
  }
  for (const key of assets) upload(key, "public, max-age=31536000, immutable");
  for (const key of mutable) upload(key, "no-store");

  const batch = { Paths: { Quantity: 1, Items: ["/*"] }, CallerReference: "root-front-" + release };
  const result = run("cloudfront", "create-invalidation", "--distribution-id", distribution,
    "--invalidation-batch", JSON.stringify(batch));
  const id = result.Invalidation?.Id;
  if (!id) throw new Error("Missing CloudFront invalidation ID");
  console.log("Waiting for CloudFront invalidation", id);
  run("cloudfront", "wait", "invalidation-completed", "--distribution-id", distribution, "--id", id);
}

if (import.meta.main === undefined) throw new Error("Node.js 24.2 or later required");
if (import.meta.main) {
  const { api_base_url: api } = (await import("../../ha-root-front/env.dev.js")).default;
  switch (process.argv[2]) {
    case "check-env":
      checkOrigin(api, process.env.ROOT_FRONT_URL);
      break;
    case "check":
      checkOrigin(api, process.env.ROOT_FRONT_URL);
      siteFiles("ha-root-front/.output/public", api);
      break;
    case "deploy":
      deploy(process.env);
      console.log("S3 upload and CloudFront invalidation completed");
      break;
    default:
      throw new Error("Specify check-env, check or deploy");
  }
}
