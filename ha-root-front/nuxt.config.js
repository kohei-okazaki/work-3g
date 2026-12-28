const nodeEnvironment = process.env.NODE_ENV;
// APP_ENV はアプリの環境名です。指定値は local / dev を想定します。
// NODE_ENV=production は Nuxt/Vite のビルドモードであり、アプリの環境名ではありません。
const environment = process.env.APP_ENV ||
  (["local", "dev"].includes(nodeEnvironment) ? nodeEnvironment : undefined);
// 未指定時の API 接続先は従来どおり local とし、環境バッジは UNKNOWN にする。
const envSet = require(`./env.${environment || "local"}.js`);
const apiBaseURL = envSet.api_base_url;

module.exports = defineNuxtConfig({
  ...(process.env.HA_DOCS_CAPTURE === "rootfront" && { devtools: { enabled: false } }),
  compatibilityDate: "2026-04-28",

  ssr: false,

  devServer: {
    host: process.env.HOST || "127.0.0.1",
    port: process.env.PORT ? Number(process.env.PORT) : 8083,
  },

  app: {
    head: {
      htmlAttrs: { lang: "ja" },
      title: "HA Admin",
      meta: [
        {
          charset: "utf-8",
        },
        {
          name: "viewport",
          content: "width=device-width, initial-scale=1",
        },
        {
          name: "description",
          content: "",
        },
      ],
      link: [
        {
          rel: "icon",
          type: "image/x-icon",
          href: "/favicon.ico",
        },
      ],
    },
  },

  css: [
    "vuetify/styles",
    "@mdi/font/css/materialdesignicons.css",
    "~/assets/baseLayout.css",
  ],

  components: true,

  experimental: {
    payloadExtraction: true,
    viteEnvironmentApi: true,
  },

  runtimeConfig: {
    public: {
      apiBaseURL,
      env: environment ? envSet : { ...envSet, name: "unknown" },
    },
  },

  vite: {
    optimizeDeps: {
      include: [
        "@vue/devtools-kit",
        "axios",
        "vuetify",
        "vuetify/components",
        "vuetify/directives",
        "vuetify/iconsets/mdi",
      ],
    },
    ssr: {
      noExternal: ["vuetify"],
    },
  },

  nitro: {
    prerender: {
      routes: ["/"],
    },
  },
});
