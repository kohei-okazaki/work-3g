<template>
  <div>
    <v-row>
      <v-col class="text-center" sm="12">
        <AppBreadCrumbs :items="breadcrumbs" />
      </v-col>
    </v-row>
    <v-row>
      <v-col class="text-left" sm="12">
        <AppContentsTitle :title="breadcrumbs[breadcrumbs.length - 1].text" />
      </v-col>
    </v-row>

    <v-row align="center">
      <v-col sm="12">
        <p>以下のコマンドはWSL2のシェルで、リポジトリルートから実行します。</p>

        <h2 class="text-h6 mt-4">バッチイメージのビルド</h2>
        <pre><code>docker compose --project-directory . -f ha-tools/docker/docker-compose.yml build ha-batch</code></pre>
        <p>
          共通モジュールや単体のJARを作成する場合は
          <a href="https://github.com/kohei-okazaki/work-3g/blob/HEAD/ha-tools/docker/README.md#mavenでのビルド">Mavenでのビルド</a>
          を参照してください。
        </p>

        <h2 class="text-h6 mt-4">ドキュメントサイトの起動・静的生成</h2>
        <p>WSL2に <kbd>ha-docs/package.json</kbd> の <kbd>engines.node</kbd> を満たすNode.jsを用意します。</p>
        <pre><code>cd ha-docs
npm ci
npm run dev</code></pre>
        <p>
          開発サーバーは <kbd>http://localhost:8085</kbd> です。静的ファイルを生成する場合は、
          <kbd>ha-docs</kbd> で <kbd>npm run generate</kbd> を実行します。
          出力先は <kbd>ha-docs/.output/public/</kbd> です。
        </p>
      </v-col>
    </v-row>
  </div>
</template>

<script>
import AppBreadCrumbs from "~/components/AppBreadCrumbs.vue";
import AppContentsTitle from "~/components/AppContentsTitle.vue";

export default {
  // Wikiのレイアウトを適用
  layout: "wikiLayout",
  components: {
    AppBreadCrumbs,
    AppContentsTitle,
  },
  data: function () {
    return {
      breadcrumbs: [
        {
          text: "Top",
          disabled: false,
          href: "/",
        },
        {
          text: "Wiki",
          disabled: false,
          href: "/wiki",
        },
        {
          text: "ローカル環境ビルド手順",
          disabled: true,
          href: "/wiki/localBuild",
        },
      ],
    };
  },
};
</script>
<style scoped></style>
