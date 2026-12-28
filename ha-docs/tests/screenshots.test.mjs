import assert from "node:assert/strict";
import { existsSync, mkdtempSync, readFileSync, rmSync, statSync } from "node:fs";
import { join } from "node:path";
import { tmpdir } from "node:os";
import test from "node:test";
import { collectPublication } from "../lib/content-inventory.mjs";
import { collectDesignImages } from "../lib/design-images.mjs";
import { dashboard } from "../screenshots/dashboard.mjs";
import { rootfront } from "../screenshots/rootfront.mjs";
import { channelTolerance, devices, screens, threshold } from "../screenshots/config.mjs";
import { image, localOrigins, matchesPage } from "../screenshots/capture.mjs";
import { compare, diffPixels } from "../screenshots/compare.mjs";
import { capture, inspect, loadCapture, report } from "../screenshots/run.mjs";
import { baseline, digest, job, localFile, options, save, select, targets } from "../screenshots/targets.mjs";

const rows = targets();

test("両モジュールの掲載画像とキャプチャ設定・シナリオが一致する", async () => {
  const images = await collectDesignImages(collectPublication().imageSources);
  const paths = [...images.values()].map(image => image.path)
    .filter(path => /^03_design\/(01_dashboard|07_rootfront)\/images\//.test(path));
  assert.deepEqual(rows.map(row => "03_design/" + row.file).sort(), paths.sort());
  assert.ok(threshold >= 0 && threshold <= 1);
  assert.ok(Number.isInteger(channelTolerance) && channelTolerance >= 0 && channelTolerance <= 255);
  assert.deepEqual(devices, {
    pc: { viewport: { width: 1440, height: 900 }, hasTouch: false },
    sp: { viewport: { width: 390, height: 844 }, hasTouch: true },
  });
  for (const row of screens) {
    assert.equal(typeof { dashboard, rootfront }[row.module][row.scenario], "function", row.screenId);
    assert.deepEqual(row.devices, ["pc", "sp"]);
  }
});

test("対象の組合せ、未知の条件、重複・配置違反、閾値の境界を検査する", () => {
  const filter = options(["--module=dashboard", "--device=sp", "--feature=1.1", "--screen=confirm"]);
  assert.deepEqual(select(rows, filter).map(row => row.id), ["1.1/confirm-sp"]);
  assert.deepEqual(select(rows, { screen: "7.1/navigation" }).map(row => row.overlay), [false, true]);
  assert.equal(options(["--threshold=0.01"]).threshold, 0.01);
  assert.equal(options(["--threshold=0"]).threshold, 0);
  assert.equal(options(["--threshold=1"]).threshold, 1);
  for (const flag of ["--threshold=-1", "--threshold=2", "--threshold=", "--device", "--unknown=0"]) {
    assert.throws(() => options([flag]));
  }
  assert.throws(() => options(["--device=pc", "--device=sp"]));
  assert.throws(() => select(rows, { module: "rootfront", feature: "1.1" }));
  assert.throws(() => select(rows, { device: "tablet" }));
  assert.throws(() => targets([screens[0], screens[0]]));
  for (const bad of [{ outputName: "../evil" }, { devices: ["phone"] }, { path: "//remote" },
    { enabled: null }, { readySelector: "" }, { module: "other" }, { featureId: "7.4" }, { overlay: "mobile" }]) {
    assert.throws(() => targets([{ ...screens[0], ...bad }]));
  }
  assert.throws(() => localFile(".", "../folder"));
  assert.throws(() => job(".", "../other"));
});

test("ローカル専用サーバー、ログイン失敗、認証切れ、別画面、対象IDの欠落を区別する", () => {
  const base = "http://127.0.0.1:5000";
  const env = { DASHBOARD_PORT: "5000", DASHBOARD_MAILBOX: "test" };
  assert.deepEqual(localOrigins("dashboard", base, env), [base]);
  assert.throws(() => localOrigins("dashboard", "https://example.com", env));
  assert.throws(() => localOrigins("rootfront", "http://localhost:8083", {
    ROOT_E2E_PASSWORD: "dummy", NUXT_PUBLIC_API_BASE_URL: "https://example.com/api/root/",
  }));
  const health = rows.find(row => row.screenId === "1.1/input");
  const detail = rows.find(row => row.screenId === "1.2/detail");
  assert.ok(matchesPage(health, base, base + health.path, true));
  assert.ok(!matchesPage(health, base, base + "/login?error=true", false));
  assert.ok(!matchesPage(rows.find(row => row.screenId === "1.0/login"), base, base + "/login?error=true", false));
  assert.ok(!matchesPage(health, base, base + health.path, false));
  assert.ok(!matchesPage(health, base, "https://example.com" + health.path, true));
  assert.ok(!matchesPage(detail, base, base + "/healthinforeference/detail", true));
  assert.ok(matchesPage(detail, base, base + "/healthinforeference/detail?seqHealthInfoId=3", true));
});

test("認証切れ、ログインへの転送、機密情報を検出した場合は撮影処理を呼ばない", async () => {
  const base = "http://localhost:8083";
  for (const id of ["1.1/input", "7.3/top"]) {
    const row = rows.find(r => r.screenId === id);
    const page = {
      url: () => base + row.path,
      locator: () => ({ count: () => 0 }),
      screenshot: () => assert.fail("撮影処理に到達しました"),
    };
    await assert.rejects(image(page, row, base), /^Error: route$/);
    page.url = () => base + "/login";
    await assert.rejects(image(page, row, base), /^Error: route$/);
    page.url = () => base + row.path;
    for (const field of [
      { type: "password", value: "dummy" },
      { autocomplete: "one-time-code", value: "dummy" },
      { value: "example@example.org" },
      { innerText: "Bearer dummy" },
      { innerText: "ROOTSESSION=dummy" },
      { code: true },
    ]) {
      page.locator = () => ({
        count: () => 1,
        evaluate: check => check({
          innerText: field.innerText ?? "",
          querySelector: selector => selector === "main code" && field.code,
          querySelectorAll: () => [{ ...field, getClientRects: () => [{}] }],
        }),
      });
      await assert.rejects(image(page, row, base), /^Error: safety$/);
    }
  }
});

test("異なる縦横の画像は増減部分も数え、どちらにも属さない領域を除外する", () => {
  const raster = {
    width: 2, height: 2, output: new Uint32Array(4),
    left: { width: 2, height: 1, pixels: [1, 2, 0, 0] },
    right: { width: 1, height: 2, pixels: [1, 0, 0, 0] },
  };
  assert.deepEqual(diffPixels(raster), { total: 3, changed: 2, ratio: 2 / 3 });
  assert.equal(raster.output[1], raster.output[2]);
  assert.notEqual(raster.output[0], raster.output[1]);
  raster.right.pixels[0] = 2;
  assert.equal(diffPixels(raster).ratio, 1);
});

test("色の丸め誤差だけを許容し、いずれかの成分が許容値を超えたときは検出する", () => {
  const raster = {
    width: 4, height: 1, output: new Uint32Array(4),
    left: { width: 4, height: 1, pixels: [0x12121212, 0x12121212, 0x12121212, 0x12121212] },
    right: { width: 4, height: 1, pixels: [0x13111311, 0x10121212, 0x12141212, 0x12121214] },
  };
  assert.equal(diffPixels({ ...raster, tolerance: 1 }).changed, 3);
  assert.equal(diffPixels({ ...raster, tolerance: 0 }).changed, 4);
});

function fixture(t) {
  const root = mkdtempSync(join(tmpdir(), "docs-capture-"));
  t.after(() => rmSync(root, { recursive: true, force: true }));
  const [pc, sp, other] = rows;
  const selected = [pc, sp, { ...other, enabled: false }];
  save(baseline(root, pc).path, "before");
  const run = capture(root, selected, (module, id) => {
    for (const row of [pc, sp]) {
      save(localFile(job(root, id), "actual/" + row.file), "after");
      save(localFile(job(root, id), "success/" + row.id), digest("after"));
    }
    return 0;
  });
  const open = async () => ({
    diff: () => ({ changed: 1, total: 4, ratio: 0.25, png: Buffer.from("delta") }),
    close() {},
  });
  return { root, run, selected, open, pc, sp };
}

test("比較は原本を変更せず、明示した更新だけを反映する。同一・許容内は書き換えない", async t => {
  const { root, run, selected, open, pc, sp } = fixture(t);
  const original = () => baseline(root, pc).bytes.toString();
  const result = await compare(root, run, selected, 0, false, open);
  assert.deepEqual(result.map(row => row.status), ["CHANGED", "NEW", "SKIPPED"]);
  assert.equal(original(), "before");
  assert.equal(readFileSync(join(run, result[0].diff), "utf8"), "delta");
  assert.equal(readFileSync(join(run, result[0].before), "utf8"), "before");
  const [tolerated] = await compare(root, run, [pc], 0.25, true, open);
  assert.equal(tolerated.status, "PASS");
  assert.equal(tolerated.changed, 1);
  assert.ok(existsSync(join(run, tolerated.diff)));
  assert.equal(original(), "before");
  await compare(root, run, [pc], 0, true, open);
  assert.equal(original(), "after");
  assert.equal(baseline(root, sp).bytes, null);
  const prior = statSync(baseline(root, pc).path).ino;
  await compare(root, run, selected, 0, true, open);
  assert.equal(statSync(baseline(root, pc).path).ino, prior);
  assert.equal(baseline(root, sp).bytes.toString(), "after");
});

test("改変・起動失敗・前回結果の混入を検出し、更新前の原本を保つ", async t => {
  const { root, run, selected, open, pc, sp } = fixture(t);
  save(localFile(run, "actual/" + sp.file), "truncated");
  const result = await compare(root, run, selected, 0, true, open);
  assert.equal(result[1].status, "FAILED");
  assert.equal(baseline(root, pc).bytes.toString(), "before");
  assert.ok(!existsSync(baseline(root, sp).path));
  const failed = capture(root, [pc], () => 1);
  assert.notEqual(failed, run);
  assert.deepEqual(loadCapture(root, rows), { run: failed, rows: [pc] });
  assert.equal(inspect(failed, [pc])[0].info.status, "FAILED");
  assert.equal(baseline(root, pc).bytes.toString(), "before");
});

test("差分と失敗は終了コードを分け、確認用の相対リンク以外に入力値を残さない", async t => {
  const { root, run, selected, open, sp } = fixture(t);
  const result = await compare(root, run, selected, 0, false, open);
  assert.equal(report(run, "check", result), 2);
  const summary = JSON.parse(readFileSync(join(run, "check.json"), "utf8")).summary;
  assert.deepEqual(summary, { command: "check", total: 3, PASS: 0, CHANGED: 1, NEW: 1, SKIPPED: 1, FAILED: 0 });
  const review = readFileSync(join(run, "check.md"), "utf8");
  for (const path of [result[0].before, result[0].after, result[0].diff]) assert.ok(review.includes("(" + path + ")"));
  save(localFile(run, "failure/" + sp.id), "unexpected raw input");
  assert.equal(report(run, "check", await compare(root, run, selected, 0, false, open)), 1);
  for (const file of ["check.md", "check.json"]) {
    assert.doesNotMatch(readFileSync(join(run, file), "utf8"), /unexpected raw input/);
  }
});
