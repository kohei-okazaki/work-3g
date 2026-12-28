<template>
  <div>
    <section v-for="dest in destList" :key="dest.envName">
      <h2>{{ dest.envName }}</h2>
      <dl class="reference-list">
        <div v-for="item in dest.items" :key="item.name">
          <dt>{{ item.name }}</dt>
          <dd>{{ item.host }}</dd>
        </div>
      </dl>
    </section>
  </div>
</template>

<script>
export default {
  data: function () {
    return {
      destList: [
        {
          envName: "ローカル環境",
          items: [
            {
              name: "健康管理ダッシュボード",
              host: "localhost:8080",
            },
            {
              name: "健康管理API",
              host: "localhost:8081",
            },
            {
              name: "管理者用API",
              host: "localhost:8082",
            },
            {
              name: "管理者用サイト",
              host: "localhost:8083",
            },
            {
              name: "健康情報計算API",
              host: "https://j4cuareyah.execute-api.ap-northeast-1.amazonaws.com/dev/",
            },
            {
              name: "健康管理ドキュメント",
              host: "localhost:8085",
            },
            {
              name: "健康情報蓄積API",
              host: "localhost:8086",
            },
            {
              name: "データベース(MySQL)",
              host: "localhost:3306",
            },
          ],
        },
        {
          envName: "dev環境",
          items: [
            {
              name: "健康管理ダッシュボード",
              host: "TODO 環境構築後、記載",
            },
            {
              name: "健康管理API",
              host: "TODO 環境構築後、記載",
            },
            {
              name: "管理者用API",
              host: "TODO 環境構築後、記載",
            },
            {
              name: "管理者用サイト",
              host: "http://healthinfo-app-root-front-dev.s3-website-ap-northeast-1.amazonaws.com/login",
            },
            {
              name: "健康情報計算API",
              host: "https://j4cuareyah.execute-api.ap-northeast-1.amazonaws.com/dev/",
            },
            {
              name: "健康管理ドキュメント",
              host: "http://healthinfo-app-docs.s3-website-ap-northeast-1.amazonaws.com/",
            },
            {
              name: "健康情報蓄積API",
              host: "TODO 環境構築後、記載",
            },
            {
              name: "データベース(MySQL)",
              host: "ls-XXXXX.ap-northeast-1.rds.amazonaws.com/work3g",
            },
          ],
        },
      ],
    };
  },
};
</script>
