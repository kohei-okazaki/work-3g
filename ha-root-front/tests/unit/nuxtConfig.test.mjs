import { createRequire } from "node:module";
import { loadNuxtConfig } from "nuxt/kit";
import { afterEach, expect, test, vi } from "vitest";
import { resolveApiBaseURL } from "../../utils/apiBaseURL.js";

const require = createRequire(import.meta.url);

afterEach(() => {
  delete require.cache[require.resolve("../../nuxt.config.js")];
  delete require.cache[require.resolve("../../env.dev.js")];
  vi.unstubAllEnvs();
});

test("開発サーバーは既定でループバックに限定し、起動スクリプトでホストを上書きしない", async () => {
  vi.stubEnv("HOST", undefined);
  const { devServer } = await loadNuxtConfig({ dotenv: false, globalRc: false });

  expect(devServer.host).toBe("127.0.0.1");
  expect(require("../../package.json").scripts.dev).not.toMatch(/\s--host\b/);
});

test("Vite の事前バンドル対象をすべて解決できる", async () => {
  const { vite } = await loadNuxtConfig({ dotenv: false, globalRc: false });

  for (const name of vite.optimizeDeps.include) {
    expect(() => require.resolve(name), name).not.toThrow();
  }
});

test("設計書の撮影時は開発ツールを非表示にし、公開設定と接続先を維持する", async () => {
  vi.stubEnv("APP_ENV", "local");
  vi.stubEnv("HA_DOCS_CAPTURE", undefined);
  const normal = await loadNuxtConfig({ dotenv: false, globalRc: false });
  delete require.cache[require.resolve("../../nuxt.config.js")];
  vi.stubEnv("HA_DOCS_CAPTURE", "rootfront");
  const capture = await loadNuxtConfig({ dotenv: false, globalRc: false });

  expect(normal.devtools.enabled).toBeUndefined();
  expect(capture.devtools.enabled).toBe(false);
  expect(capture.runtimeConfig.public).toEqual(normal.runtimeConfig.public);
  expect(capture.devServer.host).toBe(normal.devServer.host);
});

test.each([
  undefined,
  "",
  "https://localhost:8082/api/root/",
  "https://127.0.0.1/api/root/",
  "https://[::1]/api/root/",
  "https://api.example.invalid/api/root",
  "https://api.example.invalid/api/root/#",
  "https://api.example.invalid/api/root/?",
  "https://api.example.invalid/other/../api/root/",
  "http://api.example.invalid/api/root/",
  "https://api.example.invalid/",
  "https://api.example.invalid/api/root/?query",
  "https://username@api.example.invalid/api/root/",
])("dev 用の配布先に不正な管理 API 設定を使わない（%s）", (url) => {
  vi.stubEnv("API_BASE_URL", url);
  expect(() => require("../../env.dev.js")).toThrow("API_BASE_URL");
});

test("dev 用の管理 API は HTTPS と Cookie のパスに合わせる", () => {
  const url = "https://root-api.dev.example.com/api/root/";
  vi.stubEnv("API_BASE_URL", url);
  const env = require("../../env.dev.js");
  expect(env.api_base_url).toBe(url);
  const config = { apiBaseURL: url, env };
  const front = new URL("https://root.dev.example.com");
  expect(resolveApiBaseURL(config, front).href).toBe(url);
  for (const origin of ["http://root.dev.example.com", "https://otherdev.example.com", url]) {
    expect(() => resolveApiBaseURL(config, new URL(origin))).toThrow("HTTPS");
  }
  for (const apiBaseURL of ["/api/root/", "https://other.dev.example.com/api/root/"]) {
    expect(() => resolveApiBaseURL({ apiBaseURL, env }, front)).toThrow();
  }
});

test("local 用の API は開発用 HTTP のまま使う", () => {
  expect(require("../../env.local.js").api_base_url).toBe("http://localhost:8082/api/root/");
});

test.each(["local", "dev"])("静的生成モードでも APP_ENV=%s の環境名を公開する", async (env) => {
  vi.stubEnv("NODE_ENV", "production");
  vi.stubEnv("APP_ENV", env);
  vi.stubEnv("API_BASE_URL", "https://root-api.dev.example.com/api/root/");
  const { runtimeConfig } = await loadNuxtConfig({ dotenv: false, globalRc: false });
  expect(runtimeConfig.public.env.name).toBe(env);
  expect(runtimeConfig.public.apiBaseURL).toBe(require(`../../env.${env}.js`).api_base_url);
});

test("APP_ENV 未指定の本番ビルドモードでは環境を推定しない", async () => {
  vi.stubEnv("NODE_ENV", "production");
  vi.stubEnv("APP_ENV", undefined);
  const { runtimeConfig } = await loadNuxtConfig({ dotenv: false, globalRc: false });
  expect(runtimeConfig.public.env.name).toBe("unknown");
  expect(runtimeConfig.public.apiBaseURL).toBe(require("../../env.local.js").api_base_url);
});
