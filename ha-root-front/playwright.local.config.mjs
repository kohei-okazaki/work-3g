import { defineConfig } from "@playwright/test";
import config from "./playwright.config.mjs";

// RootSessionPlaywrightIT 専用。起動済みの開発サーバーには接続しない。
const baseURL = "http://localhost:8083";

export default defineConfig({
  ...config,
  testDir: "./tests/local",
  testMatch: "session.e2e.mjs",
  use: { ...config.use, baseURL, trace: "off" },
  webServer: {
    ...config.webServer,
    command: "npm run dev -- --host localhost --port 8083",
    url: baseURL,
  },
});
