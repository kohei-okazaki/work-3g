import { defineConfig } from "@playwright/test";
import config from "./playwright.config.mjs";

// RootSessionPlaywrightIT 専用。起動済みの開発サーバーには接続しない。
const baseURL = "http://localhost:8083";
const capture = process.env.HA_DOCS_CAPTURE === "rootfront";

export default defineConfig({
  ...config,
  testDir: "./tests/local",
  testMatch: capture ? ["session.e2e.mjs", "docs.capture.mjs"] : "session.e2e.mjs",
  ...(capture && { workers: 1, timeout: 180_000, reporter: "null", preserveOutput: "never" }),
  use: { ...config.use, baseURL, trace: "off" },
  webServer: {
    ...config.webServer,
    command: "npm run dev -- --host localhost --port 8083",
    url: baseURL,
  },
});
