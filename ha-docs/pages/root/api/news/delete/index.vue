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
          text: "お知らせ削除リクエスト受付",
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
          text: "認証成功: お知らせIDの型を確認",
          edgeType: "diamond",
          next: ["invalid", "find"],
        },
        {
          id: "find",
          text: "NEWS_INFO検索<br/>NEWS_INFO.SEQ_NEWS_INFO_ID = パス.seq_news_info_id<br/>NEWS_INFO.DELETE_FLAG条件なし",
          edgeType: "diamond",
          next: ["missing", "delete"],
        },
        {
          id: "missing",
          text: "対象なし: お知らせ未存在を返却<br/>HTTP 400・result: #quot;1#quot;",
          edgeType: "round",
        },
        {
          id: "delete",
          text: "NEWS_INFO更新<br/>NEWS_INFO.SEQ_NEWS_INFO_ID = パス.seq_news_info_id<br/>NEWS_INFO.DELETE_FLAG = trueにして論理削除<br/>その後NEWS_INFO.S3_KEYのS3オブジェクトを削除",
          edgeType: "round",
          next: ["failure", "notice"],
        },
        {
          id: "notice",
          text: "お知らせの削除をSlack通知",
          edgeType: "round",
          next: ["failure", "success"],
        },
        {
          id: "success",
          text: "削除完了のJSONを返却<br/>HTTP 200・result: #quot;0#quot;",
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
