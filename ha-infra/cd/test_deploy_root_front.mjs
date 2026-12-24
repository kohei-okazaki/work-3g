import assert from "node:assert/strict";
import { spawnSync } from "node:child_process";
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { dirname, join } from "node:path";
import { test } from "node:test";
import { deploy } from "./deploy_root_front.mjs";

const api = "https://root-api.dev.example.com/api/root/";
const front = "https://root.dev.example.com";
const pages = [
  "index.html", "account/index.html", "apidata/index.html", "healthinfo/index.html",
  "inquiry/index.html", "job/index.html", "login/index.html", "news/index.html",
  "note/index.html", "user/entry/index.html",
];
const script = "_nuxt/12345678.js";
const style = "_nuxt/entry.abcdefgh.css";
const meta = "_nuxt/builds/meta/test.json";
const latest = "_nuxt/builds/latest.json";

function fixture(t) {
  const dir = mkdtempSync(join(tmpdir(), "root-front-"));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  function write(key, data) {
    const path = join(dir, key);
    mkdirSync(dirname(path), { recursive: true });
    writeFileSync(path, data);
  }
  for (const key of pages) {
    write(key, '<script src="/' + script + '"></script>apiBaseURL:"' + api + '",api_base_url:"' + api + '",buildId:"test"');
  }
  for (const key of ["200.html", "404.html", "favicon.ico", script, style, meta]) write(key, "{}");
  write(latest, '{"id":"test"}');
  const env = {
    API_BASE_URL: api,
    ROOT_FRONT_URL: front,
    CODEBUILD_SRC_DIR_FrontSite: dir,
    ROOT_FRONT_BUCKET_NAME: "ha-dev-root-front-123",
    ROOT_FRONT_KMS_KEY_ARN: "arn:aws:kms:ap-northeast-1:123456789012:key/00000000-0000-0000-0000-000000000001",
    ROOT_FRONT_DISTRIBUTION_ID: "E123456789",
    FRONT_RELEASE_ID: "release-1",
  };
  return { env, write };
}

function option(args, name) {
  assert.ok(args.includes(name), name);
  return args[args.indexOf(name) + 1];
}

test("both projects reject missing, unsafe or unrelated API endpoints", () => {
  for (const url of [api, "", "http://root-api.dev.example.com/api/root/", api + "?x", api.slice(0, -1),
    api.replace("dev.", "other."), api.replace("root-api.", "other."), api.replace(".com", ".com:8443")]) {
    const result = spawnSync(process.execPath, ["deploy_root_front.mjs", "check-env"], {
      cwd: import.meta.dirname,
      env: { ...process.env, API_BASE_URL: url, ROOT_FRONT_URL: front },
    });
    assert.ifError(result.error);
    if (url === api) assert.equal(result.status, 0, result.stderr.toString());
    else assert.equal(result.status, 1);
  }
});

test("only versioned assets are immutable; invalidate once after all public objects", (t) => {
  const { env } = fixture(t);
  const calls = [];
  deploy(env, (...args) => {
    calls.push(args);
    if (args[1] === "create-invalidation") return { Invalidation: { Id: "I123" } };
  });
  const wait = calls.pop();
  const create = calls.pop();
  const keys = calls.map((args) => option(args, "--key"));
  assert.deepEqual(keys.slice(0, 2).sort(), [script, style]);
  assert.deepEqual(keys.slice(2), [meta, latest, "favicon.ico", ...pages.slice(1), "index.html"]);
  for (const args of calls) {
    const key = option(args, "--key");
    assert.deepEqual(args.slice(0, 2), ["s3api", "put-object"]);
    assert.equal(option(args, "--bucket"), env.ROOT_FRONT_BUCKET_NAME);
    assert.equal(option(args, "--body"), join(env.CODEBUILD_SRC_DIR_FrontSite, key));
    assert.equal(option(args, "--ssekms-key-id"), env.ROOT_FRONT_KMS_KEY_ARN);
    assert.equal(option(args, "--server-side-encryption"), "aws:kms");
    assert.equal(option(args, "--expected-bucket-owner"), "123456789012");
    const cache = key === script || key === style ? "public, max-age=31536000, immutable" : "no-store";
    assert.equal(option(args, "--cache-control"), cache);
    if (key === script) assert.equal(option(args, "--content-type"), "text/javascript");
    if (key.endsWith(".html")) assert.match(option(args, "--content-type"), /^text\/html/);
  }
  assert.deepEqual(create.slice(0, 2), ["cloudfront", "create-invalidation"]);
  assert.equal(option(create, "--distribution-id"), env.ROOT_FRONT_DISTRIBUTION_ID);
  assert.deepEqual(JSON.parse(option(create, "--invalidation-batch")), {
    Paths: { Quantity: 1, Items: ["/*"] }, CallerReference: "root-front-release-1",
  });
  assert.deepEqual(wait, ["cloudfront", "wait", "invalidation-completed",
    "--distribution-id", env.ROOT_FRONT_DISTRIBUTION_ID, "--id", "I123"]);
});

test("reject bad configuration, stale or incomplete artifacts before the first write", (t) => {
  const { env, write } = fixture(t);
  const run = t.mock.fn();
  for (const key of Object.keys(env)) assert.throws(() => deploy({ ...env, [key]: "" }, run));
  assert.throws(() => deploy({ ...env, ROOT_FRONT_BUCKET_NAME: "old-website" }, run));
  assert.throws(() => deploy({ ...env, CODEBUILD_SRC_DIR_FrontSite: join(env.CODEBUILD_SRC_DIR_FrontSite, "login") }, run));
  assert.throws(() => deploy({ ...env, API_BASE_URL: api.replace("dev.", "other."), ROOT_FRONT_URL: front.replace("dev.", "other.") }, run), /Wrong API/);
  write("_nuxt/entry.js", "unversioned");
  assert.throws(() => deploy(env, run), /unversioned/);
  write("index.html", "stale");
  assert.throws(() => deploy(env, run), /index.html/);
  assert.equal(run.mock.callCount(), 0);
});

for (const failure of [script, "index.html", "create-invalidation", "wait"]) {
  test("stop immediately on failure of " + failure, (t) => {
    const { env } = fixture(t);
    const calls = [];
    assert.throws(() => deploy(env, (...args) => {
      const action = args[0] === "s3api" ? option(args, "--key") : args[1];
      calls.push(action);
      if (action === failure) throw new Error("simulated failure");
      return { Invalidation: { Id: "I123" } };
    }), /simulated failure/);
    assert.equal(calls.at(-1), failure);
    if (failure === script || failure === "index.html") assert.ok(!calls.includes("create-invalidation"));
    if (failure !== "wait") assert.ok(!calls.includes("wait"));
  });
}
