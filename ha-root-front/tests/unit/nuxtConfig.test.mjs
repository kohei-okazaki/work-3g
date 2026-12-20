import { createRequire } from "node:module";
import { loadNuxtConfig } from "nuxt/kit";
import { afterEach, expect, test, vi } from "vitest";

const require = createRequire(import.meta.url);

afterEach(() => {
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

test.each([
  undefined,
  "http://api.example.invalid/api/root/",
  "https://api.example.invalid/",
  "https://api.example.invalid/api/root/?query",
  "https://username@api.example.invalid/api/root/",
])("dev 用の配布先に不正な管理 API 設定を使わない（%s）", (url) => {
  vi.stubEnv("API_BASE_URL", url);
  expect(() => require("../../env.dev.js")).toThrow("API_BASE_URL");
});

test("dev 用の管理 API は HTTPS と Cookie のパスに合わせる", () => {
  const url = "https://api.example.invalid/api/root/";
  vi.stubEnv("API_BASE_URL", url);
  expect(require("../../env.dev.js").api_base_url).toBe(url);
});
