import { readFileSync } from "node:fs";
import { devices } from "./config.mjs";
import { digest, docs, job, localFile, save, targets } from "./targets.mjs";

export function matchesPage(row, baseURL, url, authenticated) {
  const actual = new URL(url);
  const path = row.path.split("?")[0].replace(/\{\w+\}/g, "\\d+");
  const expected = new URL(row.path, baseURL);
  return actual.origin === baseURL && new RegExp("^" + path + "$").test(actual.pathname) &&
    (actual.pathname !== "/login" || actual.search === expected.search) &&
    row.authentication === authenticated &&
    [...expected.searchParams].every(([name, value]) => value === "{id}"
      ? /^\d+$/.test(actual.searchParams.get(name)) : actual.searchParams.get(name) === value);
}

export function localOrigins(module, baseURL, env) {
  if (module === "dashboard" && /^\d+$/.test(env.DASHBOARD_PORT) && env.DASHBOARD_MAILBOX &&
      baseURL === "http://127.0.0.1:" + env.DASHBOARD_PORT) return [baseURL];
  if (module === "rootfront" && baseURL === "http://localhost:8083" && env.ROOT_E2E_PASSWORD &&
      /^http:\/\/localhost:\d+\/api\/root\/$/.test(env.NUXT_PUBLIC_API_BASE_URL)) {
    return [baseURL, new URL(env.NUXT_PUBLIC_API_BASE_URL).origin];
  }
  throw new Error("結合試験のローカル接続先を確認してください。");
}

async function ready(page, row) {
  await page.locator(row.readySelector).first().waitFor({ state: "visible", timeout: 10_000 });
  if (!row.overlay) {
    for (const canvas of await page.locator("canvas[data-chart]:visible").all()) {
      await canvas.scrollIntoViewIfNeeded();
      await page.waitForFunction(element => {
        const status = document.getElementById(element.id + "-loading");
        return (!status || status.hidden) && element.width && element.height &&
          element.getContext("2d").getImageData(0, 0, element.width, element.height).data.some(value => value);
      }, await canvas.elementHandle(), { timeout: 10_000 });
    }
    await page.evaluate(() => window.scrollTo({ top: 0, behavior: "instant" }));
  }
  await page.mouse.move(1, 1);
  await page.evaluate(async () => {
    if (document.activeElement instanceof HTMLElement) document.activeElement.blur();
    await document.fonts.ready;
    await Promise.all([...document.images].filter(i => i.getClientRects().length).map(i => i.decode()));
    const finite = document.getAnimations().filter(a => a.effect?.getComputedTiming().endTime < Infinity);
    for (const animation of await Promise.allSettled(finite.map(a => a.finished))) {
      // 別のトランジションに置き換わったときだけキャンセルを許容する。
      if (animation.status === "rejected" && animation.reason?.name !== "AbortError") throw animation.reason;
    }
  });
  // Vuetify の波紋は CSS の終了後もタイマーで切り替わるため、要素が消えるまで待つ。
  await page.waitForFunction(() => !document.querySelector(
    ".v-ripple__container, .v-progress-circular--indeterminate, .v-skeleton-loader__bone, [aria-busy=true], .v-progress-linear--active"
  ) && !document.getAnimations().some(a => a.playState === "running" && a.effect?.getComputedTiming().endTime < Infinity),
  null, { timeout: 10_000 });
}

// 機密値のチェックは撮影直前に行う。管理者登録の確認時だけ入力欄を含まないカードを取得する。
export async function image(page, row, baseURL) {
  const dialog = row.screenId === "7.2/entry-confirm";
  const target = dialog ? page.locator(row.readySelector).first() : page.locator("body");
  const authenticated = await page.locator(row.module === "dashboard"
    ? 'nav[aria-label="メイン"]' : '[aria-label="管理者メニュー"]').count() > 0;
  if (!matchesPage(row, baseURL, page.url(), authenticated)) throw new Error("route");
  const safe = await target.evaluate(root => {
    const inputs = [...root.querySelectorAll("input:not([type=hidden])")].filter(e => e.getClientRects().length);
    const text = [root.innerText, ...inputs.map(e => e.value)].join("\n");
    return !inputs.some(e => e.value && (e.type === "password" || e.autocomplete === "one-time-code")) &&
      !root.querySelector("main code") &&
      !/Bearer\s+\S+|ROOTSESSION=|JSESSIONID=|AKIA[A-Z0-9]{16}/i.test(text) &&
      [...text.matchAll(/[\w.+-]+@([\w.-]+\.[a-z]+)/gi)].every(m => /^example\.(test|com|invalid)$/.test(m[1]));
  });
  if (!safe) throw new Error("safety");
  const options = { animations: "disabled", caret: "hide", scale: "css", timeout: 15_000 };
  const png = dialog ? await target.screenshot(options) : await page.screenshot({ ...options, fullPage: !row.overlay });
  const { width, height } = devices[row.device].viewport;
  if (!dialog && (png.readUInt32BE(16) !== width || png.readUInt32BE(20) < height)) throw new Error("size");
  return png;
}

export function register(test, module, scenarios) {
  if (process.env.HA_DOCS_CAPTURE !== module) throw new Error("HA Docs の capture から起動してください。");
  const run = job(docs, process.env.HA_DOCS_RUN);
  const requested = JSON.parse(readFileSync(localFile(run, "targets.json"), "utf8"));
  const selected = targets().filter(row => row.module === module && row.enabled && requested.includes(row.id));
  test.use({
    locale: "ja-JP", timezoneId: "Asia/Tokyo", deviceScaleFactor: 1,
    colorScheme: "light", reducedMotion: "reduce", serviceWorkers: "block",
    trace: "off", video: "off", screenshot: "off", actionTimeout: 10_000,
  });
  for (const [device, settings] of Object.entries(devices)) {
    const rows = selected.filter(row => row.device === device);
    if (!rows.length) continue;
    test.describe(device, () => {
      test.use(settings);
      for (const name of new Set(rows.map(row => row.scenario))) {
        test(device + " " + name, async ({ page, baseURL }) => {
          const pending = new Map(rows.filter(row => row.scenario === name).map(row => [row.screenId, row]));
          let phase = "setup";
          try {
            const allowed = localOrigins(module, baseURL, process.env);
            await page.context().route("**/*", route => allowed.includes(new URL(route.request().url()).origin)
              ? route.continue() : route.abort());
            const day = new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Tokyo" });
            await page.clock.setFixedTime(new Date(day + "T12:00:00+09:00"));
            phase = "operation";
            await scenarios[name]({
              page, baseURL, device, name, wants: key => pending.has(key), done: () => !pending.size,
              async shot(key) {
                const row = pending.get(key);
                if (!row) return;
                phase = "ready";
                await ready(page, row);
                phase = "capture";
                const bytes = await image(page, row, baseURL);
                save(localFile(run, "actual/" + row.file), bytes);
                save(localFile(run, "success/" + row.id), digest(bytes));
                pending.delete(key);
                phase = "operation";
              },
            });
            if (pending.size) throw new Error("missing");
          } catch (error) {
            // Playwright のエラー本文、URLや DOM は保存しない。
            const reason = ["route", "safety", "size", "missing", "login"].includes(error.message) ? error.message : phase;
            const source = error.stack?.match(/(?:dashboard|rootfront|capture)\.mjs:\d+/)?.[0] ?? "";
            for (const row of pending.values()) save(localFile(run, "failure/" + row.id), reason + " " + source);
            throw new Error("撮影失敗 " + reason + " " + source);
          }
        });
      }
    });
  }
}
