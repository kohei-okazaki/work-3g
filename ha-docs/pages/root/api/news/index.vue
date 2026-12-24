<template>
  <AppDocs :flow="flow" />
</template>

<script>
import AppDocs from "~/components/AppDocs.vue";

export default {
  components: {
    AppDocs,
  },
  data: function () {
    return {
      flow: [
        {
          id: "start",
          text: "お知らせ一覧取得リクエスト受付",
          edgeType: "round",
          next: ["auth"],
        },
        {
          id: "auth",
          text: "JWTの署名・有効期限を検証",
          edgeType: "diamond",
          next: ["auth_error", "input"],
        },
        {
          id: "auth_error",
          text: "認証不可: 処理終了",
          edgeType: "round",
        },
        {
          id: "input",
          text: "認証成功: ページ番号の型・範囲を検証",
          edgeType: "diamond",
          next: ["invalid", "query"],
        },
        {
          id: "query",
          text: "NEWS_INFO検索<br/>NEWS_INFO.DELETE_FLAG = false<br/>ORDER BY NEWS_INFO.SEQ_NEWS_INFO_ID DESC<br/>指定ページの開始位置・設定件数で取得",
          edgeType: "round",
          next: ["details"],
        },
        {
          id: "details",
          text: "NEWS_INFO.S3_KEYをキーにJSONをS3取得<br/>タイトル・日付・本文・タグを設定",
          edgeType: "round",
          next: ["failure", "paging"],
        },
        {
          id: "paging",
          text: "NEWS_INFOの該当件数からページ情報を作成<br/>NEWS_INFO.DELETE_FLAG = false",
          edgeType: "round",
          next: ["success"],
        },
        {
          id: "success",
          text: "一覧・ページングをJSON返却<br/>HTTP 200・result: #quot;0#quot;",
          edgeType: "round",
        },
        {
          id: "invalid",
          text: "入力不正: Slackに例外通知<br/>HTTP 400・result: #quot;1#quot;",
          edgeType: "round",
        },
        {
          id: "failure",
          text: "DB・S3等の処理例外: Slackに通知<br/>HTTP 500・result: #quot;1#quot;",
          edgeType: "round",
        },
      ],
    };
  },
};
</script>
