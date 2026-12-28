import { defineConfig } from '@playwright/test'

const port = process.env.DASHBOARD_PORT
const outputDir = process.env.DASHBOARD_OUTPUT
const capture = process.env.HA_DOCS_CAPTURE === 'dashboard'
if (!port || !/^\d+$/.test(port) || !outputDir) {
  throw new Error('専用のテストサーバーを npm run test:e2e から起動してください')
}

const screens = [
  { name: 'desktop', width: 1440, height: 900 },
  { name: 'tablet', width: 820, height: 1180 },
  { name: 'phone', width: 390, height: 844 },
]

export default defineConfig({
  testDir: './e2e',
  ...(capture && { testMatch: 'docs.capture.mjs' }),
  forbidOnly: true,
  workers: capture ? 1 : 2,
  timeout: capture ? 180_000 : 60_000,
  expect: { timeout: 10_000 },
  reporter: [['./e2e/reporter.ts']],
  outputDir,
  preserveOutput: 'never',
  use: {
    baseURL: `http://127.0.0.1:${port}`,
    actionTimeout: 10_000,
    locale: 'ja-JP',
    serviceWorkers: 'block',
    screenshot: 'off',
    video: 'off',
    trace: 'off',
  },
  projects: capture ? [{ name: 'docs', use: { browserName: 'chromium' } }] : (['chromium', 'firefox', 'webkit'] as const).flatMap(browserName =>
    screens.map(({ name, width, height }) => ({
      name: `${browserName}-${name}`,
      use: { browserName, viewport: { width, height }, hasTouch: name !== 'desktop' },
    })),
  ),
})
