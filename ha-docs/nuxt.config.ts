import { defineNuxtConfig } from "nuxt/config";
import type { VuetifyModuleOptions } from "vuetify-nuxt-module";

const vuetifyOptions: VuetifyModuleOptions = {
  moduleOptions: {
    // Nuxt 4.6 also exports useLayout; keep Vuetify composables distinct.
    prefixComposables: true,
    styles: {
      configFile: "assets/variables.scss",
    },
  },
  vuetifyOptions: {
    theme: {
      defaultTheme: "light",
      themes: {
        light: {
          colors: {
            primary: "#6649D5",
            "primary-hover": "#5538C0",
            "primary-light": "#F1EEFF",
            background: "#FFFFFF",
            surface: "#FFFFFF",
            subtle: "#FAFAFC",
            "on-background": "#201E37",
            "on-surface": "#201E37",
            secondary: "#626079",
            border: "#E5E4EF",
            code: "#F6F6FA",
            info: "#5538C0",
            warning: "#A85804",
            error: "#BC2020",
            success: "#137B3C",
          },
        },
        dark: {
          colors: {
            primary: "#BCAAFF",
            "primary-hover": "#D5CBFF",
            "primary-light": "#30294D",
            background: "#161521",
            surface: "#1E1D2C",
            subtle: "#1A1927",
            "on-background": "#F2F0FF",
            "on-surface": "#F2F0FF",
            secondary: "#BCB9D1",
            border: "#39364E",
            code: "#252435",
            info: "#C4B5FD",
            warning: "#F9BA68",
            error: "#FF9A9A",
            success: "#69DC9B",
          },
        },
      },
    },
    icons: {
      defaultSet: "mdi",
    },
  },
};

export default defineNuxtConfig({
  compatibilityDate: "2026-04-28",
  srcDir: ".",
  dir: {
    assets: "assets",
    layouts: "layouts",
    middleware: "middleware",
    pages: "pages",
    plugins: "plugins",
    public: "static",
  },
  ssr: false,
  css: ["@mdi/font/css/materialdesignicons.css", "~/assets/baseLayout.css"],
  modules: [["vuetify-nuxt-module", vuetifyOptions]],
  app: {
    head: {
      title: "HA Docs | 健康管理アプリ 開発ガイド",
      htmlAttrs: {
        lang: "ja",
      },
      meta: [
        { charset: "utf-8" },
        {
          name: "viewport",
          content: "width=device-width, initial-scale=1",
        },
        {
          name: "description",
          content: "健康管理アプリの要件・設計・API仕様・バッチ処理・開発手順を探せます。",
        },
      ],
      link: [
        {
          rel: "icon",
          type: "image/x-icon",
          sizes: "16x16 32x32 48x48 64x64",
          href: "/favicon.ico",
        },
        {
          rel: "icon",
          type: "image/svg+xml",
          sizes: "any",
          href: "/favicon.svg",
        },
      ],
    },
  },
});
