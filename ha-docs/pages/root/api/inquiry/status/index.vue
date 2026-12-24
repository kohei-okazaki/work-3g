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
          text: "リクエスト受付",
          edgeType: "round",
          next: ["auth"],
        },
        {
          id: "auth",
          text: "JWTの署名と有効期限を検証",
          edgeType: "diamond",
          next: ["auth_error", "list"],
        },
        {
          id: "auth_error",
          text: "認証不可<br/>処理を終了",
          edgeType: "round",
        },
        {
          id: "list",
          text: "INQUIRY_STATUS_MT全件検索<br/>WHERE条件なし<br/>ORDER BY INQUIRY_STATUS_MT.INQUIRY_STATUS ASC",
          edgeType: "round",
          next: ["format"],
        },
        {
          id: "format",
          text: "コードと表示名の一覧を作成",
          edgeType: "round",
          next: ["result"],
        },
        {
          id: "result",
          text: "取得処理の結果",
          edgeType: "diamond",
          next: ["success", "exception"],
        },
        {
          id: "success",
          text: "正常終了<br/>状態一覧をHTTP 200で<br/>処理結果0のJSONとして返却",
          edgeType: "round",
        },
        {
          id: "exception",
          text: "例外発生<br/>Slack通知後にHTTP 500で<br/>処理結果1のJSONを返却",
          edgeType: "round",
        },
      ],
    };
  },
};
</script>
