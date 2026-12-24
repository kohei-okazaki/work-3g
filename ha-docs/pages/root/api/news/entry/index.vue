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
          text: "お知らせ登録リクエスト受付",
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
          text: "認証成功: 入力とタグの必須項目を検証",
          edgeType: "diamond",
          next: ["invalid", "save"],
        },
        {
          id: "save",
          text: "NEWS_INFO登録<br/>NEWS_INFO.S3_KEY = 生成したS3キー<br/>NEWS_INFO.DELETE_FLAG = false<br/>採番したNEWS_INFO.SEQ_NEWS_INFO_IDをJSONに設定<br/>JSONをNEWS_INFO.S3_KEYの保存先へアップロード",
          edgeType: "round",
          next: ["failure", "notice"],
        },
        {
          id: "notice",
          text: "登録したJSONをSlack添付で通知",
          edgeType: "round",
          next: ["failure", "success"],
        },
        {
          id: "success",
          text: "登録完了のJSONを返却<br/>HTTP 200・result: #quot;0#quot;",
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
