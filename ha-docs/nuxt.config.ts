import { defineNuxtConfig } from "nuxt/config";
import type { NuxtConfig } from "nuxt/schema";
import type { ModuleOptions as ContentModuleOptions } from "@nuxt/content";
import type { VuetifyModuleOptions } from "vuetify-nuxt-module";
import { directory, originalPath, source } from "./lib/navigation.mjs";
import { designRedirects } from "./lib/design-redirects.mjs";
import { collectPublication, technologyVersions } from "./lib/content-inventory.mjs";
import { remarkContentLinks } from "./lib/content-links.mjs";
import { collectDesignImages, stageDesignImages } from "./lib/design-images.mjs";
import { articleMetadata, prepareArticle } from "./lib/content-metadata.mjs";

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

const { pages: contentPages, languages, imageSources } = collectPublication();
const redirects = designRedirects(contentPages);
// 旧 URL で検索した場合も、新しい記事だけを候補にする。
const aliases = new Map<string, string[]>();
for (const [path, target] of redirects) {
  const [url] = target.split("#");
  aliases.set(url, [...(aliases.get(url) ?? []), path]);
}
const pagesById = new Map(contentPages.map(page => ["docs/" + page.file, page]));
const origins = Object.fromEntries(contentPages.map(page => ["docs/" + page.file, originalPath(page)]));
const paths = Object.fromEntries(contentPages.map(page => [originalPath(page), page.to.slice(0, -1)]));
const contentOptions: Partial<ContentModuleOptions> = {
  build: {
    markdown: {
      highlight: {
        theme: { default: "github-light", dark: "github-dark" },
        langs: languages,
      },
      remarkPlugins: {
        // 原本は GitHub Markdown。任意の Vue コンポーネントや式を展開しない。
        "remark-mdc": false,
        contentLinks: {
          instance: remarkContentLinks,
          // URL や参照ブランチが変わった場合も Content の解析キャッシュを更新する。
          options: { origins, paths, directory, source, formatVersion: 4 },
        },
      },
    },
  },
  experimental: {
    sqliteConnector: "native",
  },
};

const config: NuxtConfig & { content: typeof contentOptions } = {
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
  experimental: {
    defaults: { nuxtLink: { prefetchOn: { visibility: false, interaction: true } } },
  },
  appConfig: {
    technologyVersions: technologyVersions(),
    contentPages: contentPages.map(page => {
      // 旧 URL の転送先は自動掲載の記事またはカテゴリの入口。
      const urls = aliases.get(page.to);
      return urls && ("section" in page || "description" in page) ? { ...page, aliases: urls } : page;
    }),
  },
  // 静的配信でも旧 URL には転送用の HTML だけを生成する。
  routeRules: Object.fromEntries([...redirects].map(([path, target]) => [path, { redirect: encodeURI(target) }])),
  hooks: {
    "content:file:afterParse"({ collection, file, content }) {
      if (collection.name !== "docs") return;
      const origin = origins[file.id];
      const path = origin && paths[origin];
      const page = pagesById.get(file.id);
      if (!page || !path) throw new Error(`未登録の Markdown です: ${file.id}`);
      Object.assign(content, articleMetadata(page, content));
      prepareArticle(content);
      // 日本語や連番を保持し、queryCollection().path() の末尾スラッシュ除去に合わせる。
      content.path = path;
    },
  },
  // SPA では本文のリンクをクロールできないため、動的ルートの入口を明示する。
  prerender: {
    routes: [...contentPages.map(page => page.to), ...redirects.keys(), "/docs-navigation.json", "/docs-search.bin"],
  },
  css: ["~/assets/icons.scss", "~/assets/baseLayout.css"],
  modules: [
    async (_options, nuxt) => {
      const images = await collectDesignImages(imageSources);
      if (!images.size) return;
      const assets = stageDesignImages(images);
      nuxt.hook("close", assets.dispose);
      nuxt.hook("nitro:config", config => {
        config.publicAssets ??= [];
        config.publicAssets.push({ dir: assets.dir, maxAge: 0 });
      });
    },
    ["vuetify-nuxt-module", vuetifyOptions],
    // Vuetify が追加する全形式の CSS は icons.scss と重複する。
    (_options, nuxt) => {
      nuxt.options.css = nuxt.options.css.filter(css => css !== "@mdi/font/css/materialdesignicons.css");
    },
    "@nuxt/content",
  ],
  content: contentOptions,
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
};

export default defineNuxtConfig(config);
