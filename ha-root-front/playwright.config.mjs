import { defineConfig } from "@playwright/test";

const baseURL = "http://localhost:4183";

export default defineConfig({
  testDir: "./tests/e2e",
  testMatch: "*.e2e.mjs",
  use: {
    baseURL,
    browserName: "chromium",
    trace: "retain-on-failure",
  },
  webServer: {
    command: "nuxt dev --host localhost --port 4183",
    url: baseURL,
    timeout: 120_000,
    reuseExistingServer: false,
    env: { APP_ENV: "local", NODE_ENV: "development", NUXT_TELEMETRY_DISABLED: "1" },
  },
});
