<template>
  <div>
    <section v-for="group in groups" :key="group.name">
      <h2>{{ group.name }}</h2>
      <dl class="reference-list">
        <div v-for="item in group.items" :key="item.name">
          <dt>{{ item.name }}</dt>
          <dd>
            <a v-if="isUrl(item.url)" :href="item.url" target="_blank" rel="noopener noreferrer">{{ item.url }}</a>
            <template v-else>{{ item.url }}</template>
          </dd>
        </div>
      </dl>
    </section>
  </div>
</template>

<script>
import { repository } from "~/lib/navigation.mjs";

export default {
  data: function () {
    return {
      groups: [
        {
          name: "健康管理ダッシュボード",
          items: [
            {
              name: "local環境",
              url: "http://localhost:8080/login",
            },
            {
              name: "dev環境",
              url:
                "TODO 実装したら記載",
            },
          ],
        },
        {
          name: "管理者サイト",
          items: [
            {
              name: "local環境",
              url: "http://localhost:8083/login",
            },
            {
              name: "dev環境",
              url: "http://healthinfo-app-root-front-dev.s3-website-ap-northeast-1.amazonaws.com/login",
            },
          ],
        },
        {
          name: "その他",
          items: [
            {
              name: "Github",
              url: repository,
            },
            {
              name: "健康管理アプリDocs",
              url:
                "http://healthinfo-app-docs.s3-website-ap-northeast-1.amazonaws.com/",
            },
            {
              name: "AWS",
              url: "https://aws.amazon.com/jp/",
            },
          ],
        },
      ],
    };
  },
  methods: {
    isUrl: function (value) {
      return /^https?:\/\//.test(value);
    },
  },
};
</script>
