import { defineVitestProject } from "@nuxt/test-utils/config";
import { defineConfig } from "vitest/config";

const apiBaseURL = "https://example.invalid/api/root/";

export default defineConfig({
  test: {
    projects: [
      {
        test: {
          name: "unit",
          include: ["tests/unit/**/*.{test,spec}.{js,mjs,ts}"],
          environment: "node",
          // タイムゾーンを切り替えるテストは独立したNodeプロセスで実行する。
          pool: "forks",
        },
      },
      await defineVitestProject({
        // 認証ミドルウェアのクライアント側の分岐をNuxtのDOM環境で実行する。
        define: { "process.client": "true" },
        test: {
          name: "nuxt",
          include: ["tests/nuxt/**/*.{test,spec}.{js,mjs,ts}"],
          environment: "nuxt",
          // 初回はVuetifyも含めてNuxtアプリのモジュールを変換する。
          hookTimeout: 30_000,
          server: { deps: { inline: ["vuetify"] } },
          setupFiles: ["tests/nuxt/setup.mjs"],
          environmentOptions: {
            nuxt: {
              domEnvironment: "happy-dom",
              overrides: {
                debug: false,
                telemetry: false,
                runtimeConfig: { public: { apiBaseURL } },
                vite: {
                  define: { "process.env.api_base_url": JSON.stringify(apiBaseURL) },
                },
              },
            },
          },
        },
      }),
    ],
    coverage: {
      provider: "v8",
      include: [
        "app.vue",
        "{components,composables,layouts,middleware,pages,plugins,store,utils}/**/*.{vue,js,mjs,ts}",
      ],
      reporter: ["text", "html", "cobertura"],
      reportOnFailure: true,
      thresholds: {
        statements: 79,
        branches: 78,
        functions: 80,
        lines: 79,
      },
    },
  },
});
