import { createRequire } from "node:module";
import { loadNuxtConfig } from "nuxt/kit";
import { afterEach, expect, test, vi } from "vitest";

const require = createRequire(import.meta.url);

afterEach(() => vi.unstubAllEnvs());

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
