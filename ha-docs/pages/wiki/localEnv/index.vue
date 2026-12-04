<template>
  <div>
    <v-row>
      <v-col sm="12">
        <AppBreadCrumbs :items="breadcrumbs" />
      </v-col>
    </v-row>
    <v-row>
      <v-col sm="12">
        <AppContentsTitle :title="breadcrumbs[breadcrumbs.length - 1].text" />
        <p>ローカル開発にはWSL2とDocker Composeを使用します。</p>
        <ul class="ml-5">
          <li><NuxtLink to="/wiki/dockerEnv">WSL2とDocker Composeのセットアップ</NuxtLink></li>
          <li><NuxtLink to="/wiki/localBuild">ローカルビルドとドキュメントサイトの起動</NuxtLink></li>
        </ul>
      </v-col>
    </v-row>
  </div>
</template>

<script>
import AppBreadCrumbs from "~/components/AppBreadCrumbs.vue";
import AppContentsTitle from "~/components/AppContentsTitle.vue";

export default {
  layout: "wikiLayout",
  components: {
    AppBreadCrumbs,
    AppContentsTitle,
  },
  data() {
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
          text: "ローカル環境構築手順",
          disabled: true,
          href: "/wiki/localEnv",
        },
      ],
    };
  },
};
</script>
