import vue from "eslint-plugin-vue";
import globals from "globals";

export default [
  {
    ignores: [".nuxt/**", ".output/**", "coverage/**", "reports/**", "playwright-report/**", "test-results/**"],
  },
  ...vue.configs["flat/essential"],
  {
    files: ["**/*.{js,mjs,vue}"],
    languageOptions: {
      globals: {
        ...globals.browser,
        ...globals.node,
        defineNuxtConfig: "readonly",
        defineNuxtPlugin: "readonly",
        defineNuxtRouteMiddleware: "readonly",
        definePageMeta: "readonly",
        navigateTo: "readonly",
        useHead: "readonly",
        useNuxtApp: "readonly",
        useRoute: "readonly",
        useRuntimeConfig: "readonly",
        useState: "readonly",
      },
    },
    rules: {
      "no-dupe-keys": "error",
      "no-undef": "error",
      "no-unreachable": "error",
    },
  },
  {
    // Nuxtのファイルベースルーティングとレイアウトの命名を許可する。
    files: ["app.vue", "layouts/**/*.vue", "pages/**/*.vue"],
    rules: { "vue/multi-word-component-names": "off" },
  },
];
