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
          text: "お知らせ編集リクエスト受付",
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
          text: "認証成功: お知らせIDの型と<br/>タイトル・日付・本文・タグの必須を検証",
          edgeType: "diamond",
          next: ["invalid", "find"],
        },
        {
          id: "find",
          text: "NEWS_INFO検索<br/>NEWS_INFO.SEQ_NEWS_INFO_ID = パス.seq_news_info_id<br/>NEWS_INFO.DELETE_FLAG条件なし",
          edgeType: "diamond",
          next: ["missing", "update"],
        },
        {
          id: "missing",
          text: "対象なし: お知らせ未存在を返却<br/>HTTP 400・result: #quot;1#quot;",
          edgeType: "round",
        },
        {
          id: "update",
          text: "NEWS_INFO.S3_KEYでS3の既存JSONを取得<br/>タイトル・日付・本文を更新して同じキーへ上書き<br/>タグは保存済みの値を保持",
          edgeType: "round",
          next: ["failure", "notice"],
        },
        {
          id: "notice",
          text: "編集後のJSONをSlack添付で通知",
          edgeType: "round",
          next: ["failure", "success"],
        },
        {
          id: "success",
          text: "編集完了のJSONを返却<br/>HTTP 200・result: #quot;0#quot;",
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
